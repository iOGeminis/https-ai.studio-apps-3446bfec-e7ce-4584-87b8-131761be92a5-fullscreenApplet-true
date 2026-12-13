package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BlueprintGenerator
import com.example.data.E2bSandboxClient
import com.example.data.SandboxFirestoreRepository
import com.example.data.SandboxPreferencesRepository
import com.example.data.TlsProbeClient
import com.example.domain.ActiveSandbox
import com.example.domain.BlueprintConfig
import com.example.domain.CloudSyncState
import com.example.domain.HttpProbeMethod
import com.example.domain.PipelineStage
import com.example.domain.PipelineStageStatus
import com.example.domain.ProbeLog
import com.example.domain.ProbeResult
import com.example.domain.ProbeUiState
import com.example.domain.SandboxUiState
import com.example.domain.SavedBlueprint
import com.example.domain.ServerHandlerMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SandboxDestination {
  PROBE,
  SANDBOX,
  BLUEPRINT,
}

data class SandboxAppState(
  val currentTab: SandboxDestination = SandboxDestination.PROBE,
  val probeUrl: String = "https://api.e2b.app/health",
  val probeMethod: HttpProbeMethod = HttpProbeMethod.GET,
  val allowSelfSigned: Boolean = false,
  val recentUrls: List<String> = emptyList(),
  val probeHistory: List<ProbeResult> = emptyList(),
  val probeUiState: ProbeUiState = ProbeUiState.Idle,
  val blueprintConfig: BlueprintConfig = BlueprintConfig(),
  val isE2bKeyConfigured: Boolean = false,
  val sandboxUiState: SandboxUiState = SandboxUiState.Ready,
  val pipelineStages: List<PipelineStage> = emptyList(),
  val statusBannerMessage: String? = null,
)

class SandboxViewModel(
  private val firestoreRepo: SandboxFirestoreRepository,
  private val prefsRepo: SandboxPreferencesRepository,
  private val currentUserId: String,
) : ViewModel() {

  private val probeClient = TlsProbeClient()
  private val e2bClient = E2bSandboxClient()

  private val _uiState =
    MutableStateFlow(
      SandboxAppState(
        isE2bKeyConfigured = e2bClient.isApiKeyConfigured(),
        pipelineStages = buildInitialStages(BlueprintConfig()),
      )
    )
  val uiState: StateFlow<SandboxAppState> = _uiState.asStateFlow()

  val cloudProbeLogs: StateFlow<CloudSyncState<List<ProbeLog>>> =
    firestoreRepo
      .observeProbeLogs(currentUserId)
      .map<List<ProbeLog>, CloudSyncState<List<ProbeLog>>> { CloudSyncState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing probe logs", rootError)
        emit(CloudSyncState.Error(rootError.localizedMessage ?: "Failed to sync probe logs"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudSyncState.Loading,
      )

  val cloudBlueprints: StateFlow<CloudSyncState<List<SavedBlueprint>>> =
    firestoreRepo
      .observeBlueprints(currentUserId)
      .map<List<SavedBlueprint>, CloudSyncState<List<SavedBlueprint>>> { CloudSyncState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing blueprints", rootError)
        emit(CloudSyncState.Error(rootError.localizedMessage ?: "Failed to sync blueprints"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudSyncState.Loading,
      )

  init {
    viewModelScope.launch {
      val stored = prefsRepo.preferencesFlow.first()
      _uiState.update { state ->
        state.copy(
          probeUrl = stored.lastProbeUrl,
          allowSelfSigned = stored.allowSelfSigned,
          recentUrls = stored.recentUrls,
          blueprintConfig = stored.blueprintConfig,
          pipelineStages = buildInitialStages(stored.blueprintConfig),
        )
      }
    }
  }

  fun clearBannerMessage() {
    _uiState.update { it.copy(statusBannerMessage = null) }
  }

  fun selectTab(tab: SandboxDestination) {
    _uiState.update { it.copy(currentTab = tab) }
  }

  fun updateProbeUrl(url: String) {
    _uiState.update { it.copy(probeUrl = url) }
  }

  fun updateProbeMethod(method: HttpProbeMethod) {
    _uiState.update { it.copy(probeMethod = method) }
  }

  fun updateAllowSelfSigned(allow: Boolean) {
    _uiState.update { it.copy(allowSelfSigned = allow) }
    viewModelScope.launch { prefsRepo.saveProbeSettings(_uiState.value.probeUrl, allow) }
  }

  fun runProbe(overrideUrl: String? = null, overrideSelfSigned: Boolean? = null) {
    val targetUrl = (overrideUrl ?: _uiState.value.probeUrl).trim()
    if (targetUrl.isEmpty()) return

    val useSelfSigned = overrideSelfSigned ?: _uiState.value.allowSelfSigned
    val method = _uiState.value.probeMethod

    _uiState.update {
      it.copy(
        probeUrl = targetUrl,
        allowSelfSigned = useSelfSigned,
        probeUiState = ProbeUiState.Loading,
      )
    }

    viewModelScope.launch {
      prefsRepo.saveProbeSettings(targetUrl, useSelfSigned)
      val recent = prefsRepo.preferencesFlow.first().recentUrls
      val result = probeClient.probe(targetUrl, method, useSelfSigned)
      result.fold(
        onSuccess = { probeResult ->
          _uiState.update { state ->
            state.copy(
              recentUrls = recent,
              probeUiState = ProbeUiState.Success(probeResult),
              probeHistory = (listOf(probeResult) + state.probeHistory).take(8),
            )
          }
          firestoreRepo.recordProbeLog(currentUserId, probeResult)
        },
        onFailure = { error ->
          val isTlsFailure = probeClient.isTlsVerificationFailure(error)
          val hint =
            if (isTlsFailure && !useSelfSigned) {
              "Server presented a self-signed or untrusted X.509 certificate. Enable 'Trust self-signed X.509 cert' to inspect it."
            } else {
              "Verify the hostname, exposed HTTPS port (e.g. 8443), and network connectivity."
            }
          _uiState.update { state ->
            state.copy(
              recentUrls = recent,
              probeUiState =
                ProbeUiState.Error(
                  url = targetUrl,
                  message = error.localizedMessage ?: error::class.java.simpleName,
                  isTlsVerificationError = isTlsFailure && !useSelfSigned,
                  hint = hint,
                ),
            )
          }
        },
      )
    }
  }

  fun selectHistoryItem(item: ProbeResult) {
    _uiState.update {
      it.copy(
        probeUrl = item.url,
        probeMethod = item.method,
        probeUiState = ProbeUiState.Success(item),
      )
    }
  }

  fun loadCloudProbeLog(log: ProbeLog) {
    val parsedMethod =
      enumValues<HttpProbeMethod>().firstOrNull { it.name == log.method } ?: HttpProbeMethod.GET
    _uiState.update {
      it.copy(
        probeUrl = log.url,
        probeMethod = parsedMethod,
        allowSelfSigned = log.selfSignedBypass,
      )
    }
    runProbe(overrideUrl = log.url, overrideSelfSigned = log.selfSignedBypass)
  }

  fun deleteCloudProbeLog(probeId: String) {
    viewModelScope.launch {
      firestoreRepo.deleteProbeLog(currentUserId, probeId).onFailure { err ->
        _uiState.update {
          it.copy(statusBannerMessage = err.localizedMessage ?: "Failed to delete probe log")
        }
      }
    }
  }

  fun saveCurrentBlueprintToCloud(name: String) {
    val config = _uiState.value.blueprintConfig
    val trimmed = name.trim()
    if (trimmed.isEmpty()) {
      _uiState.update { it.copy(statusBannerMessage = "Enter a blueprint name first") }
      return
    }
    viewModelScope.launch {
      firestoreRepo.saveBlueprint(currentUserId, trimmed, config).fold(
        onSuccess = {
          _uiState.update { it.copy(statusBannerMessage = "Saved '$trimmed' to Firebase") }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(statusBannerMessage = err.localizedMessage ?: "Failed to save blueprint")
          }
        },
      )
    }
  }

  fun applyCloudBlueprint(saved: SavedBlueprint) {
    val config = saved.toBlueprintConfig()
    updateBlueprintConfig { config }
    _uiState.update { it.copy(statusBannerMessage = "Loaded blueprint '${saved.name}'") }
  }

  fun deleteCloudBlueprint(blueprintId: String) {
    viewModelScope.launch {
      firestoreRepo.deleteBlueprint(currentUserId, blueprintId).onFailure { err ->
        _uiState.update {
          it.copy(statusBannerMessage = err.localizedMessage ?: "Failed to delete blueprint")
        }
      }
    }
  }

  fun updateBlueprintConfig(transform: (BlueprintConfig) -> BlueprintConfig) {
    val updated = transform(_uiState.value.blueprintConfig)
    _uiState.update { state ->
      val shouldResetStages = state.sandboxUiState is SandboxUiState.Ready
      state.copy(
        blueprintConfig = updated,
        pipelineStages =
          if (shouldResetStages) buildInitialStages(updated) else state.pipelineStages,
      )
    }
    viewModelScope.launch { prefsRepo.saveBlueprintConfig(updated) }
  }

  fun updatePortInput(portText: String) {
    val parsed = portText.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 65535) ?: return
    updateBlueprintConfig { it.copy(port = parsed) }
  }

  fun updateCommonName(cn: String) {
    updateBlueprintConfig { it.copy(commonName = cn.ifBlank { "localhost" }) }
  }

  fun updateValidityDays(days: Int) {
    updateBlueprintConfig { it.copy(validityDays = days.coerceIn(1, 365)) }
  }

  fun updateRsaBits(bits: Int) {
    updateBlueprintConfig { it.copy(rsaBits = bits) }
  }

  fun updateTemplateId(template: String) {
    updateBlueprintConfig { it.copy(templateId = template.ifBlank { "base" }) }
  }

  fun updateHandlerMode(mode: ServerHandlerMode) {
    updateBlueprintConfig { it.copy(handlerMode = mode) }
  }

  fun launchHttpsSandboxPipeline() {
    if (!e2bClient.isApiKeyConfigured()) return
    val config = _uiState.value.blueprintConfig
    val stages = buildInitialStages(config)
    _uiState.update {
      it.copy(
        sandboxUiState = SandboxUiState.Provisioning,
        pipelineStages = stages,
      )
    }

    viewModelScope.launch {
      updateStage("create", PipelineStageStatus.RUNNING, "Requesting ${config.templateId} sandbox…")
      val sandboxResult = e2bClient.createSandbox(config)
      val sandbox =
        sandboxResult.getOrElse { err ->
          updateStage("create", PipelineStageStatus.FAILED, err.localizedMessage ?: "Create failed")
          _uiState.update {
            it.copy(
              sandboxUiState =
                SandboxUiState.Error(err.localizedMessage ?: "Failed to create E2B sandbox")
            )
          }
          return@launch
        }
      updateStage(
        "create",
        PipelineStageStatus.COMPLETED,
        "ID: ${sandbox.sandboxId} • Proxy: ${sandbox.publicUrl}",
      )

      updateStage("cert", PipelineStageStatus.RUNNING, "Generating RSA-${config.rsaBits} X.509 cert…")
      val sslCmd = BlueprintGenerator.openSslCommand(config)
      val sslResult = e2bClient.runCommand(sandbox, sslCmd, background = false)
      if (sslResult.isFailure) {
        val msg = sslResult.exceptionOrNull()?.localizedMessage ?: "OpenSSL failed"
        updateStage("cert", PipelineStageStatus.FAILED, msg)
        _uiState.update { it.copy(sandboxUiState = SandboxUiState.Error(msg)) }
        return@launch
      }
      updateStage("cert", PipelineStageStatus.COMPLETED, "cert.pem & key.pem written (/CN=${config.commonName})")

      updateStage("server", PipelineStageStatus.RUNNING, "Uploading server.py & binding :${config.port}…")
      val pySource = BlueprintGenerator.pythonServerSource(config)
      val writeResult = e2bClient.writeFile(sandbox, "/home/user/server.py", pySource)
      if (writeResult.isFailure) {
        val msg = writeResult.exceptionOrNull()?.localizedMessage ?: "File upload failed"
        updateStage("server", PipelineStageStatus.FAILED, msg)
        _uiState.update { it.copy(sandboxUiState = SandboxUiState.Error(msg)) }
        return@launch
      }
      val runResult = e2bClient.runCommand(sandbox, "python3 server.py", background = true)
      if (runResult.isFailure) {
        val msg = runResult.exceptionOrNull()?.localizedMessage ?: "Server launch failed"
        updateStage("server", PipelineStageStatus.FAILED, msg)
        _uiState.update { it.copy(sandboxUiState = SandboxUiState.Error(msg)) }
        return@launch
      }
      updateStage("server", PipelineStageStatus.COMPLETED, "Listening on 0.0.0.0:${config.port} (TLS)")

      updateStage("fetch", PipelineStageStatus.RUNNING, "Fetching ${sandbox.publicUrl}…")
      delay(800)
      val probeResult = probeClient.probe(sandbox.publicUrl, HttpProbeMethod.GET, allowSelfSigned = true)
      val preview =
        probeResult.fold(
          onSuccess = { res ->
            updateStage(
              "fetch",
              PipelineStageStatus.COMPLETED,
              "HTTP ${res.statusCode} in ${res.latencyMs}ms (${res.tlsVersion ?: "TLS"})",
            )
            firestoreRepo.recordProbeLog(currentUserId, res)
            res.bodyPreview
          },
          onFailure = { err ->
            updateStage(
              "fetch",
              PipelineStageStatus.COMPLETED,
              "Sandbox ready; proxy probe returned: ${err.localizedMessage ?: "retry in Probe tab"}",
            )
            null
          },
        )

      _uiState.update {
        it.copy(
          sandboxUiState = SandboxUiState.Active(sandbox = sandbox, lastResponsePreview = preview),
          probeUrl = sandbox.publicUrl,
        )
      }
    }
  }

  fun probeActiveSandbox(sandbox: ActiveSandbox) {
    _uiState.update { it.copy(currentTab = SandboxDestination.PROBE) }
    runProbe(overrideUrl = sandbox.publicUrl, overrideSelfSigned = true)
  }

  fun terminateActiveSandbox(sandbox: ActiveSandbox) {
    viewModelScope.launch {
      e2bClient.deleteSandbox(sandbox)
      _uiState.update {
        it.copy(
          sandboxUiState = SandboxUiState.Ready,
          pipelineStages = buildInitialStages(it.blueprintConfig),
        )
      }
    }
  }

  fun resetPipelineState() {
    _uiState.update {
      it.copy(
        sandboxUiState = SandboxUiState.Ready,
        pipelineStages = buildInitialStages(it.blueprintConfig),
      )
    }
  }

  private fun updateStage(id: String, status: PipelineStageStatus, detail: String) {
    _uiState.update { state ->
      state.copy(
        pipelineStages =
          state.pipelineStages.map { stage ->
            if (stage.id == id) stage.copy(status = status, detail = detail) else stage
          }
      )
    }
  }

  private fun buildInitialStages(config: BlueprintConfig): List<PipelineStage> =
    listOf(
      PipelineStage(
        id = "create",
        title = "1. Provision E2B Sandbox",
        commandPreview = "Sandbox.create('${config.templateId}', { network: { httpsPorts: [${config.port}] } })",
      ),
      PipelineStage(
        id = "cert",
        title = "2. Generate Self-Signed X.509 Cert",
        commandPreview = BlueprintGenerator.openSslCommand(config),
      ),
      PipelineStage(
        id = "server",
        title = "3. Deploy & Launch server.py",
        commandPreview = "python3 server.py (ssl.PROTOCOL_TLS_SERVER on :${config.port})",
      ),
      PipelineStage(
        id = "fetch",
        title = "4. Fetch Public HTTPS Proxy URL",
        commandPreview = "fetch('https://${config.port}-<sandboxID>.e2b.app')",
      ),
    )

  private companion object {
    const val TAG = "SandboxVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
