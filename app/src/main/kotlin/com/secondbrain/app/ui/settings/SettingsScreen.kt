package com.secondbrain.app.ui.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.secondbrain.app.SecondBrainApp
import com.secondbrain.app.data.media.PhotoPermissionState
import com.secondbrain.app.domain.format.Formatters
import com.secondbrain.app.ui.components.PhotoPermissionRationaleDialog
import com.secondbrain.app.ui.components.findActivity
import com.secondbrain.app.ui.components.openAppPermissionSettings
import com.secondbrain.app.ui.theme.BrandColors
import com.secondbrain.app.ui.theme.Radii
import com.secondbrain.app.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  viewModel: SettingsViewModel,
  onBack: () -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val syncManager = remember(context) {
    (context.applicationContext as SecondBrainApp).container.screenshotSyncManager
  }
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val lifecycleOwner = LocalLifecycleOwner.current
  var showRationale by remember { mutableStateOf(false) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissionState()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) {
    val permState = syncManager.getPhotoPermissionState()
    val activity = context.findActivity()
    if (permState == PhotoPermissionState.DENIED && activity != null && !syncManager.shouldShowRationale(activity)) {
      viewModel.onPermissionGrantedAndSync {
        onShowMessage("Photo permission denied — open System Settings to allow access.")
      }
    } else {
      viewModel.onPermissionGrantedAndSync(onShowMessage)
    }
  }

  val requestPhotosWithRationale: () -> Unit = {
    val activity = context.findActivity()
    if (activity != null && syncManager.shouldShowRationale(activity)) {
      showRationale = true
    } else {
      permissionLauncher.launch(syncManager.requiredPermissions())
    }
  }

  val permissionLabel = when (state.permissionState) {
    PhotoPermissionState.LIMITED -> "Limited access (selected photos only)"
    PhotoPermissionState.GRANTED -> "Granted (photos only)"
    PhotoPermissionState.DENIED -> "Denied or not granted"
  }

  val lastSyncLabel = state.lastSyncAt?.let { iso ->
    "${Formatters.formatRelativeTime(iso)} ($iso)"
  } ?: "Never synced"

  Scaffold(
    containerColor = BrandColors.Background,
    topBar = {
      TopAppBar(
        title = { Text("Settings", fontWeight = FontWeight.SemiBold) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = BrandColors.Surface,
          titleContentColor = BrandColors.Text,
        ),
      )
    },
  ) { innerPadding ->
    Column(
      verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(Spacing.Lg),
    ) {
      Surface(
        shape = RoundedCornerShape(Radii.Card),
        color = BrandColors.Surface,
        border = BorderStroke(1.dp, BrandColors.Border),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(Spacing.Md),
          modifier = Modifier.padding(Spacing.Lg),
        ) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier
                .weight(1f)
                .padding(end = Spacing.Md),
            ) {
              Text("Automatic Screenshot Sync", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Imports new screenshots in the background via MediaStore and when returning to Second Brain.",
                style = MaterialTheme.typography.bodyLarge,
                color = BrandColors.TextMuted,
                fontSize = 14.sp,
              )
            }
            Switch(
              checked = state.enabled && state.permissionState != PhotoPermissionState.DENIED,
              onCheckedChange = { checked ->
                if (!checked) {
                  viewModel.disableSync(onShowMessage)
                } else if (syncManager.getPhotoPermissionState() == PhotoPermissionState.DENIED) {
                  requestPhotosWithRationale()
                } else {
                  viewModel.onPermissionGrantedAndSync(onShowMessage)
                }
              },
            )
          }

          HorizontalDivider(color = BrandColors.Border)

          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Photo permission", style = MaterialTheme.typography.bodySmall)
            Text(permissionLabel, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = BrandColors.Text)
          }

          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Last sync", style = MaterialTheme.typography.bodySmall)
            Text(lastSyncLabel, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = BrandColors.Text)
          }

          if (state.permissionState == PhotoPermissionState.LIMITED) {
            Surface(
              shape = RoundedCornerShape(Radii.Button),
              color = BrandColors.PrimarySoft,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
                modifier = Modifier.padding(Spacing.Md),
              ) {
                Icon(
                  Icons.Outlined.Info,
                  contentDescription = null,
                  tint = BrandColors.Primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "You granted limited photo access. Second Brain can only sync screenshots you make visible to the app.",
                  fontSize = 13.sp,
                  lineHeight = 18.sp,
                  color = BrandColors.Text,
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                  TextButton(
                    onClick = { permissionLauncher.launch(syncManager.requiredPermissions()) },
                  ) {
                    Text("Choose allowed photos", fontWeight = FontWeight.SemiBold)
                  }
                }
              }
            }
          }

          if (state.permissionState == PhotoPermissionState.DENIED) {
            Button(
              onClick = { openAppPermissionSettings(context) },
              shape = RoundedCornerShape(Radii.Button),
              colors = ButtonDefaults.buttonColors(
                containerColor = BrandColors.PrimarySoft,
                contentColor = BrandColors.Primary,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp),
            ) {
              Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(Spacing.Sm))
              Text("Open System Settings", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
          }

          Button(
            onClick = {
              if (syncManager.getPhotoPermissionState() == PhotoPermissionState.DENIED) {
                requestPhotosWithRationale()
              } else {
                viewModel.syncNow(onShowMessage)
              }
            },
            enabled = !state.syncing,
            shape = RoundedCornerShape(Radii.Button),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 46.dp),
          ) {
            Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.Sm))
            Text(
              text = if (state.syncing) "Syncing…" else "Sync now",
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(Radii.Card),
        color = BrandColors.Surface,
        border = BorderStroke(1.dp, BrandColors.Border),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
          modifier = Modifier.padding(Spacing.Lg),
        ) {
          Text("How local storage works", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "All notes, links, and copied screenshots live privately on your device in Room SQLite (with FTS4 search) and app-private storage. Uninstalling the app deletes everything.",
            style = MaterialTheme.typography.bodyLarge,
            color = BrandColors.TextMuted,
            fontSize = 14.sp,
          )
        }
      }
    }

    if (showRationale) {
      PhotoPermissionRationaleDialog(
        onConfirm = {
          showRationale = false
          permissionLauncher.launch(syncManager.requiredPermissions())
        },
        onDismiss = { showRationale = false },
      )
    }
  }
}
