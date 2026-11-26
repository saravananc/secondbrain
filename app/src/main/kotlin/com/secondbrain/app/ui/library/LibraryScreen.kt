package com.secondbrain.app.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.secondbrain.app.SecondBrainApp
import com.secondbrain.app.data.media.PhotoPermissionState
import com.secondbrain.app.ui.components.EmptyState
import com.secondbrain.app.ui.components.FilterChipsRow
import com.secondbrain.app.ui.components.ItemCard
import com.secondbrain.app.ui.components.PhotoPermissionRationaleDialog
import com.secondbrain.app.ui.components.SearchBar
import com.secondbrain.app.ui.components.TagChip
import com.secondbrain.app.ui.components.findActivity
import com.secondbrain.app.ui.theme.BrandColors
import com.secondbrain.app.ui.theme.Radii
import com.secondbrain.app.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
  viewModel: LibraryViewModel,
  onOpenCapture: () -> Unit,
  onOpenSettings: () -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val syncManager = remember(context) {
    (context.applicationContext as SecondBrainApp).container.screenshotSyncManager
  }
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val listState = rememberLazyListState()
  val lifecycleOwner = LocalLifecycleOwner.current
  var lastTopItemId by remember { mutableStateOf<String?>(null) }
  var showRationale by remember { mutableStateOf(false) }

  // Keep newly inserted top items visible when the user is near the top of the list
  val topItemId = state.items.firstOrNull()?.id
  LaunchedEffect(topItemId) {
    if (topItemId != null && lastTopItemId != null && topItemId != lastTopItemId) {
      if (listState.firstVisibleItemIndex <= 4) {
        listState.scrollToItem(0)
      }
    }
    lastTopItemId = topItemId
  }

  // Sync screenshots whenever returning to foreground
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissionState()
        viewModel.syncNow { res ->
          if (res.isFirstBaseline) {
            onShowMessage("Screenshot sync is on — new screenshots will appear here.")
          } else if (res.added > 0) {
            val plural = if (res.added == 1) "screenshot" else "screenshots"
            onShowMessage("Added ${res.added} new $plural")
          }
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) {
    viewModel.onPermissionPromptResult { res, perm ->
      when {
        perm == PhotoPermissionState.DENIED -> {
          onShowMessage("Photo permission required for screenshot sync")
          onOpenSettings()
        }
        res.isFirstBaseline -> onShowMessage("Screenshot sync is on — new screenshots will appear here.")
        res.added > 0 -> onShowMessage("Added ${res.added} new screenshot(s)")
      }
    }
  }

  val shouldLoadMore by remember {
    derivedStateOf {
      val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
      state.hasMore && lastVisible >= (state.items.size - 5).coerceAtLeast(0)
    }
  }
  LaunchedEffect(shouldLoadMore) {
    if (shouldLoadMore) viewModel.loadMore()
  }

  val hasActiveFilters =
    state.selectedType != null || state.selectedTag != null || state.searchInput.isNotBlank()

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(BrandColors.Background),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = Spacing.Lg)
          .padding(top = Spacing.Md, bottom = Spacing.Sm),
      ) {
        Column {
          Text(text = "Library", style = MaterialTheme.typography.headlineMedium)
          Text(
            text = "${state.totalCount} saved",
            style = MaterialTheme.typography.bodySmall,
            fontSize = 13.sp,
          )
        }

        Surface(
          shape = RoundedCornerShape(Radii.Chip),
          color = if (state.syncActive) BrandColors.PrimarySoft else BrandColors.Surface,
          border = BorderStroke(1.dp, if (state.syncActive) BrandColors.Primary else BrandColors.Border),
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(Radii.Chip))
            .clickable(onClick = onOpenSettings)
            .semantics { contentDescription = "Screenshot sync and settings" },
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Outlined.Collections,
              contentDescription = null,
              tint = if (state.syncActive) BrandColors.Primary else BrandColors.TextMuted,
              modifier = Modifier.size(20.dp),
            )
            Box(
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 9.dp, end = 9.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(if (state.syncActive) BrandColors.Success else BrandColors.Border),
            )
          }
        }
      }

      Box(modifier = Modifier.padding(horizontal = Spacing.Lg)) {
        SearchBar(value = state.searchInput, onValueChange = viewModel::onSearchChange)
      }
      Spacer(Modifier.height(Spacing.Sm))

      if (state.selectedTag != null) {
        Row(
          modifier = Modifier
            .padding(horizontal = Spacing.Lg)
            .padding(bottom = Spacing.Xs),
        ) {
          TagChip(
            tag = state.selectedTag!!,
            active = true,
            removable = true,
            onClick = { viewModel.onSelectTag(null) },
          )
        }
      }

      FilterChipsRow(
        selectedType = state.selectedType,
        onSelectType = viewModel::onSelectType,
        totalCount = state.totalCount,
        byType = state.byType,
      )
      Spacer(Modifier.height(Spacing.Xs))

      PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = {
          viewModel.syncNow { res ->
            if (res.added > 0) {
              val plural = if (res.added == 1) "screenshot" else "screenshots"
              onShowMessage("Added ${res.added} new $plural")
            }
          }
        },
        modifier = Modifier.weight(1f),
      ) {
        LazyColumn(
          state = listState,
          contentPadding = PaddingValues(
            start = Spacing.Lg,
            end = Spacing.Lg,
            top = Spacing.Sm,
            bottom = 96.dp,
          ),
          verticalArrangement = Arrangement.spacedBy(Spacing.Md),
          modifier = Modifier.fillMaxSize(),
        ) {
          if (state.items.isEmpty()) {
            item(key = "empty") {
              EmptyState(
                hasActiveFilters = hasActiveFilters,
                onClearFilters = viewModel::clearFilters,
                showScreenshotCta = !state.syncActive,
                onEnableScreenshotSync = {
                  val activity = context.findActivity()
                  if (activity != null && syncManager.shouldShowRationale(activity)) {
                    showRationale = true
                  } else {
                    permissionLauncher.launch(syncManager.requiredPermissions())
                  }
                },
                onOpenCapture = onOpenCapture,
              )
            }
          } else {
            items(state.items, key = { it.id }) { item ->
              ItemCard(
                item = item,
                onDelete = { target ->
                  viewModel.deleteItem(target) { onShowMessage("Deleted") }
                },
                onPressTag = { tag -> viewModel.onSelectTag(tag) },
              )
            }
          }
        }
      }
    }

    ExtendedFloatingActionButton(
      onClick = onOpenCapture,
      containerColor = BrandColors.Primary,
      contentColor = Color.White,
      shape = RoundedCornerShape(Radii.Chip),
      icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
      text = { Text("Capture", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(Spacing.Lg),
    )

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
