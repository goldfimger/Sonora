package com.example.core.youtube

import android.content.Context
import android.view.View
import android.webkit.WebView

/**
 * Custom WebView that keeps HTML5 audio playback alive when hidden behind another tab or when the
 * app is backgrounded, while allowing View.INVISIBLE to disable GPU compositing and touch capture.
 */
class BackgroundWebView(context: Context) : WebView(context) {
  @Volatile var allowBackgroundPlayback: Boolean = true

  override fun onWindowVisibilityChanged(visibility: Int) {
    if (allowBackgroundPlayback && visibility != View.VISIBLE) {
      super.onWindowVisibilityChanged(View.VISIBLE)
    } else {
      super.onWindowVisibilityChanged(visibility)
    }
  }

  override fun dispatchWindowVisibilityChanged(visibility: Int) {
    if (allowBackgroundPlayback && visibility != View.VISIBLE) {
      super.dispatchWindowVisibilityChanged(View.VISIBLE)
    } else {
      super.dispatchWindowVisibilityChanged(visibility)
    }
  }
}
