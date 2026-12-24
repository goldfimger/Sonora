package com.example.core.youtube

import android.content.Context
import android.view.View
import android.webkit.WebView

/**
 * Custom WebView that keeps HTML5 media playback running when the app is backgrounded or when
 * another tab is shown above it.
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
}
