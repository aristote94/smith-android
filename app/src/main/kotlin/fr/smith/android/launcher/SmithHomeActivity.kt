package fr.smith.android.launcher

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.smith.android.MainActivity
import fr.smith.android.R
import fr.smith.android.ui.theme.SmithTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Activité HOME distincte : le point d'entrée historique du pack reste intact. */
class SmithHomeActivity : ComponentActivity() {
    private val catalog by lazy { LauncherCatalog(this) }
    private val preferenceStore by lazy { LauncherPreferenceStore(this) }
    private val shortcuts by lazy { AppShortcuts(this) }
    private val playback by lazy { PlaybackWatcher(this) }
    private val battery by lazy { BatteryUsage(this) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var refreshJob: Job? = null
    private var entries by mutableStateOf<List<LauncherEntry>?>(null)
    private var failed by mutableStateOf(false)
    private var preferences by mutableStateOf(LauncherPreferences())
    private var resetToken by mutableIntStateOf(0)
    private var registered = false
    private val wallpaperPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) selectWallpaper(uri)
    }

    private val packagesChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            LauncherIconCache.clear()
            refresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // L'interface est toujours sombre : icônes système claires même si Android est en thème clair.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        preferences = preferenceStore.read()
        setContent {
            SmithTheme {
                val session by LauncherMedia.state.collectAsStateWithLifecycle()
                val heard by playback.state.collectAsStateWithLifecycle()
                val media = if (session.connected) session else heard
                SmithLauncherScreen(
                    entries = entries,
                    failed = failed,
                    preferences = preferences,
                    resetToken = resetToken,
                    media = media,
                    actions = LauncherActions(
                        launch = ::openApp,
                        retry = ::refresh,
                        homeSettings = ::openHomeSettings,
                        pack = { startActivity(Intent(this, MainActivity::class.java)) },
                        preferences = ::savePreferences,
                        chooseWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) },
                        clearWallpaper = ::clearSelectedWallpaper,
                        mediaSettings = ::openMediaSettings,
                        mediaToggle = { if (session.connected) LauncherMedia.toggle() else playback.toggle() },
                        mediaPrevious = { if (session.connected) LauncherMedia.previous() else playback.previous() },
                        mediaNext = { if (session.connected) LauncherMedia.next() else playback.next() },
                        appInfo = { if (!shortcuts.openInfo(it)) unavailable() },
                        shortcuts = { withContext(Dispatchers.IO) { shortcuts.read(it) } },
                        launchShortcut = { if (!shortcuts.launch(it)) unavailable() },
                        calendar = ::openCalendar,
                        shortcutsAllowed = shortcuts::allowed,
                        searchWeb = ::searchWeb,
                        battery = { withContext(Dispatchers.IO) { battery.read() } },
                        batterySettings = { openFirst(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) },
                        usageAccess = ::openUsageAccess,
                    ),
                )
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, packagesChanged, filter, ContextCompat.RECEIVER_EXPORTED)
        registered = true
    }

    override fun onStart() {
        super.onStart()
        playback.start()
    }

    override fun onStop() {
        playback.stop()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        resetToken++
        refresh()
    }

    override fun onDestroy() {
        if (registered) unregisterReceiver(packagesChanged)
        scope.cancel()
        super.onDestroy()
    }

    private fun refresh() {
        refreshJob?.cancel()
        failed = false
        refreshJob = scope.launch {
            try {
                val read = withContext(Dispatchers.IO) { catalog.read() }
                entries = read
                // Icônes prêtes avant le premier défilement ; déjà en cache, le parcours est immédiat.
                withContext(Dispatchers.IO) {
                    read.forEach {
                        ensureActive()
                        LauncherIconCache.load(applicationContext, it)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                failed = true
            }
        }
    }

    private fun openApp(entry: LauncherEntry) {
        try {
            catalog.launch(entry)
        } catch (_: ActivityNotFoundException) {
            unavailable()
        } catch (_: SecurityException) {
            unavailable()
        }
    }

    private fun unavailable() {
        Toast.makeText(this, R.string.launcher_open_failed, Toast.LENGTH_SHORT).show()
        refresh()
    }

    /** SMITH n'a pas accès au réseau : la requête part dans l'application Google, sinon le navigateur. */
    private fun searchWeb(query: String) {
        val google = Intent(Intent.ACTION_WEB_SEARCH)
            .setPackage("com.google.android.googlequicksearchbox")
            .putExtra(SearchManager.QUERY, query)
        val page = Uri.parse("https://www.google.com/search").buildUpon().appendQueryParameter("q", query).build()
        openFirst(google, Intent(Intent.ACTION_VIEW, page))
    }

    /** Page de SMITH si l'appareil la propose, sinon la liste des applications. */
    private fun openUsageAccess() {
        val list = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        openFirst(Intent(list).setData(Uri.fromParts("package", packageName, null)), list)
    }

    private fun openFirst(vararg intents: Intent) {
        for (intent in intents) {
            try {
                startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
                // Essaie la suivante.
            } catch (_: SecurityException) {
                // Idem : activité présente mais non accessible.
            }
        }
        unavailable()
    }

    private fun openCalendar() {
        try {
            startActivity(
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: ActivityNotFoundException) {
            unavailable()
        }
    }

    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun openMediaSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Directement la page de SMITH, plutôt que la liste de toutes les applications.
            val service = ComponentName(this, SmithMediaListener::class.java).flattenToString()
            try {
                startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, service),
                )
                return
            } catch (_: ActivityNotFoundException) {
                // Certains constructeurs n'ont que la liste.
            }
        }
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.launcher_media_settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun savePreferences(value: LauncherPreferences) {
        preferences = value
        preferenceStore.write(value)
    }

    private fun selectWallpaper(uri: Uri) {
        if (!uri.isLauncherWallpaper()) return
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val previous = preferences.wallpaperUri
            savePreferences(preferences.copy(wallpaperUri = uri.toString()))
            if (previous != uri.toString()) releaseWallpaper(previous)
        } catch (_: SecurityException) {
            Toast.makeText(this, R.string.launcher_wallpaper_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun clearSelectedWallpaper() {
        val previous = preferences.wallpaperUri
        savePreferences(preferences.copy(wallpaperUri = null))
        releaseWallpaper(previous)
    }

    private fun releaseWallpaper(previous: String?) {
        if (previous == null) return
        try {
            contentResolver.releasePersistableUriPermission(
                Uri.parse(previous),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // Le document a pu être retiré ou le droit révoqué par l'utilisateur.
        }
    }
}
