package com.secondbrain.app

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.secondbrain.app.ui.capture.CaptureScreen
import com.secondbrain.app.ui.capture.CaptureViewModel
import com.secondbrain.app.ui.insights.InsightsScreen
import com.secondbrain.app.ui.insights.InsightsViewModel
import com.secondbrain.app.ui.library.LibraryScreen
import com.secondbrain.app.ui.library.LibraryViewModel
import com.secondbrain.app.ui.settings.SettingsScreen
import com.secondbrain.app.ui.settings.SettingsViewModel
import com.secondbrain.app.ui.theme.BrandColors
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object LibraryRoute : NavKey
@Serializable data object InsightsRoute : NavKey
@Serializable data object CaptureRoute : NavKey
@Serializable data object SettingsRoute : NavKey

fun parseDeepLinkRoute(uri: Uri?): NavKey? {
  if (uri == null || uri.scheme != "secondbrain") return null
  return when (uri.host?.lowercase()) {
    "library" -> LibraryRoute
    "insights" -> InsightsRoute
    "capture" -> CaptureRoute
    "settings" -> SettingsRoute
    else -> null
  }
}

@Composable
fun MainNavigation(
  deepLinkRequest: Pair<Long, NavKey>? = null,
) {
  val context = LocalContext.current
  val container = remember(context) {
    (context.applicationContext as SecondBrainApp).container
  }

  val backStack = rememberNavBackStack(LibraryRoute)
  val currentKey = backStack.lastOrNull() ?: LibraryRoute
  val isRootTab = currentKey == LibraryRoute || currentKey == InsightsRoute

  LaunchedEffect(deepLinkRequest?.first) {
    val target = deepLinkRequest?.second ?: return@LaunchedEffect
    when (target) {
      LibraryRoute, InsightsRoute -> {
        backStack.clear()
        backStack.add(target)
      }
      CaptureRoute, SettingsRoute -> {
        if (backStack.lastOrNull() != target) {
          if (backStack.isEmpty()) backStack.add(LibraryRoute)
          backStack.add(target)
        }
      }
      else -> Unit
    }
  }

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val showMessage: (String) -> Unit = { msg ->
    scope.launch {
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(msg)
    }
  }

  val libraryViewModel: LibraryViewModel = viewModel(
    factory = LibraryViewModel.factory(container),
  )
  val insightsViewModel: InsightsViewModel = viewModel(
    factory = InsightsViewModel.factory(container),
  )

  Scaffold(
    containerColor = BrandColors.Background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      if (isRootTab) {
        NavigationBar(containerColor = BrandColors.Surface) {
          NavigationBarItem(
            selected = currentKey == LibraryRoute,
            onClick = {
              if (currentKey != LibraryRoute) {
                backStack.clear()
                backStack.add(LibraryRoute)
              }
            },
            icon = { Icon(Icons.Outlined.Bookmarks, contentDescription = null) },
            label = { Text("Library", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
            colors = NavigationBarItemDefaults.colors(
              selectedIconColor = BrandColors.Primary,
              selectedTextColor = BrandColors.Primary,
              indicatorColor = BrandColors.PrimarySoft,
              unselectedIconColor = BrandColors.TextMuted,
              unselectedTextColor = BrandColors.TextMuted,
            ),
          )
          NavigationBarItem(
            selected = currentKey == InsightsRoute,
            onClick = {
              if (currentKey != InsightsRoute) {
                backStack.clear()
                backStack.add(InsightsRoute)
              }
            },
            icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
            label = { Text("Brain & Report", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
            colors = NavigationBarItemDefaults.colors(
              selectedIconColor = BrandColors.Primary,
              selectedTextColor = BrandColors.Primary,
              indicatorColor = BrandColors.PrimarySoft,
              unselectedIconColor = BrandColors.TextMuted,
              unselectedTextColor = BrandColors.TextMuted,
            ),
          )
        }
      }
    },
  ) { innerPadding ->
    NavDisplay(
      entryDecorators = listOf(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
      ),
      backStack = backStack,
      onBack = { backStack.removeLastOrNull() },
      entryProvider = entryProvider {
        entry<LibraryRoute> {
          LibraryScreen(
            viewModel = libraryViewModel,
            onOpenCapture = { backStack.add(CaptureRoute) },
            onOpenSettings = { backStack.add(SettingsRoute) },
            onShowMessage = showMessage,
            modifier = Modifier.padding(innerPadding),
          )
        }
        entry<InsightsRoute> {
          InsightsScreen(
            viewModel = insightsViewModel,
            onOpenTagInLibrary = { tag ->
              libraryViewModel.applyFilterFromInsights(type = null, tag = tag)
              backStack.clear()
              backStack.add(LibraryRoute)
            },
            onOpenTypeInLibrary = { type ->
              libraryViewModel.applyFilterFromInsights(type = type, tag = null)
              backStack.clear()
              backStack.add(LibraryRoute)
            },
            onShowMessage = showMessage,
            modifier = Modifier.padding(innerPadding),
          )
        }
        entry<CaptureRoute> {
          val captureViewModel: CaptureViewModel = viewModel(
            factory = CaptureViewModel.factory(container, context),
          )
          CaptureScreen(
            viewModel = captureViewModel,
            onBack = { backStack.removeLastOrNull() },
            onShowMessage = showMessage,
          )
        }
        entry<SettingsRoute> {
          val settingsViewModel: SettingsViewModel = viewModel(
            factory = SettingsViewModel.factory(container, context),
          )
          SettingsScreen(
            viewModel = settingsViewModel,
            onBack = { backStack.removeLastOrNull() },
            onShowMessage = showMessage,
          )
        }
      },
    )
  }
}
