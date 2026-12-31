package com.diaadia.app.ui

import kotlin.math.abs

internal object AvatarViewerAssetPolicy {
    const val SCHEME = "https"
    const val HOST = "garden.local"
    const val ENTRY_URL = "$SCHEME://$HOST/avatar_viewer.html"
    const val ASSET_ROOT = "garden3d"
    const val IMPORTMAP_CSP_HASH = "sha256-2uJz1ot46JbaEPg8DiceHGKV4pxi35sy7C2OsI5vNRI="

    val ALLOWED_RELATIVE_PATHS: Set<String> = setOf(
        "avatar_viewer.html",
        "avatar_error_guard.js",
        "avatar_viewer.js",
        "avatar_scenery.js",
        "avatar3d.js",
        "avatar_body.js",
        "avatar_outfits.js",
        "avatar_equipment.js",
        "avatar_geom.js",
        "avatar_races.js",
        "avatar_hair.js",
        "textures.js",
        "lib/three.module.min.js",
        "lib/OrbitControls.js",
    )

    val VIEWER_HTML_CSP: String = listOf(
        "default-src 'none'",
        "script-src 'self' '$IMPORTMAP_CSP_HASH'",
        "style-src 'self' 'unsafe-inline'",
        "img-src 'self' data:",
        "connect-src 'none'",
        "object-src 'none'",
        "frame-src 'none'",
        "worker-src 'none'",
        "base-uri 'none'",
        "form-action 'none'",
        "frame-ancestors 'none'",
    ).joinToString("; ")

    fun resolveAssetPath(
        method: String? = "GET",
        scheme: String?,
        encodedAuthority: String?,
        encodedPath: String?,
        encodedQuery: String? = null,
    ): String? {
        if (!method.equals("GET", ignoreCase = true)) return null
        if (!scheme.equals(SCHEME, ignoreCase = true)) return null
        if (!encodedAuthority.equals(HOST, ignoreCase = true)) return null
        if (encodedQuery != null) return null
        val path = encodedPath ?: return null
        if (!path.startsWith("/") || path.startsWith("//")) return null
        if (path.contains("..") || path.contains('\\') || path.contains('%') || path.contains('\u0000')) {
            return null
        }
        val normalized = path.removePrefix("/")
        if (normalized !in ALLOWED_RELATIVE_PATHS) return null
        return "$ASSET_ROOT/$normalized"
    }

    fun responseHeadersFor(assetPath: String): Map<String, String> {
        val base = linkedMapOf(
            "Cache-Control" to "no-cache",
            "X-Content-Type-Options" to "nosniff",
        )
        if (assetPath == "$ASSET_ROOT/avatar_viewer.html") {
            base["Content-Security-Policy"] = VIEWER_HTML_CSP
        }
        return base
    }
}

sealed interface AvatarViewerState {
    data object Loading : AvatarViewerState
    data object Ready : AvatarViewerState
    data class Fallback(val reason: String, val unexpected: Boolean = false) : AvatarViewerState
}

sealed interface AvatarViewerEvent {
    data object SceneReady : AvatarViewerEvent
    data class WebGLError(val reason: String?, val unexpected: Boolean = false) : AvatarViewerEvent
    data object LoadTimeout : AvatarViewerEvent
}

private val CONTROL_CHARS_RE = Regex("[\\p{Cntrl}]+")
private val UNSAFE_REASON_CHARS_RE = Regex("[^A-Za-z0-9_.: -]")

internal fun sanitizeWebGLErrorReason(raw: String?): String =
    raw.orEmpty()
        .replace(CONTROL_CHARS_RE, " ")
        .replace(UNSAFE_REASON_CHARS_RE, "_")
        .trim()
        .take(120)
        .ifEmpty { "webgl_error" }

internal fun reduceAvatarViewerState(
    current: AvatarViewerState,
    event: AvatarViewerEvent,
): AvatarViewerState {
    if (current is AvatarViewerState.Fallback) return current
    return when (event) {
        AvatarViewerEvent.SceneReady -> AvatarViewerState.Ready
        AvatarViewerEvent.LoadTimeout ->
            if (current == AvatarViewerState.Loading) {
                AvatarViewerState.Fallback("timeout", unexpected = false)
            } else {
                current
            }
        is AvatarViewerEvent.WebGLError ->
            AvatarViewerState.Fallback(
                reason = sanitizeWebGLErrorReason(event.reason),
                unexpected = event.unexpected,
            )
    }
}

/**
 * Pure 3-state touch arbiter: claims horizontal drag gestures for 360° avatar
 * orbiting while making vertical scroll yields sticky for the entire gesture.
 */
internal class AvatarOrbitTouchArbiter(private val touchSlop: Int) {
    enum class AxisLock {
        UNDECIDED,
        HORIZONTAL,
        VERTICAL,
    }

    var axisLock: AxisLock = AxisLock.UNDECIDED
        private set

    private var downX = 0f
    private var downY = 0f

    fun onDown(x: Float, y: Float): Boolean {
        downX = x
        downY = y
        axisLock = AxisLock.UNDECIDED
        return false
    }

    fun onMove(x: Float, y: Float): Boolean {
        when (axisLock) {
            AxisLock.VERTICAL -> return false
            AxisLock.HORIZONTAL -> return true
            AxisLock.UNDECIDED -> Unit
        }
        val dx = abs(x - downX)
        val dy = abs(y - downY)
        return when {
            dy > touchSlop && dy > dx * 1.2f -> {
                axisLock = AxisLock.VERTICAL
                false
            }
            dx > touchSlop -> {
                axisLock = AxisLock.HORIZONTAL
                true
            }
            else -> false
        }
    }

    fun onUpOrCancel(): Boolean {
        axisLock = AxisLock.UNDECIDED
        return false
    }
}
