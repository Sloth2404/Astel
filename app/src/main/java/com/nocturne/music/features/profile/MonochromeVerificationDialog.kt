package com.nocturne.music.features.profile

import com.nocturne.music.theme.NocturneThemeColors

import android.annotation.SuppressLint
import android.os.SystemClock
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nocturne.music.core.components.NocturneDialog
import com.nocturne.music.core.sources.monochrome.MonochromeSessionManager
import com.nocturne.music.core.sources.monochrome.MonochromeSource
import com.nocturne.music.core.utils.NocturneLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

// Safety deadline for a challenge WebView attempt (reset whenever the challenge is reloaded or a
// token exchange starts). Turnstile loads slowly in WebView on low-end devices and may need a
// transient-error reload before it paints, so this is deliberately generous.
private const val MONOCHROME_DIALOG_TIMEOUT_MS = 120_000L
private const val MONOCHROME_POLL_INTERVAL_MS = 400L

private suspend fun evaluateChallengeJs(webView: WebView, script: String): String? =
    suspendCancellableCoroutine { continuation ->
        try {
            webView.evaluateJavascript(script) { value ->
                if (continuation.isActive) continuation.resume(value)
            }
        } catch (_: Throwable) {
            if (continuation.isActive) continuation.resume(null)
        }
    }

/**
 * Visible WebView dialog for Native Lossless verification.
 *
 * Loads `https://monochrome.st/challenge` directly and polls the Turnstile hidden field
 * (`cf-turnstile-response`) instead of relying on the desktop-style parent/iframe postMessage
 * bridge (which can silently never deliver events in Android WebView). When the widget needs a
 * tap it is already visible in the dialog; a valid token is exchanged immediately.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MonochromeVerificationDialog(
    onVerified: () -> Unit,
    onDismiss: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var challengeRetryKey by remember { mutableIntStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var dialogAlive by remember { mutableStateOf(true) }
    var autoRetryCount by remember { mutableIntStateOf(0) }
    var lastAutoRetryAtMs by remember { mutableStateOf(0L) }

    val pollScript = remember { MonochromeSessionManager.challengeTokenPollScript() }

    DisposableEffect(Unit) {
        onDispose { dialogAlive = false }
    }
    DisposableEffect(challengeRetryKey) {
        onDispose {
            webViewRef?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.destroy()
                }
            }
            webViewRef = null
        }
    }

    // Safety deadline per challenge attempt. Auto-retries and manual Retry increment
    // challengeRetryKey, which restarts this timer; a token exchange flips busy and pauses it.
    LaunchedEffect(challengeRetryKey, busy, errorText) {
        if (errorText != null || busy) return@LaunchedEffect
        delay(MONOCHROME_DIALOG_TIMEOUT_MS)
        if (dialogAlive && errorText == null && !busy) {
            NocturneLog.w("MonochromeDialog", "Native Lossless verification timed out")
            errorText = "Verification timed out. Check connection and retry."
        }
    }

    // Poll the Turnstile token field while the WebView is alive.
    // Do NOT key this effect on `busy`: setting busy = true when a token arrives would change the
    // key, cancel this very coroutine while the token exchange is in flight, and leave the dialog
    // stuck on "Activating session..." without ever storing the renewed session.
    LaunchedEffect(challengeRetryKey, webViewRef, errorText) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (busy || errorText != null) return@LaunchedEffect
        while (isActive && dialogAlive && errorText == null && !busy) {
            delay(MONOCHROME_POLL_INTERVAL_MS)
            val raw = evaluateChallengeJs(wv, pollScript)
            val (token, pageHeight) = MonochromeSessionManager.parseChallengePollResult(raw)
            if (pageHeight > 8) loading = false
            if (token.isNotBlank()) {
                busy = true
                errorText = null
                val result = MonochromeSource.exchangeChallengeToken(token)
                if (!dialogAlive) return@LaunchedEffect
                busy = false
                result.onSuccess { (session, expires) ->
                    MonochromeSessionManager.onManualSessionVerified(session, expires)
                    onVerified()
                }.onFailure { ex ->
                    errorText = ex.message ?: "Failed to activate session"
                }
                break
            }
        }
    }

    NocturneDialog(
        visible = true,
        onDismissRequest = { if (!busy) onDismiss() },
        useDialogWindow = true,
        hazeState = null,
        containerColor = NocturneThemeColors.canvas,
        borderColor = Color.White.copy(alpha = 0.10f),
        title = "Verify Native Lossless",
        showButtons = false,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            errorText?.let { err ->
                Text(
                    text = err,
                    color = Color(0xFFEF4444),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            val keepChallengeSurface = errorText == null
            if (keepChallengeSurface) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NocturneThemeColors.canvas),
                    contentAlignment = Alignment.Center,
                ) {
                    key(challengeRetryKey) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                                    settings.javaScriptCanOpenWindowsAutomatically = false
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    setBackgroundColor(android.graphics.Color.BLACK)
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                            val text = consoleMessage?.message().orEmpty()
                                            if (text.contains("[Cloudflare Turnstile] Error", ignoreCase = true)) {
                                                NocturneLog.w("MonochromeDialog", "Turnstile reported an error: $text")
                                                coroutineScope.launch(Dispatchers.Main) {
                                                    if (!dialogAlive || busy) return@launch
                                                    val nowMs = SystemClock.elapsedRealtime()
                                                    if (nowMs - lastAutoRetryAtMs < 2_500L) return@launch
                                                    lastAutoRetryAtMs = nowMs
                                                    if (autoRetryCount < 2) {
                                                        // A failed Turnstile challenge is transient; reload the
                                                        // challenge automatically before asking the user to retry.
                                                        autoRetryCount++
                                                        loading = true
                                                        challengeRetryKey++
                                                    } else {
                                                        val code = Regex("""Error:\s*(\d+)""")
                                                            .find(text)?.groupValues?.getOrNull(1)
                                                        errorText = if (code != null) {
                                                            "Cloudflare verification failed ($code). Tap Retry."
                                                        } else {
                                                            "Cloudflare verification failed. Tap Retry."
                                                        }
                                                    }
                                                }
                                                return true
                                            }
                                            return super.onConsoleMessage(consoleMessage)
                                        }
                                    }
                                    runCatching {
                                        CookieManager.getInstance().setAcceptCookie(true)
                                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                        ): Boolean = request?.isForMainFrame == true

                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            error: WebResourceError?,
                                        ) {
                                            val reqUrl = request?.url?.toString()
                                            val isCf = MonochromeSessionManager.isCloudflareChallengeResource(reqUrl)
                                            if (MonochromeSessionManager.shouldFailVerificationForResource(reqUrl, request?.isForMainFrame == true)) {
                                                val msg = if (isCf) {
                                                    "Unable to load Cloudflare verification (${error?.description ?: "network error"})"
                                                } else {
                                                    "Unable to reach monochrome.st (${error?.description ?: "network error"})"
                                                }
                                                NocturneLog.w("MonochromeDialog", "Native Lossless WebView error for $reqUrl: $msg")
                                                coroutineScope.launch(Dispatchers.Main) {
                                                    if (dialogAlive) errorText = msg
                                                }
                                            }
                                        }

                                        override fun onReceivedHttpError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            errorResponse: WebResourceResponse?,
                                        ) {
                                            val reqUrl = request?.url?.toString()
                                            val code = errorResponse?.statusCode ?: 0
                                            val isCf = MonochromeSessionManager.isCloudflareChallengeResource(reqUrl)
                                            if (code >= 400 && MonochromeSessionManager.shouldFailVerificationForResource(reqUrl, request?.isForMainFrame == true)) {
                                                val msg = if (isCf) {
                                                    "Cloudflare verification error (HTTP $code)"
                                                } else {
                                                    "Verification service error (HTTP $code)"
                                                }
                                                NocturneLog.w("MonochromeDialog", "Native Lossless HTTP error for $reqUrl: $msg")
                                                coroutineScope.launch(Dispatchers.Main) {
                                                    if (dialogAlive) errorText = msg
                                                }
                                            }
                                        }

                                        override fun onRenderProcessGone(
                                            view: WebView?,
                                            detail: RenderProcessGoneDetail?,
                                        ): Boolean {
                                            coroutineScope.launch(Dispatchers.Main) {
                                                if (dialogAlive) errorText = "Verification view crashed. Tap Retry."
                                            }
                                            return true
                                        }
                                    }
                                    loadUrl(MonochromeSource.CHALLENGE_URL)
                                    webViewRef = this
                                }
                            },
                            update = { wv ->
                                if (webViewRef !== wv) webViewRef = wv
                            },
                        )
                    }
                    if (loading || busy) {
                        // Small non-opaque status chip so the challenge widget underneath stays
                        // visible and tappable as soon as Turnstile paints it.
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (busy) "Activating session..." else "Preparing verification...",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                if (errorText != null && !busy) {
                    Text(
                        text = "Retry",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                autoRetryCount = 0
                                lastAutoRetryAtMs = 0L
                                errorText = null
                                loading = true
                                challengeRetryKey++
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = "Cancel",
                    color = Color(0xFF9E9EA7),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !busy) { onDismiss() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}
