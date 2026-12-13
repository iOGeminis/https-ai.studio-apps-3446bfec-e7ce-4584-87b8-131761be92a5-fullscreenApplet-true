package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Https
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CertificateInfo
import com.example.domain.CloudSyncState
import com.example.domain.HttpProbeMethod
import com.example.domain.ProbeLog
import com.example.domain.ProbeResult
import com.example.domain.ProbeUiState
import com.example.ui.SandboxAppState
import com.example.ui.components.HeroBannerCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ProbeScreen(
  state: SandboxAppState,
  cloudProbeLogsState: CloudSyncState<List<ProbeLog>>,
  onUrlChange: (String) -> Unit,
  onMethodChange: (HttpProbeMethod) -> Unit,
  onAllowSelfSignedChange: (Boolean) -> Unit,
  onRunProbe: () -> Unit,
  onRetryWithSelfSigned: () -> Unit,
  onSelectCloudLog: (ProbeLog) -> Unit,
  onDeleteCloudLog: (String) -> Unit,
  onCopyText: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      HeroBannerCard(
        port = state.blueprintConfig.port,
        isE2bKeyConfigured = state.isE2bKeyConfigured,
      )
    }

    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.Https,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "TLS & HTTP Probe",
                style = MaterialTheme.typography.titleLarge,
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              HttpProbeMethod.entries.forEach { method ->
                FilterChip(
                  selected = state.probeMethod == method,
                  onClick = { onMethodChange(method) },
                  label = {
                    Text(
                      text = method.label,
                      style = MaterialTheme.typography.labelMedium,
                    )
                  },
                  modifier = Modifier.testTag("method_chip_${method.name.lowercase()}"),
                )
              }
            }
          }

          OutlinedTextField(
            value = state.probeUrl,
            onValueChange = onUrlChange,
            label = { Text(stringResource(R.string.probe_url_label)) },
            placeholder = { Text(stringResource(R.string.probe_url_placeholder)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            keyboardOptions =
              KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go,
              ),
            keyboardActions = KeyboardActions(onGo = { onRunProbe() }),
            modifier = Modifier.fillMaxWidth().testTag("probe_url_input"),
          )

          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
            border =
              BorderStroke(
                1.dp,
                if (state.allowSelfSigned) AmberWarning.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.outlineVariant,
              ),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector =
                    if (state.allowSelfSigned) Icons.Filled.GppMaybe else Icons.Outlined.Shield,
                  contentDescription = null,
                  tint =
                    if (state.allowSelfSigned) AmberWarning
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  Text(
                    text = stringResource(R.string.probe_allow_self_signed),
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = stringResource(R.string.probe_allow_self_signed_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Switch(
                checked = state.allowSelfSigned,
                onCheckedChange = onAllowSelfSignedChange,
                modifier = Modifier.testTag("self_signed_switch"),
              )
            }
          }

          Button(
            onClick = onRunProbe,
            enabled = state.probeUrl.isNotBlank() && state.probeUiState !is ProbeUiState.Loading,
            modifier =
              Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("run_probe_button"),
          ) {
            if (state.probeUiState is ProbeUiState.Loading) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(stringResource(R.string.probe_running_cta))
            } else {
              Icon(imageVector = Icons.Filled.Bolt, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.probe_run_cta))
            }
          }

          if (state.recentUrls.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = stringResource(R.string.probe_quick_presets),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                state.recentUrls.forEachIndexed { index, preset ->
                  AssistChip(
                    onClick = { onUrlChange(preset) },
                    label = {
                      Text(
                        text = preset.removePrefix("https://"),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    },
                    modifier = Modifier.testTag("preset_chip_$index"),
                  )
                }
              }
            }
          }
        }
      }
    }

    item {
      when (val ui = state.probeUiState) {
        ProbeUiState.Idle -> ProbeEmptyCard()
        ProbeUiState.Loading -> ProbeLoadingCard(url = state.probeUrl)
        is ProbeUiState.Error ->
          ProbeErrorCard(
            error = ui,
            onRetryWithSelfSigned = onRetryWithSelfSigned,
          )
        is ProbeUiState.Success ->
          ProbeSuccessSection(
            result = ui.result,
            onCopyText = onCopyText,
          )
      }
    }

    item {
      CloudProbeHistoryCard(
        cloudState = cloudProbeLogsState,
        onSelectLog = onSelectCloudLog,
        onDeleteLog = onDeleteCloudLog,
      )
    }
  }
}

@Composable
private fun CloudProbeHistoryCard(
  cloudState: CloudSyncState<List<ProbeLog>>,
  onSelectLog: (ProbeLog) -> Unit,
  onDeleteLog: (String) -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.CloudDone,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Cloud Probe History", style = MaterialTheme.typography.titleMedium)
      }

      when (cloudState) {
        CloudSyncState.Loading -> {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(
              text = "Syncing history from Firestore…",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        is CloudSyncState.Error -> {
          Text(
            text = cloudState.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
        is CloudSyncState.Success -> {
          if (cloudState.data.isEmpty()) {
            Text(
              text = "Probes you run are automatically synced to your private Firestore log.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            cloudState.data.forEach { log ->
              Surface(
                onClick = { onSelectLog(log) },
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                      text = log.url,
                      style = MaterialTheme.typography.labelMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${log.method} • ${log.tlsVersion ?: "Plain"} • ${log.latencyMs}ms",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(code = log.statusCode.toInt())
                    IconButton(onClick = { onDeleteLog(log.id) }) {
                      Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete synced probe log",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ProbeEmptyCard() {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.Http,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(40.dp),
      )
      Text(
        text = stringResource(R.string.probe_empty_title),
        style = MaterialTheme.typography.titleLarge,
      )
      Text(
        text = stringResource(R.string.probe_empty_desc),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ProbeLoadingCard(url: String) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
      Column(modifier = Modifier.weight(1f)) {
        Text("Performing TLS handshake & HTTP request…", style = MaterialTheme.typography.titleMedium)
        Text(
          text = url,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun ProbeErrorCard(
  error: ProbeUiState.Error,
  onRetryWithSelfSigned: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.ErrorOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (error.isTlsVerificationError) "TLS Certificate Untrusted" else "Probe Failed",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onErrorContainer,
        )
      }
      Text(
        text = error.message,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onErrorContainer,
      )
      Text(
        text = error.hint,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f),
      )
      if (error.isTlsVerificationError) {
        OutlinedButton(
          onClick = onRetryWithSelfSigned,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer),
          modifier = Modifier.heightIn(min = 48.dp).testTag("retry_self_signed_button"),
        ) {
          Icon(imageVector = Icons.Filled.GppMaybe, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Retry with Self-Signed Trust")
        }
      }
    }
  }
}

@Composable
private fun ProbeSuccessSection(
  result: ProbeResult,
  onCopyText: (String, String) -> Unit,
) {
  var showHeaders by remember { mutableStateOf(false) }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Card(
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(code = result.statusCode)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = result.statusMessage,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Text(
            text = "${result.latencyMs} ms • ${result.httpProtocol}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector =
                if (result.usedSelfSignedBypass) Icons.Filled.GppMaybe else Icons.Filled.VerifiedUser,
              contentDescription = null,
              tint = if (result.usedSelfSignedBypass) AmberWarning else EmeraldVerified,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = result.tlsVersion ?: "No TLS",
              style = MaterialTheme.typography.titleMedium,
            )
          }
          Surface(
            shape = RoundedCornerShape(50),
            color =
              if (result.usedSelfSignedBypass) AmberWarning.copy(alpha = 0.16f)
              else EmeraldVerified.copy(alpha = 0.16f),
          ) {
            Text(
              text =
                if (result.usedSelfSignedBypass) "Self-Signed Diagnostic"
                else "CA Verified",
              style = MaterialTheme.typography.labelSmall,
              color = if (result.usedSelfSignedBypass) AmberWarning else EmeraldVerified,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        result.cipherSuite?.let { cipher ->
          Text(
            text = "Cipher: $cipher",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    result.certificates.firstOrNull()?.let { leafCert ->
      CertificateCard(
        cert = leafCert,
        chainLength = result.certificates.size,
        onCopyFingerprint = {
          onCopyText("SHA-256 Fingerprint", leafCert.sha256Fingerprint)
        },
      )
    }

    Card(
      shape = MaterialTheme.shapes.medium,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Response Headers (${result.headers.size})",
            style = MaterialTheme.typography.titleMedium,
          )
          OutlinedButton(
            onClick = { showHeaders = !showHeaders },
            modifier = Modifier.heightIn(min = 48.dp).testTag("toggle_headers_button"),
          ) {
            Text(if (showHeaders) "Hide" else "Inspect")
          }
        }

        AnimatedVisibility(visible = showHeaders) {
          Column(
            modifier = Modifier.padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            result.headers.forEach { (name, value) ->
              Text(
                text = "$name: $value",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    Card(
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Response Body", style = MaterialTheme.typography.titleMedium)
          IconButton(
            onClick = { onCopyText("Response Body", result.bodyPreview) },
            modifier = Modifier.testTag("copy_response_body_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.ContentCopy,
              contentDescription = "Copy response body",
            )
          }
        }
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.background,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = result.bodyPreview,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun CertificateCard(
  cert: CertificateInfo,
  chainLength: Int,
  onCopyFingerprint: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "X.509 Leaf Certificate (Chain: $chainLength)",
            style = MaterialTheme.typography.titleMedium,
          )
        }
        IconButton(
          onClick = onCopyFingerprint,
          modifier = Modifier.testTag("copy_fingerprint_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.ContentCopy,
            contentDescription = "Copy SHA-256 fingerprint",
          )
        }
      }

      KeyValueRow("Subject", cert.subjectDn)
      KeyValueRow("Issuer", cert.issuerDn)
      KeyValueRow("Valid Window", "${cert.validFrom} → ${cert.validUntil}")
      KeyValueRow("Signature", "${cert.signatureAlgorithm} • Serial ${cert.serialHex}")
      KeyValueRow("SHA-256", cert.sha256Fingerprint)

      if (cert.subjectAltNames.isNotEmpty()) {
        Text(
          text = "SANs: ${cert.subjectAltNames.take(5).joinToString(", ")}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.secondary,
        )
      }
    }
  }
}

@Composable
private fun KeyValueRow(label: String, value: String) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun StatusBadge(code: Int) {
  val color =
    when (code) {
      in 200..299 -> EmeraldVerified
      in 300..399 -> MaterialTheme.colorScheme.secondary
      in 400..499 -> AmberWarning
      else -> MaterialTheme.colorScheme.error
    }
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = color.copy(alpha = 0.16f),
    border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Filled.CheckCircle,
        contentDescription = null,
        tint = color,
        modifier = Modifier.size(13.dp),
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = code.toString(),
        style = MaterialTheme.typography.labelMedium,
        color = color,
      )
    }
  }
}
