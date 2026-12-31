package com.diaadia.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.diaadia.app.BuildConfig
import com.diaadia.app.logic.AvatarConfig
import com.diaadia.app.logic.AvatarPayloadSerializer
import kotlinx.coroutines.delay
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private const val TAG_AVATAR_3D = "Avatar3D"
private const val AVATAR_BRIDGE_NAME = "AndroidAvatar"
internal const val AVATAR_LOAD_TIMEOUT_MS = 4_000L

/**
 * WebView that claims horizontal drag gestures for 360° avatar orbiting while
 * making vertical scroll yields sticky for the parent LazyColumn without delivering
 * orphaned ACTION_UP events after synthetic ACTION_CANCEL.
 */
internal open class AvatarOrbitWebView(context: Context) : WebView(context) {
    private val arbiter = AvatarOrbitTouchArbiter(ViewConfiguration.get(context).scaledTouchSlop)
    private var cancelledForVertical = false

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val wasCancelled = cancelledForVertical
        val disallowIntercept = when (action) {
            MotionEvent.ACTION_DOWN -> {
                cancelledForVertical = false
                arbiter.onDown(event.x, event.y)
            }
            MotionEvent.ACTION_MOVE -> arbiter.onMove(event.x, event.y)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                cancelledForVertical = false
                arbiter.onUpOrCancel()
            }
            else -> null
        }
        if (disallowIntercept != null) {
            parent?.requestDisallowInterceptTouchEvent(disallowIntercept)
        }
        if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) && wasCancelled) {
            return false
        }
        if (arbiter.axisLock == AvatarOrbitTouchArbiter.AxisLock.VERTICAL) {
            if (!cancelledForVertical) {
                cancelledForVertical = true
                val cancel = MotionEvent.obtain(event)
                cancel.action = MotionEvent.ACTION_CANCEL
                super.onTouchEvent(cancel)
                cancel.recycle()
            }
            return false
        }
        return super.onTouchEvent(event)
    }
}

internal class Avatar3DBridge(
    private val onReady: () -> Unit,
    private val onError: (String, Boolean) -> Unit,
    private val initialPayloadProvider: () -> String = { "" },
    private val onInitialPayloadRead: (String) -> Unit = {},
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val detached = AtomicBoolean(false)
    private val readySent = AtomicBoolean(false)
    private val errorSent = AtomicBoolean(false)

    fun detach() {
        detached.set(true)
        mainHandler.removeCallbacksAndMessages(null)
    }

    @JavascriptInterface
    fun getInitialAvatarState(): String {
        if (detached.get()) return ""
        val payload = initialPayloadProvider()
        if (payload.isNotEmpty()) {
            onInitialPayloadRead(payload)
        }
        return payload
    }

    @JavascriptInterface
    fun onSceneReady() {
        if (detached.get() || !readySent.compareAndSet(false, true)) return
        mainHandler.post {
            if (!detached.get()) onReady()
        }
    }

    @JavascriptInterface
    fun onWebGLError(reason: String?) {
        if (detached.get() || !errorSent.compareAndSet(false, true)) return
        val safeReason = sanitizeWebGLErrorReason(reason)
        mainHandler.post {
            if (!detached.get()) onError(safeReason, false)
        }
    }
}

internal class AvatarWebViewHandle(
    val webView: WebView,
    internal val bridge: Avatar3DBridge,
    private val onTeardownHook: ((WebView) -> Unit)? = null,
) {
    private val tornDown = AtomicBoolean(false)

    val isTornDown: Boolean
        get() = tornDown.get()

    fun teardown() {
        if (!tornDown.compareAndSet(false, true)) return
        bridge.detach()
        runCatching {
            webView.evaluateJavascript("window.disposeAvatarScene && window.disposeAvatarScene()", null)
        }
        (webView.parent as? ViewGroup)?.removeView(webView)
        onTeardownHook?.invoke(webView)
        runCatching { webView.onPause() }
        webView.stopLoading()
        webView.removeJavascriptInterface(AVATAR_BRIDGE_NAME)
        webView.destroy()
    }
}

private fun avatarMimeAndEncoding(assetPath: String): Pair<String, String?> = when {
    assetPath.endsWith(".html", ignoreCase = true) -> "text/html" to "utf-8"
    assetPath.endsWith(".js", ignoreCase = true) -> "application/javascript" to "utf-8"
    else -> "application/octet-stream" to null
}

private fun blockedAssetResponse(): WebResourceResponse = WebResourceResponse(
    "text/plain",
    "utf-8",
    403,
    "Forbidden",
    mapOf("X-Content-Type-Options" to "nosniff"),
    ByteArrayInputStream(ByteArray(0)),
)

private fun missingAssetResponse(): WebResourceResponse = WebResourceResponse(
    "text/plain",
    "utf-8",
    404,
    "Not Found",
    mapOf("X-Content-Type-Options" to "nosniff"),
    ByteArrayInputStream(ByteArray(0)),
)

@SuppressLint("SetJavaScriptEnabled")
internal fun createAvatarWebViewHandle(
    ctx: Context,
    onReady: () -> Unit,
    onError: (String, Boolean) -> Unit,
    initialPayloadProvider: () -> String = { "" },
    onInitialPayloadRead: (String) -> Unit = {},
    onTeardownHook: ((WebView) -> Unit)? = null,
    loadEntryUrl: Boolean = true,
    webViewBuilder: (Context) -> WebView = { AvatarOrbitWebView(it) },
): AvatarWebViewHandle {
    val bridge = Avatar3DBridge(
        onReady = onReady,
        onError = onError,
        initialPayloadProvider = initialPayloadProvider,
        onInitialPayloadRead = onInitialPayloadRead,
    )
    val mainHandler = Handler(Looper.getMainLooper())
    var handleRef: AvatarWebViewHandle? = null

    val webView = webViewBuilder(ctx).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        setBackgroundColor(android.graphics.Color.parseColor("#A7D7EC"))
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = false
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_NO_CACHE
        }

        addJavascriptInterface(bridge, AVATAR_BRIDGE_NAME)

        webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(cm: ConsoleMessage): Boolean {
                if (BuildConfig.DEBUG) {
                    val safeMsg = sanitizeWebGLErrorReason(cm.message())
                    val safeSrc = sanitizeWebGLErrorReason(cm.sourceId())
                    when (cm.messageLevel()) {
                        ConsoleMessage.MessageLevel.ERROR ->
                            Log.e(TAG_AVATAR_3D, "$safeMsg ($safeSrc:${cm.lineNumber()})")
                        ConsoleMessage.MessageLevel.WARNING ->
                            Log.w(TAG_AVATAR_3D, "$safeMsg ($safeSrc:${cm.lineNumber()})")
                        else -> Unit
                    }
                }
                return true
            }
        }

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest,
            ): WebResourceResponse {
                val uri = request.url
                if (uri == null) {
                    Log.w(TAG_AVATAR_3D, "Blocked viewer asset request with null URI")
                    return blockedAssetResponse()
                }
                val assetPath = AvatarViewerAssetPolicy.resolveAssetPath(
                    method = request.method,
                    scheme = uri.scheme,
                    encodedAuthority = uri.encodedAuthority,
                    encodedPath = uri.encodedPath,
                    encodedQuery = uri.encodedQuery,
                )
                if (assetPath == null) {
                    Log.w(
                        TAG_AVATAR_3D,
                        "Blocked viewer asset request: method=${sanitizeWebGLErrorReason(request.method)} " +
                            "authority=${sanitizeWebGLErrorReason(uri.encodedAuthority)} " +
                            "path=${sanitizeWebGLErrorReason(uri.encodedPath)}",
                    )
                    return blockedAssetResponse()
                }

                return try {
                    val stream = ctx.assets.open(assetPath)
                    val (mime, encoding) = avatarMimeAndEncoding(assetPath)
                    WebResourceResponse(
                        mime,
                        encoding,
                        200,
                        "OK",
                        AvatarViewerAssetPolicy.responseHeadersFor(assetPath),
                        stream,
                    )
                } catch (e: Exception) {
                    Log.e(TAG_AVATAR_3D, "Failed to open viewer asset: $assetPath", e)
                    mainHandler.post {
                        if (handleRef?.isTornDown != true) {
                            onError("missing_asset", true)
                        }
                    }
                    missingAssetResponse()
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean = true

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (request.isForMainFrame) {
                    onError("webview_error_${error.errorCode}", false)
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse,
            ) {
                if (request.isForMainFrame) {
                    val isUnexpected = errorResponse.statusCode == 404 || errorResponse.statusCode >= 500
                    onError("http_${errorResponse.statusCode}", isUnexpected)
                }
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: RenderProcessGoneDetail,
            ): Boolean {
                // Android requires removing and destroying the crashed WebView before returning true.
                handleRef?.teardown()
                val crashed = detail.didCrash()
                val reason = if (crashed) "render_process_crashed" else "render_process_killed"
                onError(reason, crashed)
                return true
            }
        }
    }

    val handle = AvatarWebViewHandle(
        webView = webView,
        bridge = bridge,
        onTeardownHook = onTeardownHook,
    )
    handleRef = handle
    if (loadEntryUrl) {
        webView.loadUrl(AvatarViewerAssetPolicy.ENTRY_URL)
    }
    return handle
}

@Composable
internal fun Avatar3DViewer(
    config: AvatarConfig,
    fallbackAvatar: String,
    heroLevel: Int,
    modifier: Modifier = Modifier,
    overrideState: AvatarViewerState? = null,
    onEditFallback: (() -> Unit)? = null,
    onSceneReady: (() -> Unit)? = null,
    onWebGLError: ((String) -> Unit)? = null,
    onFallback: ((AvatarViewerState.Fallback) -> Unit)? = null,
    timeoutMs: Long = AVATAR_LOAD_TIMEOUT_MS,
    webViewHandleFactory: ((Context, () -> Unit, (String, Boolean) -> Unit) -> AvatarWebViewHandle)? = null,
) {
    val currentOnReady by rememberUpdatedState(onSceneReady)
    val currentOnError by rememberUpdatedState(onWebGLError)
    val currentOnFallback by rememberUpdatedState(onFallback)
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val payloadJson = remember(config, heroLevel) {
        AvatarPayloadSerializer.toViewerJson(config, level = heroLevel)
    }
    val latestPayloadRef = remember { AtomicReference(payloadJson) }
    latestPayloadRef.set(payloadJson)
    val initialBootPayloadRef = remember { AtomicReference<String?>(null) }
    var lastPushedPayload by remember { mutableStateOf<String?>(null) }

    var internalState by remember { mutableStateOf<AvatarViewerState>(AvatarViewerState.Loading) }
    val viewerState = overrideState ?: internalState
    var handleRef by remember { mutableStateOf<AvatarWebViewHandle?>(null) }
    var disposed by remember { mutableStateOf(false) }
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    fun dispatch(event: AvatarViewerEvent) {
        if (disposed) return
        val previous = internalState
        val next = reduceAvatarViewerState(previous, event)
        if (next == previous) return
        internalState = next
        when (next) {
            AvatarViewerState.Ready -> currentOnReady?.invoke()
            is AvatarViewerState.Fallback -> {
                if (next.unexpected) {
                    Log.e(TAG_AVATAR_3D, "Avatar 3D viewer fell back unexpectedly (reason=${next.reason})")
                } else {
                    Log.w(TAG_AVATAR_3D, "Avatar 3D viewer fell back to emblem (reason=${next.reason})")
                }
                currentOnError?.invoke(next.reason)
                currentOnFallback?.invoke(next)
            }
            AvatarViewerState.Loading -> Unit
        }
    }

    LaunchedEffect(viewerState, overrideState, timeoutMs, isResumed) {
        if (overrideState != null || viewerState != AvatarViewerState.Loading || !isResumed) {
            return@LaunchedEffect
        }
        delay(timeoutMs)
        dispatch(AvatarViewerEvent.LoadTimeout)
    }

    LaunchedEffect(viewerState, payloadJson) {
        if (viewerState != AvatarViewerState.Ready) return@LaunchedEffect
        val handle = handleRef ?: return@LaunchedEffect
        if (handle.isTornDown) return@LaunchedEffect
        val alreadyRendered = lastPushedPayload ?: initialBootPayloadRef.get()
        if (alreadyRendered == payloadJson) {
            lastPushedPayload = payloadJson
            return@LaunchedEffect
        }
        handle.webView.evaluateJavascript(AvatarPayloadSerializer.buildUpdateAvatarScript(payloadJson), null)
        lastPushedPayload = payloadJson
    }

    DisposableEffect(lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        isResumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    isResumed = false
                    val handle = handleRef
                    if (handle != null && !handle.isTornDown) {
                        runCatching {
                            handle.webView.evaluateJavascript(
                                "window.setAvatarPaused && window.setAvatarPaused(true)",
                                null,
                            )
                        }
                        runCatching { handle.webView.onPause() }
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    val handle = handleRef
                    if (handle != null && !handle.isTornDown) {
                        runCatching { handle.webView.onResume() }
                        runCatching {
                            handle.webView.evaluateJavascript(
                                "window.setAvatarPaused && window.setAvatarPaused(false)",
                                null,
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            disposed = true
            mainHandler.removeCallbacksAndMessages(null)
            handleRef?.teardown()
            handleRef = null
        }
    }

    val containerShape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(264.dp)
            .clip(containerShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF8CCCEB), Color(0xFFD2E8C7)),
                ),
            ),
    ) {
        if (overrideState == null && viewerState !is AvatarViewerState.Fallback) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = "Visor interactivo 3D del personaje" },
                factory = { ctx ->
                    val onReadyCb = { dispatch(AvatarViewerEvent.SceneReady) }
                    val onErrorCb = { reason: String, unexpected: Boolean ->
                        dispatch(AvatarViewerEvent.WebGLError(reason, unexpected))
                    }
                    runCatching {
                        webViewHandleFactory?.invoke(ctx, onReadyCb, onErrorCb)
                            ?: createAvatarWebViewHandle(
                                ctx = ctx,
                                onReady = onReadyCb,
                                onError = onErrorCb,
                                initialPayloadProvider = { latestPayloadRef.get() },
                                onInitialPayloadRead = { bootPayload -> initialBootPayloadRef.set(bootPayload) },
                            )
                    }.fold(
                        onSuccess = { handle ->
                            handleRef = handle
                            handle.webView
                        },
                        onFailure = { err ->
                            Log.w(TAG_AVATAR_3D, "WebView initialization failed, activating emblem fallback", err)
                            mainHandler.post {
                                dispatch(AvatarViewerEvent.WebGLError("webview_unavailable", unexpected = false))
                            }
                            View(ctx)
                        },
                    )
                },
                onRelease = { view ->
                    val handle = handleRef
                    if (handle != null && handle.webView === view) {
                        handle.teardown()
                        handleRef = null
                    }
                },
            )
        }

        AnimatedVisibility(
            visible = viewerState != AvatarViewerState.Ready,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            AvatarFallbackEmblemOverlay(
                fallbackAvatar = fallbackAvatar,
                heroRaceLabel = config.race.label,
                isLoading = viewerState == AvatarViewerState.Loading,
                onEditFallback = onEditFallback,
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Text(
                "Nvl $heroLevel",
                Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun AvatarFallbackEmblemOverlay(
    fallbackAvatar: String,
    heroRaceLabel: String,
    isLoading: Boolean,
    onEditFallback: (() -> Unit)?,
) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF28433E), Color(0xFF1A2D2B)),
                ),
            )
            .semantics { contentDescription = "Respaldo del avatar del héroe" },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val emblemMod = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(primary.copy(alpha = 0.22f))
                .border(2.dp, primary, CircleShape)
                .let { base -> if (onEditFallback != null) base.clickable(onClick = onEditFallback) else base }

            Box(emblemMod, contentAlignment = Alignment.Center) {
                Text(fallbackAvatar, fontSize = 38.sp)
            }

            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color(0xFFA7E3B8),
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    "$heroRaceLabel · Emblema del héroe",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
