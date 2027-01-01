package com.diaadia.app.ui

import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

internal val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
internal val EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

@Composable
internal fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

internal fun fadeThroughTransform(reduceMotion: Boolean): ContentTransform =
    if (reduceMotion) {
        fadeIn(tween(40)) togetherWith fadeOut(tween(30))
    } else {
        fadeIn(tween(120, easing = EmphasizedDecelerateEasing)) togetherWith
            fadeOut(tween(80, easing = EmphasizedAccelerateEasing))
    }

internal fun sharedAxisXTransform(forward: Boolean, reduceMotion: Boolean): ContentTransform =
    if (reduceMotion) {
        fadeIn(tween(40)) togetherWith fadeOut(tween(30))
    } else {
        val enter: EnterTransition = slideInHorizontally(
            animationSpec = tween(160, easing = EmphasizedDecelerateEasing),
            initialOffsetX = { if (forward) it / 14 else -it / 14 },
        ) + fadeIn(tween(130, easing = EmphasizedDecelerateEasing))
        val exit: ExitTransition = slideOutHorizontally(
            animationSpec = tween(100, easing = EmphasizedAccelerateEasing),
            targetOffsetX = { if (forward) -it / 18 else it / 18 },
        ) + fadeOut(tween(90, easing = EmphasizedAccelerateEasing))
        enter togetherWith exit
    }
