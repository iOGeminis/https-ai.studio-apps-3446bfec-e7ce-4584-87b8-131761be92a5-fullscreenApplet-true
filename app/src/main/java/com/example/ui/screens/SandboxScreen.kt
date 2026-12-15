package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.ActiveSandbox
import com.example.domain.PipelineStage
import com.example.domain.PipelineStageStatus
import com.example.domain.SandboxUiState
import com.example.ui.SandboxAppState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldVerified

@Composable
fun SandboxScreen(
  state: SandboxAppState,
  onLaunchSandbox: () -> Unit,
  onProbeActiveSandbox: (ActiveSandbox) -> Unit,
  onTerminateSandbox: (ActiveSandbox) -> Unit,
  onResetPipeline: () -> Unit,
  onCopyUrl: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showLaunchConfirmation by remember { mutableStateOf(false) }
  var sandboxPendingTermination by remember { mutableStateOf<ActiveSandbox?>(null) }

  if (showLaunchConfirmation) {
    AlertDialog(
      onDismissRequest = { showLaunchConfirmation = false },
      title = { Text(stringResource(R.string.sandbox_launch_confirmation_title)) },
      text = { Text(stringResource(R.string.sandbox_launch_confirmation_message)) },
      confirmButton = {
        TextButton(
          onClick = {
            showLaunchConfirmation = false
            onLaunchSandbox()
          },
        ) {
          Text(stringResource(R.string.sandbox_launch_confirmation_confirm))
        }
      },
      dismissButton = {
        TextButton(onClick = { showLaunchConfirmation = false }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }

  sandboxPendingTermination?.let { sandbox ->
    AlertDialog(
      onDismissRequest = { sandboxPendingTermination = null },
      title = { Text(stringResource(R.string.sandbox_terminate_confirmation_title)) },
      text = { Text(stringResource(R.string.sandbox_terminate_confirmation_message)) },
      confirmButton = {
        TextButton(
          onClick = {
            sandboxPendingTermination = null
            onTerminateSandbox(sandbox)
          },
        ) {
          Text(stringResource(R.string.sandbox_terminate_confirmation_confirm))
        }
      },
      dismissButton = {
        TextButton(onClick = { sandboxPendingTermination = null }) {
          Text(stringResource(R.string.sandbox_terminate_confirmation_dismiss))
        }
      },
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      DecisionPrincipleCard()
    }

    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.CloudQueue,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.sandbox_title),
              style = MaterialTheme.typography.titleLarge,
            )
          }

          Text(
            text =
              "Port ${state.blueprintConfig.port} • Template '${state.blueprintConfig.templateId}' • " +
                "CN=/${state.blueprintConfig.commonName} (${state.blueprintConfig.rsaBits}-bit RSA)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
          )

          if (!state.isE2bKeyConfigured) {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = AmberWarning.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f)),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Key,
                  contentDescription = null,
                  tint = AmberWarning,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = stringResource(R.string.sandbox_key_missing_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = AmberWarning,
                  )
                  Text(
                    text = stringResource(R.string.sandbox_key_missing_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }

          when (val ui = state.sandboxUiState) {
            SandboxUiState.Ready -> {
              Button(
                onClick = { showLaunchConfirmation = true },
                enabled = state.isE2bKeyConfigured,
                modifier =
                  Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("launch_sandbox_button"),
              ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sandbox_provision_cta))
              }
            }
            SandboxUiState.Provisioning -> {
              Button(
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Provisioning HTTPS Sandbox…")
              }
            }
            is SandboxUiState.Active -> {
              ActiveSandboxCard(
                sandbox = ui.sandbox,
                responsePreview = ui.lastResponsePreview,
                onProbe = { onProbeActiveSandbox(ui.sandbox) },
                onTerminate = { sandboxPendingTermination = ui.sandbox },
                onCopyUrl = { onCopyUrl("Sandbox HTTPS URL", ui.sandbox.publicUrl) },
              )
            }
            is SandboxUiState.Error -> {
              Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = ui.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                  OutlinedButton(
                    onClick = onResetPipeline,
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Text("Reset Pipeline")
                  }
                }
              }
            }
          }
        }
      }
    }

    items(state.pipelineStages, key = { it.id }) { stage ->
      PipelineStageCard(stage = stage)
    }
  }
}

@Composable
private fun DecisionPrincipleCard() {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = stringResource(R.string.decision_principle_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = stringResource(R.string.decision_principle_message),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}

@Composable
private fun ActiveSandboxCard(
  sandbox: ActiveSandbox,
  responsePreview: String?,
  onProbe: () -> Unit,
  onTerminate: () -> Unit,
  onCopyUrl: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = EmeraldVerified.copy(alpha = 0.1f),
    border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Sandbox Active • ${sandbox.sandboxId}",
            style = MaterialTheme.typography.titleMedium,
            color = EmeraldVerified,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = sandbox.publicUrl,
            style = MaterialTheme.typography.labelMedium,
          )
        }
        IconButton(onClick = onCopyUrl, modifier = Modifier.testTag("copy_sandbox_url_button")) {
          Icon(
            imageVector = Icons.Filled.ContentCopy,
            contentDescription = "Copy sandbox HTTPS URL",
          )
        }
      }

      if (!responsePreview.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.background,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = responsePreview.take(360),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(10.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onProbe,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("probe_active_sandbox_button"),
        ) {
          Icon(imageVector = Icons.Filled.Radar, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.sandbox_probe_active_cta))
        }
        OutlinedButton(
          onClick = onTerminate,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.heightIn(min = 48.dp).testTag("terminate_sandbox_button"),
        ) {
          Icon(imageVector = Icons.Filled.DeleteOutline, contentDescription = "Terminate sandbox")
        }
      }
    }
  }
}

@Composable
private fun PipelineStageCard(stage: PipelineStage) {
  val statusColor =
    when (stage.status) {
      PipelineStageStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
      PipelineStageStatus.RUNNING -> MaterialTheme.colorScheme.primary
      PipelineStageStatus.COMPLETED -> EmeraldVerified
      PipelineStageStatus.FAILED -> MaterialTheme.colorScheme.error
    }

  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border =
      BorderStroke(
        1.dp,
        if (stage.status == PipelineStageStatus.RUNNING) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.Top,
    ) {
      when (stage.status) {
        PipelineStageStatus.PENDING ->
          Icon(
            imageVector = Icons.Outlined.Schedule,
            contentDescription = "Pending",
            tint = statusColor,
            modifier = Modifier.size(22.dp),
          )
        PipelineStageStatus.RUNNING ->
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            strokeWidth = 2.5.dp,
            color = statusColor,
          )
        PipelineStageStatus.COMPLETED ->
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = "Completed",
            tint = statusColor,
            modifier = Modifier.size(22.dp),
          )
        PipelineStageStatus.FAILED ->
          Icon(
            imageVector = Icons.Filled.Error,
            contentDescription = "Failed",
            tint = statusColor,
            modifier = Modifier.size(22.dp),
          )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(text = stage.title, style = MaterialTheme.typography.titleMedium)
        Text(
          text = stage.commandPreview,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (stage.detail.isNotBlank()) {
          Text(
            text = stage.detail,
            style = MaterialTheme.typography.bodySmall,
            color = statusColor,
          )
        }
      }
    }
  }
}
