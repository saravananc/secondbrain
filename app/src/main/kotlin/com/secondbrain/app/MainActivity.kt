package com.secondbrain.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import com.secondbrain.app.ui.theme.BrandColors
import com.secondbrain.app.ui.theme.SecondBrainTheme

class MainActivity : ComponentActivity() {
  private var deepLinkRequest by mutableStateOf<Pair<Long, NavKey>?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    handleIncomingIntent(intent)
    enableEdgeToEdge()
    setContent {
      SecondBrainTheme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = BrandColors.Background,
        ) {
          MainNavigation(deepLinkRequest = deepLinkRequest)
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncomingIntent(intent)
  }

  private fun handleIncomingIntent(incoming: Intent?) {
    if (incoming?.action != Intent.ACTION_VIEW) return
    parseDeepLinkRoute(incoming.data)?.let { key ->
      deepLinkRequest = System.nanoTime() to key
    }
  }
}
