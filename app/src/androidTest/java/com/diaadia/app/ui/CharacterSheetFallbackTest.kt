package com.diaadia.app.ui

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.SystemClock
import android.util.AndroidRuntimeException
import android.view.MotionEvent
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.platform.app.InstrumentationRegistry
import com.diaadia.app.logic.AvatarConfig
import com.diaadia.app.logic.RpgProfile
import com.diaadia.app.logic.buildCharacterSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.concurrent.CopyOnWriteArrayList

class CharacterSheetFallbackTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun starterSheet() = buildCharacterSheet(
        activeStats = emptyList(),
        today = 20_000L,
    )

    private fun starterProfile() = RpgProfile(
        name = "Lira",
        avatar = "🧙",
        alignment = "Constante Bueno",
    )

    private fun fakeRequest(
        url: String?,
        method: String = "GET",
        isForMainFrame: Boolean = false,
    ): WebResourceRequest = object : WebResourceRequest {
        override fun getUrl(): Uri? = url?.let { Uri.parse(it) }
        override fun isForMainFrame(): Boolean = isForMainFrame
        override fun isRedirect(): Boolean = false
        override fun hasGesture(): Boolean = false
        override fun getMethod(): String = method
        override fun getRequestHeaders(): MutableMap<String, String> = mutableMapOf()
    }

    private class RecordingOrbitWebView(ctx: Context) : AvatarOrbitWebView(ctx) {
        val evaluatedScripts = CopyOnWriteArrayList<String>()
        val superTouchActions = CopyOnWriteArrayList<Int>()

        override fun evaluateJavascript(script: String, resultCallback: ValueCallback<String>?) {
            evaluatedScripts.add(script)
            resultCallback?.onReceiveValue("null")
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            return super.onTouchEvent(event)
        }
    }

    private class TouchSpyOrbitWebView(ctx: Context) : AvatarOrbitWebView(ctx) {
        val forwardedActions = mutableListOf<Int>()

        override fun onTouchEvent(event: MotionEvent): Boolean {
            // Note: we check superclass delivery via MotionEvent tracking in SpyContainer + override below
            return super.onTouchEvent(event)
        }
    }

    private class FakeLifecycleOwner(initial: Lifecycle.State = Lifecycle.State.RESUMED) : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = initial }
        override val lifecycle: Lifecycle get() = registry
    }

    @Test
    fun levelOneCharacterSheetShowsFallbackEmblemRaceAndKeepsAllSectionsOperativeOnPhoneViewport() {
        val sheet = starterSheet()
        val profile = starterProfile()
        var editClicks = 0

        composeRule.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                    CharacterSheetContent(
                        profile = profile,
                        sheet = sheet,
                        onBack = {},
                        onEditProfile = { editClicks++ },
                        onCreateHabit = {},
                        onOpenHabit = {},
                        avatarViewerSlot = { params ->
                            Avatar3DViewer(
                                config = params.config,
                                fallbackAvatar = params.fallbackAvatar,
                                heroLevel = params.heroLevel,
                                overrideState = AvatarViewerState.Fallback("webgl_unavailable"),
                                onEditFallback = params.onEditFallback,
                                onFallback = params.onFallback,
                                modifier = params.modifier,
                            )
                        },
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("Visor interactivo 3D del personaje").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Respaldo del avatar del héroe").assertIsDisplayed()
        composeRule.onNodeWithText("🧙").assertIsDisplayed().performClick()
        assertEquals(1, editClicks)
        composeRule.onNodeWithText("Nvl 1").assertIsDisplayed()
        composeRule.onNodeWithText("Humano · Emblema del héroe").assertIsDisplayed()
        composeRule.onNodeWithText("Lira").assertIsDisplayed()
        composeRule.onNodeWithText(sheet.rpgClass.title, substring = true).assertIsDisplayed()

        val list = composeRule.onNode(hasScrollAction())
        list.performScrollToNode(hasText("Perfil de habilidades"))
        composeRule.onNodeWithText("Perfil de habilidades").assertIsDisplayed()
        for (short in listOf("FUE 10", "DES 10", "CON 10", "INT 10", "SAB 10", "CAR 10")) {
            composeRule.onNodeWithText(short, substring = true).assertIsDisplayed()
        }

        list.performScrollToNode(hasText("🎲 Atributos D&D"))
        composeRule.onNodeWithText("🎲 Atributos D&D").assertIsDisplayed()
        composeRule.onNodeWithText("Fuerza").performClick()

        list.performScrollToNode(hasText("Aún no tienes hábitos asignados a Fuerza", substring = true))
        composeRule.onNodeWithText("Aún no tienes hábitos asignados a Fuerza", substring = true).assertIsDisplayed()

        list.performScrollToNode(hasText("⚔️ Misiones y retos"))
        composeRule.onNodeWithText("⚔️ Misiones y retos").assertIsDisplayed()

        list.performScrollToNode(hasText("📜 Origen de tu experiencia"))
        composeRule.onNodeWithText("📜 Origen de tu experiencia").assertIsDisplayed()
    }

    @Test
    fun webViewFactoryExceptionActivatesFallbackWithoutCrashingCharacterSheet() {
        composeRule.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                    CharacterSheetContent(
                        profile = starterProfile(),
                        sheet = starterSheet(),
                        onBack = {},
                        onEditProfile = {},
                        onCreateHabit = {},
                        onOpenHabit = {},
                        avatarViewerSlot = { params ->
                            Avatar3DViewer(
                                config = params.config,
                                fallbackAvatar = params.fallbackAvatar,
                                heroLevel = params.heroLevel,
                                overrideState = params.stickyFallback,
                                onEditFallback = params.onEditFallback,
                                onFallback = params.onFallback,
                                timeoutMs = 30_000L,
                                webViewHandleFactory = { _, _, _ ->
                                    throw AndroidRuntimeException("MissingWebViewPackage")
                                },
                                modifier = params.modifier,
                            )
                        },
                    )
                }
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            runCatching {
                composeRule.onNodeWithText("Humano · Emblema del héroe").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithContentDescription("Respaldo del avatar del héroe").assertIsDisplayed()
        composeRule.onNodeWithText("Personalizar aspecto").assertIsDisplayed()
    }

    @Test
    fun liveBridgeOnSceneReadyPushesPayloadAndOnWebGLErrorTriggersStickyFallbackWithDispose() {
        var capturedHandle: AvatarWebViewHandle? = null
        var spyWebView: RecordingOrbitWebView? = null
        var webViewCreations = 0

        composeRule.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 360.dp, height = 640.dp)) {
                    CharacterSheetContent(
                        profile = starterProfile(),
                        sheet = starterSheet(),
                        onBack = {},
                        onEditProfile = {},
                        onCreateHabit = {},
                        onOpenHabit = {},
                        avatarViewerSlot = { params ->
                            Avatar3DViewer(
                                config = params.config,
                                fallbackAvatar = params.fallbackAvatar,
                                heroLevel = params.heroLevel,
                                overrideState = params.stickyFallback,
                                onEditFallback = params.onEditFallback,
                                onFallback = params.onFallback,
                                timeoutMs = 30_000L,
                                webViewHandleFactory = { ctx, onReady, onError ->
                                    webViewCreations++
                                    createAvatarWebViewHandle(
                                        ctx = ctx,
                                        onReady = onReady,
                                        onError = onError,
                                        loadEntryUrl = false,
                                        webViewBuilder = { RecordingOrbitWebView(it).also { spy -> spyWebView = spy } },
                                    ).also { capturedHandle = it }
                                },
                                modifier = params.modifier,
                            )
                        },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        assertNotNull(capturedHandle)
        assertNotNull(spyWebView)
        composeRule.onNodeWithContentDescription("Respaldo del avatar del héroe").assertIsDisplayed()

        // Bridge onSceneReady dismisses loading overlay and pushes starter JSON via evaluateJavascript
        capturedHandle!!.bridge.onSceneReady()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            spyWebView!!.evaluatedScripts.any { it.startsWith("window.updateAvatarState(") && it.contains("HUMAN") }
        }
        composeRule.onNodeWithContentDescription("Respaldo del avatar del héroe").assertDoesNotExist()

        // Runtime webglcontextlost immediately transitions to sticky fallback and invokes window.disposeAvatarScene
        capturedHandle!!.bridge.onWebGLError("webglcontextlost")
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            runCatching {
                composeRule.onNodeWithText("Humano · Emblema del héroe").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        assertTrue(capturedHandle!!.isTornDown)
        assertTrue(spyWebView!!.evaluatedScripts.any { it.contains("window.disposeAvatarScene") })

        // Scroll past item 0 and back: fallback must remain sticky with no second WebView creation
        val list = composeRule.onNode(hasScrollAction())
        list.performScrollToNode(hasText("📜 Origen de tu experiencia"))
        list.performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Humano · Emblema del héroe").assertIsDisplayed()
        assertEquals(1, webViewCreations)
    }

    @Test
    fun pauseSuspendsLoadTimeoutUnderWrappedContextAndResumeReachesReady() {
        val fakeOwner = FakeLifecycleOwner(Lifecycle.State.RESUMED)
        var capturedHandle: AvatarWebViewHandle? = null
        var spyWebView: RecordingOrbitWebView? = null
        var fallbackCount = 0

        composeRule.setContent {
            val wrappedContext = ContextWrapper(LocalContext.current)
            CompositionLocalProvider(
                LocalContext provides wrappedContext,
                LocalLifecycleOwner provides fakeOwner,
            ) {
                MaterialTheme {
                    Avatar3DViewer(
                        config = AvatarConfig(),
                        fallbackAvatar = "🧙",
                        heroLevel = 1,
                        timeoutMs = 200L,
                        onWebGLError = { fallbackCount++ },
                        webViewHandleFactory = { ctx, onReady, onError ->
                            createAvatarWebViewHandle(
                                ctx = ctx,
                                onReady = onReady,
                                onError = onError,
                                loadEntryUrl = false,
                                webViewBuilder = { RecordingOrbitWebView(it).also { spy -> spyWebView = spy } },
                            ).also { capturedHandle = it }
                        },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Pause immediately before 200ms timeout
        composeRule.runOnUiThread { fakeOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE) }
        composeRule.waitForIdle()
        assertTrue(spyWebView!!.evaluatedScripts.any { it.contains("setAvatarPaused(true)") })

        // Wait well beyond 200ms while paused — timeout must NOT fire!
        SystemClock.sleep(450L)
        composeRule.waitForIdle()
        assertEquals(0, fallbackCount)
        composeRule.onNodeWithText("Humano · Emblema del héroe").assertDoesNotExist()

        // Resume and signal scene ready
        composeRule.runOnUiThread { fakeOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME) }
        composeRule.waitForIdle()
        assertTrue(spyWebView!!.evaluatedScripts.any { it.contains("setAvatarPaused(false)") })
        capturedHandle!!.bridge.onSceneReady()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            runCatching {
                composeRule.onNodeWithContentDescription("Respaldo del avatar del héroe").assertDoesNotExist()
                true
            }.getOrDefault(false)
        }
        assertEquals(0, fallbackCount)
    }

    @Test
    fun avatarWebViewEnforcesSecurityHeadersHandlersTouchContractAndAttachedDetachment() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val ctx = instrumentation.targetContext

        val errorsSeen = mutableListOf<Pair<String, Boolean>>()
        val disallowCalls = mutableListOf<Boolean>()
        var allowFileAccess = true
        var allowContentAccess = true
        var domStorageEnabled = true
        var jsEnabled = false
        var overridesNav = false
        var htmlStatus = -1
        var htmlMime = ""
        var htmlCsp: String? = null
        var htmlNosniff: String? = null
        var jsStatus = -1
        var jsMime = ""
        var externalStatus = -1
        var traversalStatus = -1
        var encodedStatus = -1
        var portSpoofStatus = -1
        var postStatus = -1
        var nullUriStatus = -1
        var parentBeforeTeardownWasNonNull = false
        var teardownParentWasNull: Boolean? = null
        var teardownHookCalls = 0
        var frameChildCountAfter = -1
        var renderProcessReturn = false
        var renderProcessTornDown = false
        var upAfterVerticalReturn = true
        var bridgeIgnoredAfterDetach = true

        instrumentation.runOnMainSync {
            val spyContainer = object : FrameLayout(ctx) {
                override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
                    disallowCalls.add(disallowIntercept)
                    super.requestDisallowInterceptTouchEvent(disallowIntercept)
                }
            }

            var spyWv: RecordingOrbitWebView? = null
            val handle = createAvatarWebViewHandle(
                ctx = ctx,
                onReady = { bridgeIgnoredAfterDetach = false },
                onError = { reason, unexpected -> errorsSeen.add(reason to unexpected) },
                onTeardownHook = { wv ->
                    teardownHookCalls++
                    teardownParentWasNull = (wv.parent == null)
                },
                loadEntryUrl = false,
                webViewBuilder = { RecordingOrbitWebView(it).also { spyWv = it } },
            )
            val wv = handle.webView
            spyContainer.addView(wv)
            parentBeforeTeardownWasNonNull = (wv.parent != null)

            allowFileAccess = wv.settings.allowFileAccess
            allowContentAccess = wv.settings.allowContentAccess
            domStorageEnabled = wv.settings.domStorageEnabled
            jsEnabled = wv.settings.javaScriptEnabled

            // Touch arbitration: vertical drag yields and suppresses orphaned ACTION_UP
            val downTime = SystemClock.uptimeMillis()
            val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, 200f, 300f, 0)
            val moveVert = MotionEvent.obtain(downTime, downTime + 20, MotionEvent.ACTION_MOVE, 205f, 200f, 0)
            val upAfterVert = MotionEvent.obtain(downTime, downTime + 40, MotionEvent.ACTION_UP, 205f, 200f, 0)
            wv.onTouchEvent(down)
            wv.onTouchEvent(moveVert)
            upAfterVerticalReturn = wv.onTouchEvent(upAfterVert)
            down.recycle()
            moveVert.recycle()
            upAfterVert.recycle()

            // Horizontal drag locks disallowIntercept = true
            val hDown = MotionEvent.obtain(downTime + 100, downTime + 100, MotionEvent.ACTION_DOWN, 200f, 300f, 0)
            val hMove = MotionEvent.obtain(downTime + 100, downTime + 120, MotionEvent.ACTION_MOVE, 340f, 305f, 0)
            val hUp = MotionEvent.obtain(downTime + 100, downTime + 140, MotionEvent.ACTION_UP, 340f, 305f, 0)
            wv.onTouchEvent(hDown)
            wv.onTouchEvent(hMove)
            wv.onTouchEvent(hUp)
            hDown.recycle()
            hMove.recycle()
            hUp.recycle()

            val client = wv.webViewClient
            overridesNav = client.shouldOverrideUrlLoading(wv, fakeRequest("https://example.com/", isForMainFrame = true))

            val htmlResp = client.shouldInterceptRequest(wv, fakeRequest("https://garden.local/avatar_viewer.html", isForMainFrame = true))
            assertNotNull(htmlResp)
            htmlStatus = htmlResp!!.statusCode
            htmlMime = htmlResp.mimeType
            htmlCsp = htmlResp.responseHeaders["Content-Security-Policy"]
            htmlNosniff = htmlResp.responseHeaders["X-Content-Type-Options"]
            htmlResp.data?.close()

            val jsResp = client.shouldInterceptRequest(wv, fakeRequest("https://garden.local/avatar_races.js"))
            assertNotNull(jsResp)
            jsStatus = jsResp!!.statusCode
            jsMime = jsResp.mimeType
            jsResp.data?.close()

            externalStatus = client.shouldInterceptRequest(wv, fakeRequest("https://evil.example/avatar_viewer.html"))!!.statusCode
            traversalStatus = client.shouldInterceptRequest(wv, fakeRequest("https://garden.local/../SOUND_LICENSES.md"))!!.statusCode
            encodedStatus = client.shouldInterceptRequest(wv, fakeRequest("https://garden.local/%61vatar_viewer.html"))!!.statusCode
            portSpoofStatus = client.shouldInterceptRequest(wv, fakeRequest("https://garden.local:8443/avatar_viewer.html"))!!.statusCode
            postStatus = client.shouldInterceptRequest(wv, fakeRequest("https://garden.local/avatar_viewer.html", method = "POST"))!!.statusCode
            nullUriStatus = client.shouldInterceptRequest(wv, fakeRequest(null))!!.statusCode

            // Main-frame vs subresource HTTP error handling
            val resp404 = WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
            val resp403 = WebResourceResponse("text/plain", "utf-8", 403, "Forbidden", emptyMap(), ByteArrayInputStream(ByteArray(0)))
            client.onReceivedHttpError(wv, fakeRequest("https://garden.local/avatar_viewer.js", isForMainFrame = false), resp404)
            client.onReceivedHttpError(wv, fakeRequest("https://garden.local/avatar_viewer.html", isForMainFrame = true), resp404)
            client.onReceivedHttpError(wv, fakeRequest("https://garden.local/avatar_viewer.html", isForMainFrame = true), resp403)

            // onRenderProcessGone must teardown before returning true
            renderProcessReturn = client.onRenderProcessGone(
                wv,
                object : RenderProcessGoneDetail() {
                    override fun didCrash(): Boolean = true
                    override fun rendererPriorityAtExit(): Int = 0
                },
            )
            renderProcessTornDown = handle.isTornDown
            // Second teardown must be idempotent
            handle.teardown()
            frameChildCountAfter = spyContainer.childCount
            assertTrue(spyWv!!.evaluatedScripts.any { it.contains("window.disposeAvatarScene") })

            // Detached bridge must ignore subsequent callbacks
            handle.bridge.onSceneReady()
        }

        assertTrue(parentBeforeTeardownWasNonNull)
        assertEquals(true, teardownParentWasNull)
        assertEquals(1, teardownHookCalls)
        assertEquals(0, frameChildCountAfter)
        assertFalse(upAfterVerticalReturn)
        assertTrue(disallowCalls.contains(true))
        assertTrue(disallowCalls.contains(false))
        assertFalse(allowFileAccess)
        assertFalse(allowContentAccess)
        assertFalse(domStorageEnabled)
        assertTrue(jsEnabled)
        assertTrue(overridesNav)
        assertEquals(200, htmlStatus)
        assertEquals("text/html", htmlMime)
        assertEquals("nosniff", htmlNosniff)
        assertTrue(htmlCsp!!.contains("default-src 'none'"))
        assertTrue(htmlCsp!!.contains("connect-src 'none'"))
        assertEquals(200, jsStatus)
        assertEquals("application/javascript", jsMime)
        assertEquals(403, externalStatus)
        assertEquals(403, traversalStatus)
        assertEquals(403, encodedStatus)
        assertEquals(403, portSpoofStatus)
        assertEquals(403, postStatus)
        assertEquals(403, nullUriStatus)
        assertTrue(renderProcessReturn)
        assertTrue(renderProcessTornDown)
        assertEquals(
            listOf("http_404" to true, "http_403" to false, "render_process_crashed" to true),
            errorsSeen,
        )
        assertTrue(bridgeIgnoredAfterDetach)
    }
}
