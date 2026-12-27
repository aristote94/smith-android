package fr.smith.android.launcher

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import fr.smith.android.R
import kotlin.math.roundToInt

/** Laisse libre la colonne occupée par l'alphabet. */
internal fun Modifier.besideIndex(preferences: LauncherPreferences): Modifier =
    if (preferences.indexOnLeft) absolutePadding(left = 52.dp, right = 16.dp) else absolutePadding(left = 16.dp, right = 52.dp)

@Composable
internal fun AppsPane(
    sections: Map<String, List<LauncherEntry>>,
    state: LazyListState,
    picking: Boolean,
    focus: () -> String?,
    preferences: LauncherPreferences,
    haptics: LauncherHaptics,
    rows: AppRowActions,
    onDismiss: () -> Unit,
) {
    val pull = rememberEdgePull(haptics, flick = false, onDown = onDismiss, onUp = null)
    // Index à gauche : la vague avance du côté des icônes, la liste s'écarte pour la laisser passer.
    // [focus] n'est lu qu'au dessin : changer de lettre ne recompose ni l'écran ni les lignes.
    val scrubbing by remember(focus) { derivedStateOf { focus() != null } }
    val aside by animateDpAsState(if (preferences.indexOnLeft && scrubbing) 64.dp else 0.dp, label = "aside")
    val dim = animateFloatAsState(if (scrubbing) 0.22f else 1f, label = "dim")
    BoxWithConstraints(Modifier.fillMaxSize().nestedScroll(pull)) {
        // Marge haute et basse : même la première et la dernière lettre arrivent à portée de pouce.
        val padding = PaddingValues(top = maxHeight * 0.16f, bottom = maxHeight * 0.55f)
        LazyColumn(
            Modifier.fillMaxSize()
                .absoluteOffset { IntOffset(aside.roundToPx(), pull.offset.roundToInt()) }
                .besideIndex(preferences),
            state = state,
            contentPadding = padding,
        ) {
            sections.forEach { (letter, apps) ->
                // Pendant le parcours de l'alphabet, seule la lettre sous le doigt reste en pleine lumière.
                val light = Modifier.graphicsLayer { alpha = if (focus() == letter) 1f else dim.value }
                item(key = "section:$letter", contentType = "section") {
                    Text(
                        letter,
                        modifier = light
                            .padding(start = 8.dp, top = 18.dp, bottom = 4.dp).semantics { heading() },
                        color = Color(0xFFB8BEC1),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                items(apps, key = { it.key }, contentType = { "app" }) { entry ->
                    AppRow(
                        entry, preferences, haptics, rows,
                        modifier = light,
                        picking = picking,
                    )
                }
            }
        }
        if (picking) {
            Surface(
                Modifier.align(Alignment.TopCenter).padding(16.dp).fillMaxWidth(),
                color = Color(0xFF24282B),
                contentColor = Color.White,
                shape = RoundedCornerShape(20.dp),
            ) {
                Text(
                    stringResource(R.string.launcher_pick_hint),
                    Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        PullHint(pull, down = R.string.launcher_home, up = null)
    }
}

@Composable
internal fun SearchPane(
    results: List<LauncherEntry>,
    query: String,
    target: LauncherEntry?,
    onWeb: () -> Unit,
    preferences: LauncherPreferences,
    haptics: LauncherHaptics,
    rows: AppRowActions,
    onDismiss: () -> Unit,
) {
    val pull = rememberEdgePull(haptics, flick = false, onDown = onDismiss, onUp = null)
    val state = rememberLazyListState()
    LaunchedEffect(results) { state.scrollToItem(0) }
    Box(Modifier.fillMaxSize().nestedScroll(pull)) {
        // Liste inversée : le meilleur résultat touche le champ de saisie, sous le pouce.
        LazyColumn(
            Modifier.fillMaxSize().offset { IntOffset(0, pull.offset.roundToInt()) }.padding(horizontal = 16.dp),
            state = state,
            reverseLayout = true,
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            // La ligne claire est celle qu'ouvre la touche Entrée.
            if (query.isNotBlank()) {
                item(key = "web") { WebRow(query.trim(), highlighted = target == null, onWeb) }
            }
            items(results, key = { it.key }) { entry ->
                AppRow(entry, preferences, haptics, rows, highlighted = entry == target)
            }
        }
    }
}

@Composable
private fun WebRow(query: String, highlighted: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(if (highlighted) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ui_search), null, Modifier.size(24.dp), tint = Color.White)
        }
        Text(
            stringResource(R.string.launcher_web_result, query),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun CatalogueStatus(failed: Boolean, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(if (failed) R.string.state_error else R.string.state_loading), color = Color.White)
        if (failed) TextButton(onClick = onRetry) { Text(stringResource(R.string.launcher_retry), color = Color.White) }
    }
}
