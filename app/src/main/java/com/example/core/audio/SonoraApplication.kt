package com.example.core.audio

import android.app.Application
import android.content.ComponentCallbacks2

/**
 * Application subclass that trims Sonora's lightweight artwork cache cleanly under memory pressure
 * so Android's low-memory killer avoids closing the app on 3 GB RAM devices.
 */
class SonoraApplication : Application() {
  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    when {
      level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> TrackArtworkCache.trim()
      level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> TrackArtworkCache.clear()
    }
  }

  override fun onLowMemory() {
    super.onLowMemory()
    TrackArtworkCache.clear()
  }
}
