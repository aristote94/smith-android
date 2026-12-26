package fr.smith.android.launcher

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import fr.smith.android.R
import fr.smith.android.ui.theme.SmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LauncherDrawerTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val notes = LauncherEntry("org.example.notes", "Main", "Carnet")
    private val resetToken = mutableStateOf(0)
    private val preferences = mutableStateOf(LauncherPreferences())
    private var launched: LauncherEntry? = null

    private fun showLauncher(entries: List<LauncherEntry> = listOf(notes)) {
        val actions = LauncherActions(
            launch = { launched = it },
            retry = {},
            homeSettings = {},
            pack = {},
            preferences = { preferences.value = it },
            chooseWallpaper = {},
            clearWallpaper = {},
        )
        compose.setContent {
            SmithTheme {
                SmithLauncherScreen(entries, false, preferences.value, resetToken.value, actions)
            }
        }
    }

    private fun openDrawer() {
        compose.onNodeWithText(context.getString(R.string.launcher_apps)).performScrollTo().performClick()
    }

    @Test fun homeClearsUnmatchedSearchAndClosesDrawer() {
        showLauncher()
        openDrawer()
        compose.onNode(hasSetTextAction()).performTextInput("xyz")
        compose.onNodeWithText(context.getString(R.string.launcher_empty)).assertIsDisplayed()
        compose.runOnIdle { resetToken.value++ }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        openDrawer()
        compose.onNodeWithText(notes.label).assertIsDisplayed()
    }

    @Test fun favouriteLaunchesFromHomeAfterClosingDrawer() {
        showLauncher()
        openDrawer()
        compose.onNodeWithContentDescription(
            context.getString(R.string.launcher_favourite, notes.label),
        ).performClick()
        compose.onNodeWithText(context.getString(R.string.launcher_close)).performClick()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText(notes.label).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(notes, launched) }
    }

    @Test fun slidingDownIndexFromHomeReachesLastSection() {
        val apps = ('A'..'Z').map { LauncherEntry("org.example.$it", "Main", "$it Notes") }
        showLauncher(apps)
        compose.onNodeWithContentDescription(context.getString(R.string.launcher_index))
            .performTouchInput { swipeDown() }
        compose.onNodeWithText(apps.last().label).assertIsDisplayed()
    }
}
