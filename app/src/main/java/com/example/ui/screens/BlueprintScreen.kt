package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BlueprintGenerator
import com.example.domain.BlueprintConfig
import com.example.domain.CloudSyncState
import com.example.domain.SavedBlueprint
import com.example.domain.ServerHandlerMode
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun BlueprintScreen(
  config: BlueprintConfig,
  cloudBlueprintsState: CloudSyncState<List<SavedBlueprint>>,
  onPortChange: (String) -> Unit,
  onCommonNameChange: (String) -> Unit,
  onTemplateChange: (String) -> Unit,
  onRsaBitsChange: (Int) -> Unit,
  onValidityDaysChange: (Int) -> Unit,
  onHandlerModeChange: (ServerHandlerMode) -> Unit,
  onSaveBlueprintToCloud: (String) -> Unit,
  onApplyCloudBlueprint: (SavedBlueprint) -> Unit,
  onDeleteCloudBlueprint: (String) -> Unit,
  onCopyCode: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val openSslCmd = BlueprintGenerator.openSslCommand(config)
  val pythonServer = BlueprintGenerator.pythonServerSource(config)
  val fullTsCode = BlueprintGenerator.fullTypeScriptSnippet(config)
  var blueprintName by remember { mutableStateOf("Port ${config.port} TLS") }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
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
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.Code,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.blueprint_title),
              style = MaterialTheme.typography.titleLarge,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedTextField(
              value = config.port.toString(),
              onValueChange = onPortChange,
              label = { Text("HTTPS Port") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
              modifier = Modifier.weight(1f).testTag("blueprint_port_input"),
            )
            OutlinedTextField(
              value = config.templateId,
              onValueChange = onTemplateChange,
              label = { Text("Template") },
              singleLine = true,
              textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
              modifier = Modifier.weight(1f).testTag("blueprint_template_input"),
            )
          }

          OutlinedTextField(
            value = config.commonName,
            onValueChange = onCommonNameChange,
            label = { Text("X.509 Subject Common Name (/CN=...)") },
            singleLine = true,
            textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            modifier = Modifier.fillMaxWidth().testTag("blueprint_cn_input"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("RSA Key Size", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(2048, 4096).forEach { bits ->
                FilterChip(
                  selected = config.rsaBits == bits,
                  onClick = { onRsaBitsChange(bits) },
                  label = { Text("$bits-bit", style = MaterialTheme.typography.labelSmall) },
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Cert Validity", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(1, 7, 30).forEach { days ->
                FilterChip(
                  selected = config.validityDays == days,
                  onClick = { onValidityDaysChange(days) },
                  label = { Text("${days}d", style = MaterialTheme.typography.labelSmall) },
                )
              }
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Python HTTPS Handler", style = MaterialTheme.typography.bodyMedium)
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              ServerHandlerMode.entries.forEach { mode ->
                FilterChip(
                  selected = config.handlerMode == mode,
                  onClick = { onHandlerModeChange(mode) },
                  label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = blueprintName,
              onValueChange = { blueprintName = it.take(80) },
              label = { Text("Cloud Blueprint Name") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("blueprint_cloud_name_input"),
            )
            OutlinedButton(
              onClick = { onSaveBlueprintToCloud(blueprintName) },
              enabled = blueprintName.isNotBlank(),
              modifier = Modifier.heightIn(min = 52.dp).testTag("save_blueprint_cloud_button"),
            ) {
              Icon(imageVector = Icons.Filled.CloudUpload, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.blueprint_save_cloud))
            }
          }

          Button(
            onClick = { onCopyCode("Full E2B TypeScript Snippet", fullTsCode) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("copy_full_snippet_button"),
          ) {
            Icon(imageVector = Icons.Filled.ContentCopy, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.blueprint_copy_all))
          }
        }
      }
    }

    item {
      SavedCloudBlueprintsCard(
        cloudState = cloudBlueprintsState,
        onApply = onApplyCloudBlueprint,
        onDelete = onDeleteCloudBlueprint,
      )
    }

    item {
      CodeSnippetCard(
        title = "1. OpenSSL Self-Signed Certificate",
        code = openSslCmd,
        onCopy = { onCopyCode("OpenSSL Command", openSslCmd) },
        tag = "copy_openssl_button",
      )
    }

    item {
      CodeSnippetCard(
        title = "2. server.py (Python TLS Server)",
        code = pythonServer,
        onCopy = { onCopyCode("server.py", pythonServer) },
        tag = "copy_server_py_button",
      )
    }

    item {
      CodeSnippetCard(
        title = "3. E2B SDK TypeScript Workflow",
        code = fullTsCode,
        onCopy = { onCopyCode("TypeScript Workflow", fullTsCode) },
        tag = "copy_ts_workflow_button",
      )
    }
  }
}

@Composable
private fun SavedCloudBlueprintsCard(
  cloudState: CloudSyncState<List<SavedBlueprint>>,
  onApply: (SavedBlueprint) -> Unit,
  onDelete: (String) -> Unit,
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
        Text("Saved Cloud Blueprints", style = MaterialTheme.typography.titleMedium)
      }

      when (cloudState) {
        CloudSyncState.Loading -> {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(
              text = "Syncing blueprints from Firestore…",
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
              text = "Save custom port and OpenSSL presets above to access them on any device.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            cloudState.data.forEach { bp ->
              Surface(
                onClick = { onApply(bp) },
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
                      text = bp.name,
                      style = MaterialTheme.typography.titleMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = ":${bp.port} • CN=${bp.commonName} • RSA-${bp.rsaBits} • ${bp.handlerMode}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  IconButton(onClick = { onDelete(bp.id) }) {
                    Icon(
                      imageVector = Icons.Filled.DeleteOutline,
                      contentDescription = "Delete blueprint",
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

@Composable
private fun CodeSnippetCard(
  title: String,
  code: String,
  onCopy: () -> Unit,
  tag: String,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Terminal,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(title, style = MaterialTheme.typography.titleMedium)
        }
        IconButton(onClick = onCopy, modifier = Modifier.testTag(tag)) {
          Icon(
            imageVector = Icons.Filled.ContentCopy,
            contentDescription = "Copy $title",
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
          text = code,
          style = MaterialTheme.typography.labelSmall,
          modifier = Modifier.horizontalScroll(rememberScrollState()).padding(12.dp),
        )
      }
    }
  }
}
