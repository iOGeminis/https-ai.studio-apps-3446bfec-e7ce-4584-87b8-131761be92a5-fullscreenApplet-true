package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.SandboxFirestoreRepository
import com.example.data.SandboxPreferencesRepository
import com.example.ui.SandboxDestination
import com.example.ui.SandboxViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.screens.BlueprintScreen
import com.example.ui.screens.ProbeScreen
import com.example.ui.screens.SandboxScreen
import com.example.ui.theme.SandboxTlsTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      SandboxTlsTheme {
        AppContent()
      }
    }
  }
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser
  if (user == null) {
    AuthScreen(onAuthSuccess = {})
  } else {
    key(user.uid) {
      SandboxTlsApp(currentUser = user)
    }
  }
}

private data class NavTabItem(
  val destination: SandboxDestination,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val navItems =
  listOf(
    NavTabItem(
      destination = SandboxDestination.PROBE,
      labelRes = R.string.nav_probe,
      selectedIcon = Icons.Filled.Radar,
      unselectedIcon = Icons.Outlined.Radar,
      testTag = "nav_tab_probe",
    ),
    NavTabItem(
      destination = SandboxDestination.SANDBOX,
      labelRes = R.string.nav_sandbox,
      selectedIcon = Icons.Filled.CloudQueue,
      unselectedIcon = Icons.Outlined.CloudQueue,
      testTag = "nav_tab_sandbox",
    ),
    NavTabItem(
      destination = SandboxDestination.BLUEPRINT,
      labelRes = R.string.nav_blueprint,
      selectedIcon = Icons.Filled.Code,
      unselectedIcon = Icons.Outlined.Code,
      testTag = "nav_tab_blueprint",
    ),
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SandboxTlsApp(
  currentUser: FirebaseUser,
  viewModel: SandboxViewModel =
    viewModel(
      key = currentUser.uid,
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            SandboxViewModel(
              firestoreRepo = SandboxFirestoreRepository(db),
              prefsRepo = SandboxPreferencesRepository(app.applicationContext),
              currentUserId = currentUser.uid,
            )
          }
        },
    ),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val cloudProbeLogsState by viewModel.cloudProbeLogs.collectAsStateWithLifecycle()
  val cloudBlueprintsState by viewModel.cloudBlueprints.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val context = LocalContext.current
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val clipboardManager = LocalClipboardManager.current
  val copiedSuffix = stringResource(R.string.copied_to_clipboard)

  LaunchedEffect(state.statusBannerMessage) {
    val msg = state.statusBannerMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearBannerMessage()
    }
  }

  val copyWithFeedback: (String, String) -> Unit = { label, text ->
    clipboardManager.setText(AnnotatedString(text))
    scope.launch {
      snackbarHostState.showSnackbar("$label — $copiedSuffix")
    }
  }

  BackHandler(enabled = state.currentTab != SandboxDestination.PROBE) {
    viewModel.selectTab(SandboxDestination.PROBE)
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        CenterAlignedTopAppBar(
          title = {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleLarge,
            )
          },
          actions = {
            IconButton(
              onClick = { signOut(credentialManager = credentialManager, scope = scope) },
              modifier = Modifier.testTag("sign_out_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = stringResource(R.string.auth_sign_out),
              )
            }
          },
          colors =
            TopAppBarDefaults.centerAlignedTopAppBarColors(
              containerColor = MaterialTheme.colorScheme.background,
            ),
        )
      },
      bottomBar = {
        if (!useRail) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            navItems.forEach { item ->
              val selected = state.currentTab == item.destination
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(item.destination) },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = stringResource(item.labelRes),
                  )
                },
                label = { Text(stringResource(item.labelRes)) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
      ) {
        if (useRail) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            navItems.forEach { item ->
              val selected = state.currentTab == item.destination
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(item.destination) },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = stringResource(item.labelRes),
                  )
                },
                label = { Text(stringResource(item.labelRes)) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }

        Box(
          modifier = Modifier.weight(1f).fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
            when (state.currentTab) {
              SandboxDestination.PROBE ->
                ProbeScreen(
                  state = state,
                  cloudProbeLogsState = cloudProbeLogsState,
                  onUrlChange = viewModel::updateProbeUrl,
                  onMethodChange = viewModel::updateProbeMethod,
                  onAllowSelfSignedChange = viewModel::updateAllowSelfSigned,
                  onRunProbe = { viewModel.runProbe() },
                  onRetryWithSelfSigned = {
                    viewModel.runProbe(overrideSelfSigned = true)
                  },
                  onSelectCloudLog = viewModel::loadCloudProbeLog,
                  onDeleteCloudLog = viewModel::deleteCloudProbeLog,
                  onCopyText = copyWithFeedback,
                )

              SandboxDestination.SANDBOX ->
                SandboxScreen(
                  state = state,
                  onLaunchSandbox = viewModel::launchHttpsSandboxPipeline,
                  onProbeActiveSandbox = viewModel::probeActiveSandbox,
                  onTerminateSandbox = viewModel::terminateActiveSandbox,
                  onResetPipeline = viewModel::resetPipelineState,
                  onCopyUrl = copyWithFeedback,
                )

              SandboxDestination.BLUEPRINT ->
                BlueprintScreen(
                  config = state.blueprintConfig,
                  cloudBlueprintsState = cloudBlueprintsState,
                  onPortChange = viewModel::updatePortInput,
                  onCommonNameChange = viewModel::updateCommonName,
                  onTemplateChange = viewModel::updateTemplateId,
                  onRsaBitsChange = viewModel::updateRsaBits,
                  onValidityDaysChange = viewModel::updateValidityDays,
                  onHandlerModeChange = viewModel::updateHandlerMode,
                  onSaveBlueprintToCloud = viewModel::saveCurrentBlueprintToCloud,
                  onApplyCloudBlueprint = viewModel::applyCloudBlueprint,
                  onDeleteCloudBlueprint = viewModel::deleteCloudBlueprint,
                  onCopyCode = copyWithFeedback,
                )
            }
          }
        }
      }
    }
  }
}
