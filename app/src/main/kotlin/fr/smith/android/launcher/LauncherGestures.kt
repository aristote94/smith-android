package fr.smith.android.launcher

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign

/** Retour tactile via la vue : aucune permission VIBRATE, respecte le réglage système. */
internal class LauncherHaptics(private val view: View, private val enabled: Boolean) {
    /** Cran léger : une lettre, un rang, un seuil franchi. */
    fun tick() = perform(HapticFeedbackConstants.CLOCK_TICK)

    /** Prise en main d'un élément. */
    fun press() = perform(HapticFeedbackConstants.LONG_PRESS)

    private fun perform(constant: Int) {
        if (enabled) view.performHapticFeedback(constant)
    }
}

@Composable
internal fun rememberLauncherHaptics(enabled: Boolean): LauncherHaptics {
    val view = LocalView.current
    return remember(view, enabled) { LauncherHaptics(view, enabled) }
}

/**
 * Tirage au-delà des bords d'une liste. Tant que la liste peut défiler elle garde la main ;
 * seul l'excédent du doigt (jamais celui d'une inertie) alimente le geste.
 */
internal class EdgePull(
    val threshold: Float,
    private val flickVelocity: Float,
    private val onArmed: () -> Unit,
    private val onDown: (() -> Unit)?,
    private val onUp: (() -> Unit)?,
) : NestedScrollConnection {
    var offset by mutableFloatStateOf(0f)
        private set

    val armed: Boolean get() = abs(offset) >= threshold

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        // Revenir en arrière annule d'abord le tirage, avant de faire défiler la liste.
        if (offset == 0f || available.y == 0f || sign(available.y) == sign(offset)) return Offset.Zero
        val used = if (abs(available.y) * RESISTANCE >= abs(offset)) -offset / RESISTANCE else available.y
        offset += used * RESISTANCE
        return Offset(0f, used)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
        if ((if (available.y > 0) onDown else onUp) == null) return Offset.Zero
        val before = armed
        offset = (offset + available.y * RESISTANCE).coerceIn(-2 * threshold, 2 * threshold)
        if (armed && !before) onArmed()
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val released = offset
        if (released == 0f) return Velocity.Zero
        val flicked = flickVelocity > 0f && abs(available.y) > flickVelocity &&
            sign(available.y) == sign(released)
        if (armed || flicked) (if (released > 0) onDown else onUp)?.invoke()
        try {
            animate(released, 0f) { value, _ -> offset = value }
        } finally {
            offset = 0f
        }
        return available
    }

    private companion object {
        const val RESISTANCE = 0.5f
    }
}

/** @param flick accepte aussi un geste bref et rapide ; à éviter sur une longue liste. */
@Composable
internal fun rememberEdgePull(
    haptics: LauncherHaptics,
    flick: Boolean,
    onDown: (() -> Unit)?,
    onUp: (() -> Unit)?,
): EdgePull {
    val density = LocalDensity.current
    val down by rememberUpdatedState(onDown)
    val up by rememberUpdatedState(onUp)
    return remember(density, haptics, flick, onDown == null, onUp == null) {
        with(density) {
            EdgePull(
                threshold = 44.dp.toPx(),
                flickVelocity = if (flick) 700.dp.toPx() else 0f,
                onArmed = haptics::tick,
                onDown = if (onDown == null) null else ({ down?.invoke() }),
                onUp = if (onUp == null) null else ({ up?.invoke() }),
            )
        }
    }
}

internal class SwipeAction(@DrawableRes val icon: Int, val run: () -> Unit)

/**
 * Ligne qui glisse sous le doigt et révèle l'action. Le geste n'est qu'un raccourci :
 * l'appelant doit exposer la même action autrement (menu, action d'accessibilité).
 */
@Composable
internal fun SwipeRow(
    haptics: LauncherHaptics,
    toRight: SwipeAction,
    toLeft: SwipeAction,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    var offset by remember { mutableFloatStateOf(0f) }
    val direction by remember { derivedStateOf { sign(offset) } }
    val right by rememberUpdatedState(toRight)
    val left by rememberUpdatedState(toLeft)
    val drag = rememberDraggableState { delta ->
        val before = abs(offset) >= threshold
        offset = (offset + delta * 0.7f).coerceIn(-1.4f * threshold, 1.4f * threshold)
        if (!before && abs(offset) >= threshold) haptics.tick()
    }
    Box(
        modifier.draggable(
            state = drag,
            orientation = Orientation.Horizontal,
            onDragStopped = {
                val released = offset
                if (abs(released) >= threshold) (if (released > 0) right else left).run()
                try {
                    animate(released, 0f) { value, _ -> offset = value }
                } finally {
                    offset = 0f
                }
            },
        ),
    ) {
        // Composés seulement pendant le geste : deux vecteurs de moins par ligne au défilement.
        if (direction > 0) SwipeGlyph(toRight.icon, Modifier.align(AbsoluteAlignment.CenterLeft)) { offset / threshold }
        if (direction < 0) SwipeGlyph(toLeft.icon, Modifier.align(AbsoluteAlignment.CenterRight)) { -offset / threshold }
        Box(
            Modifier.graphicsLayer { translationX = offset },
            contentAlignment = Alignment.CenterStart,
        ) { content() }
    }
}

@Composable
private fun SwipeGlyph(@DrawableRes icon: Int, modifier: Modifier, progress: () -> Float) {
    Icon(
        painterResource(icon),
        contentDescription = null,
        tint = Color.White,
        modifier = modifier.absolutePadding(left = 8.dp, right = 8.dp).size(24.dp).graphicsLayer {
            val value = progress().coerceIn(0f, 1f)
            alpha = if (value >= 1f) 1f else value * 0.5f
            scaleX = 0.6f + 0.4f * value
            scaleY = scaleX
        },
    )
}
