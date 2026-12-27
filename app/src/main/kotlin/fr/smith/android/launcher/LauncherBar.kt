package fr.smith.android.launcher

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.smith.android.R
import kotlin.math.abs

private val BarColor = Color(0xFF1E2124)

/** Barre basse permanente : chaque geste de navigation y a son équivalent en un toucher. */
@Composable
internal fun LauncherBar(
    pane: LauncherPane,
    query: String,
    onQuery: (String) -> Unit,
    onSubmit: () -> Unit,
    onSearch: () -> Unit,
    onApps: () -> Unit,
    onHome: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shape = RoundedCornerShape(28.dp)
        val field = Modifier.weight(1f).heightIn(min = 54.dp)
        if (pane == LauncherPane.SEARCH) {
            Surface(field, color = BarColor, contentColor = Color.White, shape = shape) {
                SearchField(query, onQuery, onSubmit)
            }
        } else {
            Surface(onSearch, field, color = BarColor, contentColor = Color(0xFFC6CBCD), shape = shape) {
                BarContent { Text(stringResource(R.string.launcher_search_google), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        when (pane) {
            LauncherPane.HOME -> BarButton(R.drawable.ui_apps, R.string.launcher_apps, onApps)
            LauncherPane.PICK -> BarButton(R.drawable.ui_check, R.string.launcher_done, onHome)
            else -> BarButton(R.drawable.ui_close, R.string.launcher_close, onHome)
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onSubmit: () -> Unit) {
    val focus = remember { FocusRequester() }
    val label = stringResource(R.string.launcher_search_google)
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
        cursorBrush = SolidColor(Color.White),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
        modifier = Modifier.focusRequester(focus).semantics { contentDescription = label },
    ) { input ->
        BarContent {
            Box {
                if (query.isEmpty()) Text(label, color = Color(0xFF9CA4A7), maxLines = 1, overflow = TextOverflow.Ellipsis)
                input()
            }
        }
    }
}

@Composable
private fun BarContent(content: @Composable () -> Unit) {
    Row(
        Modifier.heightIn(min = 54.dp).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ui_search), null, Modifier.size(20.dp), tint = LocalContentColor.current)
        content()
    }
}

@Composable
private fun BarButton(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
    val description = stringResource(label)
    Surface(
        onClick,
        Modifier.size(54.dp).semantics { contentDescription = description },
        color = BarColor,
        contentColor = Color.White,
        shape = CircleShape,
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(painterResource(icon), null, Modifier.size(22.dp)) }
    }
}

/** Annonce ce que fera le relâchement ; s'allume une fois le seuil franchi. */
@Composable
internal fun BoxScope.PullHint(pull: EdgePull, @StringRes down: Int?, @StringRes up: Int?) {
    listOf(down to Alignment.TopCenter, up to Alignment.BottomCenter).forEach { (text, side) ->
        if (text == null) return@forEach
        val direction = if (side == Alignment.TopCenter) 1f else -1f
        Text(
            stringResource(text),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.align(side).padding(20.dp).graphicsLayer {
                val progress = (direction * pull.offset / pull.threshold).coerceAtLeast(0f)
                alpha = if (progress >= 1f) 1f else abs(progress) * 0.5f
                translationY = direction * (progress.coerceAtMost(1f) - 1f) * 24.dp.toPx()
            }.clearAndSetSemantics { },
        )
    }
}
