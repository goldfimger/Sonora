package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.youtube.BackgroundWebView
import com.example.core.youtube.YouTubeMusicBridge
import com.example.core.youtube.YouTubePlaybackSnapshot

private const val YTM_HOME_URL = "https://music.youtube.com/"

private val IN_APP_HOSTS =
  listOf(
    "music.youtube.com",
    "youtube.com",
    "www.youtube.com",
    "m.youtube.com",
    "youtu.be",
    "accounts.google.com",
    "accounts.youtube.com",
    "myaccount.google.com",
    "consent.youtube.com",
    "consent.google.com",
  )

private fun isAllowedInAppHost(host: String?): Boolean {
  if (host.isNullOrBlank()) return false
  val lower = host.lowercase()
  return IN_APP_HOSTS.any { lower == it || lower.endsWith(".$it") }
}

interface YouTubeRemoteController {
  fun play()
  fun pause()
  fun togglePlayPause()
  fun next()
  fun previous()
  fun seekTo(positionMs: Long)
}

/**
 * Full-screen, lightweight persistent YouTube Music WebView without a redundant browser toolbar.
 * Avoids extra GPU offscreen layer allocation (LAYER_TYPE_NONE), hides with View.INVISIBLE when
 * another tab is active (preventing touch blocking and GPU overdraw while keeping background audio
 * alive), persists login cookies reliably, and recovers cleanly if Android's LMK kills the renderer.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeMusicScreen(
  isVisible: Boolean,
  targetUrl: String?,
  onConsumeTargetUrl: () -> Unit,
  onMediaUpdate: (YouTubePlaybackSnapshot) -> Unit,
  onRegisterController: (YouTubeRemoteController?) -> Unit,
  contentPadding: PaddingValues,
) {
  var webViewRef by remember { mutableStateOf<BackgroundWebView?>(null) }
  var canGoBack by remember { mutableStateOf(false) }
  var currentUrl by remember { mutableStateOf(YTM_HOME_URL) }
  var loadProgress by remember { mutableIntStateOf(0) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var rendererCrashed by remember { mutableStateOf(false) }
  var recreateToken by remember { mutableIntStateOf(0) }

  val jsBridge = remember {
    YouTubeMusicBridge { snapshot ->
      onMediaUpdate(snapshot)
    }
  }

  // Persist login session cookies whenever the app pauses/stops or leaves the tab.
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
        runCatching { CookieManager.getInstance().flush() }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      runCatching { CookieManager.getInstance().flush() }
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  LaunchedEffect(isVisible) {
    webViewRef?.visibility = if (isVisible) View.VISIBLE else View.INVISIBLE
    if (!isVisible) {
      runCatching { CookieManager.getInstance().flush() }
    }
  }

  BackHandler(enabled = isVisible && canGoBack) {
    webViewRef?.goBack()
  }

  LaunchedEffect(webViewRef) {
    val view = webViewRef
    if (view == null) {
      onRegisterController(null)
    } else {
      onRegisterController(
        object : YouTubeRemoteController {
          override fun play() {
            view.post { view.evaluateJavascript("window.__sonoraPlay && window.__sonoraPlay();", null) }
          }

          override fun pause() {
            view.post { view.evaluateJavascript("window.__sonoraPause && window.__sonoraPause();", null) }
          }

          override fun togglePlayPause() {
            view.post { view.evaluateJavascript("window.__sonoraToggle && window.__sonoraToggle();", null) }
          }

          override fun next() {
            view.post { view.evaluateJavascript("window.__sonoraNext && window.__sonoraNext();", null) }
          }

          override fun previous() {
            view.post { view.evaluateJavascript("window.__sonoraPrev && window.__sonoraPrev();", null) }
          }

          override fun seekTo(positionMs: Long) {
            val sec = (positionMs.coerceAtLeast(0L) / 1000.0)
            view.post {
              view.evaluateJavascript("window.__sonoraSeek && window.__sonoraSeek($sec);", null)
            }
          }
        }
      )
    }
  }

  LaunchedEffect(targetUrl, webViewRef) {
    val url = targetUrl
    val view = webViewRef
    if (!url.isNullOrBlank() && view != null) {
      errorMessage = null
      rendererCrashed = false
      view.loadUrl(url)
      onConsumeTargetUrl()
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .padding(bottom = contentPadding.calculateBottomPadding()),
  ) {
    if (!rendererCrashed) {
      androidx.compose.runtime.key(recreateToken) {
        AndroidView(
          modifier = Modifier.fillMaxSize().testTag("ytm_webview"),
          factory = { ctx ->
            BackgroundWebView(ctx).apply {
              allowBackgroundPlayback = true
              visibility = if (isVisible) View.VISIBLE else View.INVISIBLE
              layoutParams =
                ViewGroup.LayoutParams(
                  ViewGroup.LayoutParams.MATCH_PARENT,
                  ViewGroup.LayoutParams.MATCH_PARENT,
                )
              // LAYER_TYPE_NONE avoids allocating a duplicate full-screen GPU texture on Exynos 850.
              setLayerType(View.LAYER_TYPE_NONE, null)
              isVerticalScrollBarEnabled = false
              isHorizontalScrollBarEnabled = false
              overScrollMode = View.OVER_SCROLL_NEVER
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
              }

              val cookieManager = CookieManager.getInstance()
              cookieManager.setAcceptCookie(true)
              cookieManager.setAcceptThirdPartyCookies(this, true)

              settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                setSupportMultipleWindows(false)
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
                setGeolocationEnabled(false)
                @Suppress("DEPRECATION")
                databaseEnabled = false
                cacheMode = WebSettings.LOAD_DEFAULT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                  offscreenPreRaster = false
                }
                userAgentString = userAgentString.replace("; wv", "")
              }

              addJavascriptInterface(jsBridge, YouTubeMusicBridge.JS_INTERFACE_NAME)

              webChromeClient =
                object : WebChromeClient() {
                  override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    loadProgress = newProgress
                    isLoading = newProgress < 100
                  }
                }

              webViewClient =
                object : WebViewClient() {
                  override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    isLoading = true
                    errorMessage = null
                    if (!url.isNullOrBlank()) currentUrl = url
                    canGoBack = view?.canGoBack() == true
                  }

                  override fun onPageFinished(view: WebView?, url: String?) {
                    isLoading = false
                    if (!url.isNullOrBlank()) currentUrl = url
                    canGoBack = view?.canGoBack() == true
                    CookieManager.getInstance().flush()
                    view?.evaluateJavascript(YouTubeMusicBridge.INJECT_MEDIA_HOOK_JS, null)
                  }

                  override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?,
                  ): Boolean {
                    runCatching { view?.destroy() }
                    webViewRef = null
                    rendererCrashed = true
                    errorMessage = "Memori perangkat penuh, halaman YouTube Music dihentikan sementara."
                    return true
                  }

                  override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                  ): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase()
                    if (scheme == "https" && isAllowedInAppHost(uri.host)) {
                      return false
                    }
                    if (scheme == "https" || scheme == "http") {
                      runCatching {
                        ctx.startActivity(
                          Intent(Intent.ACTION_VIEW, uri).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                          }
                        )
                      }
                    }
                    return true
                  }

                  override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?,
                  ) {
                    handler?.cancel()
                    errorMessage = "Koneksi aman gagal diverifikasi."
                  }

                  override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                  ) {
                    if (request?.isForMainFrame == true) {
                      isLoading = false
                      errorMessage =
                        error?.description?.toString() ?: "Tidak dapat memuat YouTube Music."
                    }
                  }
                }

              webViewRef = this
              loadUrl(targetUrl?.takeIf { it.isNotBlank() } ?: currentUrl.ifBlank { YTM_HOME_URL })
            }
          },
          update = { view ->
            webViewRef = view
            val desiredVisibility = if (isVisible) View.VISIBLE else View.INVISIBLE
            if (view.visibility != desiredVisibility) {
              view.visibility = desiredVisibility
            }
          },
        )
      }
    }

    if (isVisible && isLoading && loadProgress < 100 && !rendererCrashed) {
      LinearProgressIndicator(
        progress = { (loadProgress / 100f).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
      )
    }

    if (isVisible && (errorMessage != null || rendererCrashed)) {
      Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
      ) {
        Column(
          modifier = Modifier.fillMaxSize().padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
          Icon(
            imageVector = Icons.Outlined.WifiOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
          )
          Text(
            text =
              if (rendererCrashed) "YouTube Music perlu dimuat ulang"
              else "Gagal memuat YouTube Music",
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = errorMessage.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Button(
            onClick = {
              errorMessage = null
              if (rendererCrashed) {
                rendererCrashed = false
                recreateToken++
              } else {
                webViewRef?.loadUrl(currentUrl.ifBlank { YTM_HOME_URL })
              }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("ytm_retry_button"),
          ) {
            Text("Coba Lagi")
          }
        }
      }
    }
  }
}
