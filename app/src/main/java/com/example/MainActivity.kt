package com.example

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.configureAppCheck
import com.example.ui.SonoraViewModel
import com.example.ui.navigation.SonoraApp
import com.example.ui.theme.SonoraTheme

class MainActivity : ComponentActivity() {
  private val viewModel: SonoraViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure Firebase App Check with launch intent before any UI or Firebase calls.
    configureAppCheck(this, intent)
    handleShareIntent(intent)

    window.setFlags(
      WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
      WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
    )
    enableEdgeToEdge()
    setContent {
      val prefs by viewModel.preferences.collectAsStateWithLifecycle()
      SonoraTheme(
        themeMode = prefs.themeMode,
        dynamicColor = prefs.dynamicColor,
      ) {
        SonoraApp(viewModel = viewModel)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleShareIntent(intent)
  }

  private fun handleShareIntent(intent: Intent?) {
    if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
      val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
      viewModel.handleIncomingShareText(sharedText)
    }
  }
}
