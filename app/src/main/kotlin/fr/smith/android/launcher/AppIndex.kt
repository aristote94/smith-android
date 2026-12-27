package fr.smith.android.launcher

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Normalizer
import kotlin.math.exp

/** Premier repère de l'index : ramène aux favoris sans lever le doigt. */
internal const val INDEX_HOME = "★"

internal fun appSections(entries: List<LauncherEntry>): Map<String, List<LauncherEntry>> =
    entries.groupBy { entry ->
        val initial = Normalizer.normalize(entry.label.trimStart(), Normalizer.Form.NFD).firstOrNull()
        initial?.takeIf { it.isLetter() }?.uppercaseChar()?.toString() ?: "#"
    }

/** Position de l'en-tête de chaque section dans la liste (un en-tête, puis ses applications). */
internal fun sectionPositions(sections: Map<String, List<LauncherEntry>>): Map<String, Int> {
    var next = 0
    return sections.mapValues { (_, apps) -> next.also { next += apps.size + 1 } }
}

/** Alphabet qui se creuse en vague autour du doigt. [onSelect] reçoit null au relâchement. */
@Composable
internal fun AppIndex(
    letters: List<String>,
    description: String,
    onLeft: Boolean,
    haptics: LauncherHaptics,
    modifier: Modifier = Modifier,
    onSelect: (String?) -> Unit,
) {
    val select by rememberUpdatedState(onSelect)
    val feedback by rememberUpdatedState(haptics)
    var finger by remember { mutableFloatStateOf(0f) }
    var touching by remember { mutableStateOf(false) }
    val strength by animateFloatAsState(
        targetValue = if (touching) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "index",
    )
    BoxWithConstraints(
        modifier.width(48.dp)
            .systemGestureExclusion()
            .clearAndSetSemantics {
                contentDescription = description
                customActions = letters.filter { it != INDEX_HOME }.map { letter ->
                    CustomAccessibilityAction(letter) {
                        select(letter)
                        select(null)
                        true
                    }
                }
            }
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var active: String? = null
                    fun move(y: Float) {
                        finger = y.coerceIn(0f, size.height.toFloat())
                        val letter = letters[(y / size.height * letters.size).toInt().coerceIn(letters.indices)]
                        if (letter != active) {
                            active = letter
                            feedback.tick()
                            select(letter)
                        }
                    }
                    try {
                        down.consume()
                        touching = true
                        move(down.position.y)
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            move(change.position.y)
                        }
                    } finally {
                        touching = false
                        select(null)
                    }
                }
            },
    ) {
        val density = LocalDensity.current
        val step = maxHeight / letters.size
        val stepPx = with(density) { step.toPx() }
        val reach = with(density) { (if (onLeft) 72.dp else (-72).dp).toPx() }
        // Lettres ajustées à la hauteur : l'index tient sous le pouce et la vague les agrandit.
        val letterSize = with(density) { minOf(11.sp.toPx(), stepPx * 0.74f).toSp() }
        val growth = with(density) { (26.dp.toPx() / letterSize.toPx() - 1f).coerceIn(1f, 2.6f) }
        // Écran très bas (paysage) : une lettre sur n au repos, toutes sous le doigt.
        val stride = kotlin.math.ceil(9.dp / step).toInt().coerceAtLeast(1)
        Column(Modifier.fillMaxHeight()) {
            letters.forEachIndexed { index, letter ->
                Box(
                    Modifier.width(48.dp).weight(1f).graphicsLayer {
                        // Largeur de vague d'environ deux lettres, ou 40 dp si l'index est court.
                        val sigma = maxOf(stepPx * 2.2f, 40.dp.toPx())
                        val distance = (stepPx * (index + 0.5f) - finger) / sigma
                        val wave = strength * exp(-distance * distance / 2f)
                        translationX = reach * wave
                        translationY = distance * wave * sigma * 0.7f
                        scaleX = 1f + growth * wave
                        scaleY = scaleX
                        alpha = if (index % stride == 0) 0.8f + 0.2f * wave.coerceIn(0f, 1f) else wave.coerceIn(0f, 1f)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        letter,
                        color = Color.White,
                        fontSize = letterSize,
                        lineHeight = letterSize,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        // Lisible aussi au-dessus de la texture ou d'une photo claire.
                        style = LocalTextStyle.current.copy(shadow = Shadow(Color.Black, blurRadius = 10f)),
                    )
                }
            }
        }
    }
}
