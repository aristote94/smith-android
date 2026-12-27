package fr.smith.android.launcher

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import fr.smith.android.R
import fr.smith.android.ui.theme.SmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LauncherGesturesTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val alphabet = ('A'..'Z').map { LauncherEntry("org.example.$it", "Main", "$it Notes") }
    private val resetToken = mutableStateOf(0)
    private val preferences = mutableStateOf(LauncherPreferences())
    private var launched: LauncherEntry? = null
    private var searched: String? = null
    private var skipped = 0
    private var battery = BatteryReport(level = 82)
    private var asked = 0
    private var inspected: LauncherEntry? = null

    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)
    private fun button(id: Int) = compose.onNodeWithContentDescription(text(id))
    private fun app(index: Int) = compose.onNodeWithText(alphabet[index].label)

    /** Sur l'accueil, un favori n'a pas de nom affiché, seulement une description. */
    private fun favourite(index: Int) = compose.onNodeWithContentDescription(alphabet[index].label)

    private fun showLauncher(favourites: Int = 0, media: LauncherMediaState = LauncherMediaState()) {
        preferences.value = LauncherPreferences(favourites = alphabet.take(favourites).map { it.key })
        val actions = LauncherActions(
            launch = { launched = it },
            retry = {},
            homeSettings = {},
            pack = {},
            preferences = { preferences.value = it },
            chooseWallpaper = {},
            clearWallpaper = {},
            mediaNext = { skipped++ },
            searchWeb = { searched = it },
            appInfo = { inspected = it },
            battery = { battery },
            usageAccess = { asked++ },
        )
        compose.setContent {
            SmithTheme {
                SmithLauncherScreen(alphabet, false, preferences.value, resetToken.value, actions, media)
            }
        }
    }

    /** Geste vertical dans la zone vide de l'accueil, loin de l'alphabet et des bords système. */
    private fun dragHome(fromY: Float, toY: Float) = compose.onRoot().performTouchInput {
        swipe(Offset(width * 0.4f, height * fromY), Offset(width * 0.4f, height * toY), 400)
    }

    private fun assertHome() = button(R.string.launcher_customize).assertIsDisplayed()

    @Test fun indexSlideReachesLastLetterThenStarReturnsHome() {
        showLauncher()
        button(R.string.launcher_index).performTouchInput { swipeDown() }
        app(25).assertIsDisplayed()
        button(R.string.launcher_index).performTouchInput { swipe(bottomCenter, topCenter, 400) }
        assertHome()
    }

    @Test fun pullingUpOpensAppsAndPullingDownReturnsHome() {
        showLauncher(2)
        dragHome(0.75f, 0.35f)
        button(R.string.launcher_close).assertIsDisplayed()
        app(2).assertIsDisplayed()
        dragHome(0.35f, 0.75f)
        assertHome()
    }

    @Test fun shortPullDoesNothing() {
        showLauncher(2)
        dragHome(0.60f, 0.56f)
        assertHome()
    }

    @Test fun pullingDownSearchesAndKeyboardOpensBestResult() {
        showLauncher(2)
        dragHome(0.35f, 0.75f)
        compose.onNode(hasSetTextAction()).performTextInput("q")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.runOnIdle { assertEquals(alphabet[16], launched) }
        assertHome()
    }

    @Test fun submittingWithoutMatchingAppSearchesGoogle() {
        showLauncher()
        compose.onNodeWithText(text(R.string.launcher_search_google)).performClick()
        compose.onNode(hasSetTextAction()).performTextInput(" météo paris ")
        compose.onNodeWithText(text(R.string.launcher_web_result, "météo paris")).assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.runOnIdle {
            assertNull(launched)
            assertEquals("météo paris", searched)
        }
    }

    @Test fun homeButtonResetsSearch() {
        showLauncher()
        compose.onNodeWithText(text(R.string.launcher_search_google)).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("xyz")
        compose.runOnIdle { resetToken.value++ }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        assertHome()
    }

    @Test fun backReturnsHomeFromApps() {
        showLauncher(1)
        button(R.string.launcher_apps).performClick()
        button(R.string.launcher_close).assertIsDisplayed()
        Espresso.pressBack()
        assertHome()
    }

    @Test fun welcomePicksFavouritesThenLaunchesOne() {
        showLauncher()
        compose.onNodeWithText(text(R.string.launcher_pick)).performClick()
        app(1).performClick()
        app(0).performClick()
        compose.runOnIdle {
            assertNull(launched)
            assertEquals(listOf(alphabet[1].key, alphabet[0].key), preferences.value.favourites)
        }
        button(R.string.launcher_done).performClick()
        favourite(1).performClick()
        compose.runOnIdle { assertEquals(alphabet[1], launched) }
    }

    @Test fun swipingListRowLeftTogglesFavouriteWithoutLaunching() {
        showLauncher()
        button(R.string.launcher_apps).performClick()
        app(0).performTouchInput { swipeLeft(durationMillis = 400) }
        compose.runOnIdle {
            assertEquals(listOf(alphabet[0].key), preferences.value.favourites)
            assertNull(launched)
        }
    }

    @Test fun swipingFavouriteRightAndHoldingBothOpenItsQuickView() {
        showLauncher(2)
        val options = text(R.string.launcher_options)
        compose.onNodeWithText(options).assertDoesNotExist()
        favourite(0).performTouchInput { swipe(center, center + Offset(width * 2f, 0f), 400) }
        app(0).assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithText(options).assertDoesNotExist()
        favourite(1).performTouchInput { longClick() }
        app(1).assertIsDisplayed()
        compose.runOnIdle { assertNull(launched) }
        compose.onNodeWithText(options).performClick()
        compose.onNodeWithText(text(R.string.launcher_app_info)).assertIsDisplayed()
    }

    @Test fun indexFitsInLowerHalfWithinThumbReach() {
        showLauncher(1)
        val screen = compose.onRoot().fetchSemanticsNode().size.height
        val index = button(R.string.launcher_index).fetchSemanticsNode().boundsInRoot
        assertTrue(index.height <= screen * 0.5f)
        assertTrue(index.top >= screen * 0.35f)
    }

    @Test fun playbackIsShownOnHomeAndSwipingItSkips() {
        val media = LauncherMediaState(
            connected = true, hasSession = true, title = "Titre test", playing = true,
            controls = MediaControls(toggle = true, next = true),
        )
        showLauncher(1, media)
        compose.onNodeWithText("Titre test").assertIsDisplayed()
            .performTouchInput { swipeLeft(durationMillis = 400) }
        compose.runOnIdle { assertEquals(1, skipped) }
        button(R.string.launcher_apps).performClick()
        compose.onNodeWithText("Titre test").assertDoesNotExist()
    }

    @Test fun holdingAndDraggingReordersTwiceInARow() {
        showLauncher(3)
        val (a, b, c) = alphabet.take(3).map { it.key }
        dragFavourite(0, rowsDown = 2)
        compose.runOnIdle { assertEquals(listOf(b, c, a), preferences.value.favourites) }
        dragFavourite(0, rowsDown = -1)
        compose.runOnIdle {
            assertEquals(listOf(b, a, c), preferences.value.favourites)
            assertNull(launched)
        }
    }

    private fun dragFavourite(index: Int, rowsDown: Int) {
        val rowPx = 52 * context.resources.displayMetrics.density
        favourite(index).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(20) { moveBy(Offset(0f, rowPx * rowsDown / 20f)) }
            up()
        }
        compose.waitForIdle()
    }

    @Test fun reorderingIsAvailableWithoutGestures() {
        showLauncher(2)
        val label = text(R.string.launcher_move_down)
        val action = compose.onNode(
            SemanticsMatcher("propose « $label »") { node ->
                node.config.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.label == label }
            },
        ).fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == label }
        compose.runOnIdle { action.action() }
        compose.runOnIdle {
            assertEquals(listOf(alphabet[1].key, alphabet[0].key), preferences.value.favourites)
        }
    }

    @Test fun holdingEmptyAreaOpensSettings() {
        showLauncher(1)
        compose.onRoot().performTouchInput { longClick(Offset(width * 0.4f, height * 0.5f)) }
        compose.onNodeWithText(text(R.string.launcher_appearance)).assertIsDisplayed()
    }

    @Test fun batteryOpensFromHomeAndAsksForAccess() {
        showLauncher(1)
        openBattery()
        compose.onNodeWithText(text(R.string.launcher_usage_allow)).performClick()
        compose.runOnIdle { assertEquals(1, asked) }
    }

    @Test fun batteryListsMostUsedAppsAndOpensTheirSettings() {
        battery = BatteryReport(
            level = 82,
            usage = listOf(
                AppUsage(alphabet[2].packageName, 135 * 60_000L),
                AppUsage("org.example.hidden", 90 * 60_000L),
                AppUsage(alphabet[0].packageName, 12 * 60_000L),
                AppUsage(alphabet[1].packageName, 30_000L),
            ),
        )
        showLauncher()
        openBattery()
        compose.onNodeWithText(text(R.string.launcher_hours, 2, 15)).assertIsDisplayed()
        app(1).assertDoesNotExist()
        app(0).performClick()
        compose.waitUntil { inspected != null }
        assertEquals(alphabet[0], inspected)
    }

    private fun openBattery() {
        val label = text(R.string.launcher_battery_title)
        compose.onNode(
            SemanticsMatcher("ouvre « $label »") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label },
        ).performClick()
        compose.onNodeWithText(label).assertIsDisplayed()
    }

    @Test fun indexMovesToLeftSideAndStillReachesLastLetter() {
        showLauncher(1)
        compose.runOnIdle { preferences.value = preferences.value.copy(indexOnLeft = true) }
        val index = button(R.string.launcher_index)
        val width = compose.onRoot().fetchSemanticsNode().size.width
        assertTrue(index.fetchSemanticsNode().boundsInRoot.center.x < width / 2f)
        index.performTouchInput { swipeDown() }
        app(25).assertIsDisplayed()
    }
}
