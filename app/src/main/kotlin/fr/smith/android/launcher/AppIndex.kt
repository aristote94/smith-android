package fr.smith.android.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Normalizer

internal fun appSections(entries: List<LauncherEntry>): Map<String, List<LauncherEntry>> =
    entries.groupBy { entry ->
        val initial = Normalizer.normalize(entry.label.trimStart(), Normalizer.Form.NFD).firstOrNull()
        initial?.takeIf { it.isLetter() }?.uppercaseChar()?.toString() ?: "#"
    }

@Composable
internal fun AppIndex(
    letters: List<String>,
    description: String,
    modifier: Modifier,
    onSelect: (String) -> Unit,
) {
    val select by rememberUpdatedState(onSelect)
    var active by remember(letters) { mutableStateOf<String?>(null) }
    BoxWithConstraints(
        modifier.width(48.dp)
            .clearAndSetSemantics {
                contentDescription = description
                customActions = letters.map { letter ->
                    CustomAccessibilityAction(letter) { select(letter); true }
                }
            }
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun move(y: Float) {
                        val index = (y / size.height * letters.size).toInt().coerceIn(letters.indices)
                        val letter = letters[index]
                        if (letter != active) {
                            active = letter
                            select(letter)
                        }
                    }
                    try {
                        down.consume()
                        move(down.position.y)
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            move(change.position.y)
                        }
                    } finally {
                        active = null
                    }
                }
            },
    ) {
        val step = maxHeight / letters.size
        val minimum = with(LocalDensity.current) { 16.sp.toDp() }
        val stride = kotlin.math.ceil(minimum / step).toInt().coerceAtLeast(1)
        Column(Modifier.fillMaxHeight()) {
            letters.forEachIndexed { index, letter ->
                Box(Modifier.width(48.dp).weight(1f), contentAlignment = Alignment.Center) {
                    if (index % stride == 0) {
                        Text(letter, color = Color.White, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1)
                    }
                }
            }
        }
        active?.let { letter ->
            Box(
                Modifier.offset(x = (-52).dp, y = step * (letters.indexOf(letter) + 0.5f) - 24.dp)
                    .size(48.dp).background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(letter, color = Color.Black, fontSize = 22.sp)
            }
        }
    }
}
