package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private const val YTM_HOME_URL = "https://music.youtube.com/"
private const val YTM_LOGIN_URL =
  "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"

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

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeMusicScreen(
  targetUrl: String?,
  onConsumeTargetUrl: () -> Unit,
  contentPadding: PaddingValues,
) {
  val context = LocalContext.current
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var canGoBack by remember { mutableStateOf(false) }
  var currentUrl by remember { mutableStateOf(YTM_HOME_URL) }
  var loadProgress by remember { mutableIntStateOf(0) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  BackHandler(enabled = canGoBack) {
    webViewRef?.goBack()
  }

  LaunchedEffect(targetUrl, webViewRef) {
    val url = targetUrl
    val view = webViewRef
    if (!url.isNullOrBlank() && view != null) {
      errorMessage = null
      view.loadUrl(url)
      onConsumeTargetUrl()
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      CookieManager.getInstance().flush()
      webViewRef?.apply {
        stopLoading()
        destroy()
      }
      webViewRef = null
    }
  }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .padding(bottom = contentPadding.calculateBottomPadding()),
  ) {
    // Compact browser toolbar directly inside YT Music tab
    Surface(
      modifier = Modifier.fillMaxWidth(),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { webViewRef?.goBack() },
          enabled = canGoBack,
          modifier = Modifier.testTag("ytm_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
          )
        }
        IconButton(
          onClick = {
            errorMessage = null
            webViewRef?.loadUrl(YTM_HOME_URL)
          },
          modifier = Modifier.testTag("ytm_home_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Home,
            contentDescription = "YouTube Music Home",
          )
        }
        IconButton(
          onClick = {
            errorMessage = null
            webViewRef?.reload()
          },
          modifier = Modifier.testTag("ytm_reload_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = "Reload",
          )
        }

        Spacer(modifier = Modifier.weight(1f))

        TextButton(
          onClick = {
            errorMessage = null
            webViewRef?.loadUrl(YTM_LOGIN_URL)
          },
          modifier = Modifier.testTag("ytm_login_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.AccountCircle,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Login")
        }

        IconButton(
          onClick = {
            runCatching {
              context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)).apply {
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
              )
            }
          },
          modifier = Modifier.testTag("ytm_open_external_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
            contentDescription = "Open in browser",
          )
        }
      }
    }

    if (isLoading && loadProgress < 100) {
      LinearProgressIndicator(
        progress = { (loadProgress / 100f).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth(),
      )
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      AndroidView(
        modifier = Modifier.fillMaxSize().testTag("ytm_webview"),
        factory = { ctx ->
          WebView(ctx).apply {
            layoutParams =
              ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              )
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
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
              builtInZoomControls = false
              displayZoomControls = false
              useWideViewPort = true
              loadWithOverviewMode = true
              userAgentString = userAgentString.replace("; wv", "")
            }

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
                  // Always reject invalid SSL certificates.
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
            loadUrl(targetUrl?.takeIf { it.isNotBlank() } ?: YTM_HOME_URL)
          }
        },
        update = { webViewRef = it },
      )

      if (errorMessage != null) {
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
              text = "Gagal memuat YouTube Music",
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
                webViewRef?.loadUrl(currentUrl.ifBlank { YTM_HOME_URL })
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
}
