package com.example.domain

enum class HttpProbeMethod(val label: String) {
  GET("GET"),
  HEAD("HEAD"),
}

data class CertificateInfo(
  val subjectDn: String,
  val issuerDn: String,
  val serialHex: String,
  val validFrom: String,
  val validUntil: String,
  val sha256Fingerprint: String,
  val signatureAlgorithm: String,
  val subjectAltNames: List<String>,
  val isSelfSigned: Boolean,
)

data class ProbeResult(
  val url: String,
  val method: HttpProbeMethod,
  val statusCode: Int,
  val statusMessage: String,
  val httpProtocol: String,
  val latencyMs: Long,
  val tlsVersion: String?,
  val cipherSuite: String?,
  val certificates: List<CertificateInfo>,
  val headers: List<Pair<String, String>>,
  val bodyPreview: String,
  val usedSelfSignedBypass: Boolean,
  val timestampMs: Long = System.currentTimeMillis(),
)

sealed interface ProbeUiState {
  data object Idle : ProbeUiState

  data object Loading : ProbeUiState

  data class Success(val result: ProbeResult) : ProbeUiState

  data class Error(
    val url: String,
    val message: String,
    val isTlsVerificationError: Boolean,
    val hint: String,
  ) : ProbeUiState
}

enum class ServerHandlerMode(val label: String, val summary: String) {
  SIMPLE_HTTP("SimpleHTTPRequestHandler", "Matches exact E2B snippet directory/file handler"),
  JSON_HEALTH("Custom JSON Health Handler", "Serves structured JSON status, TLS port & uptime"),
}

data class BlueprintConfig(
  val port: Int = 8443,
  val commonName: String = "localhost",
  val validityDays: Int = 1,
  val rsaBits: Int = 2048,
  val templateId: String = "base",
  val handlerMode: ServerHandlerMode = ServerHandlerMode.SIMPLE_HTTP,
)

enum class PipelineStageStatus {
  PENDING,
  RUNNING,
  COMPLETED,
  FAILED,
}

data class PipelineStage(
  val id: String,
  val title: String,
  val commandPreview: String,
  val status: PipelineStageStatus = PipelineStageStatus.PENDING,
  val detail: String = "",
)

data class ActiveSandbox(
  val sandboxId: String,
  val domain: String,
  val port: Int,
  val publicUrl: String,
  val envdAccessToken: String?,
  val createdAtMs: Long,
)

sealed interface SandboxUiState {
  data object Ready : SandboxUiState

  data object Provisioning : SandboxUiState

  data class Active(val sandbox: ActiveSandbox, val lastResponsePreview: String? = null) :
    SandboxUiState

  data class Error(val message: String) : SandboxUiState
}
