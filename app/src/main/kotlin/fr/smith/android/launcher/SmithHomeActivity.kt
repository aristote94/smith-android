package fr.smith.android.launcher

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import fr.smith.android.R
import fr.smith.android.ui.theme.SmithTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Activité HOME distincte : le point d'entrée historique du pack reste intact. */
class SmithHomeActivity : ComponentActivity() {
    private val catalog by lazy { LauncherCatalog(this) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var refreshJob: Job? = null
    private var entries by mutableStateOf<List<LauncherEntry>?>(null)
    private var failed by mutableStateOf(false)
    private var query by mutableStateOf("")
    private var registered = false

    private val packagesChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmithTheme {
                BackHandler { query = "" }
                LauncherList(
                    entries = entries,
                    failed = failed,
                    query = query,
                    onQueryChange = { query = it },
                    onLaunch = ::openApp,
                    onRetry = ::refresh,
                    onHomeSettings = ::openHomeSettings,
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

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        query = ""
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
                entries = withContext(Dispatchers.IO) { catalog.read() }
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
            query = ""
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

    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}

@Composable
private fun LauncherList(
    entries: List<LauncherEntry>?,
    failed: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onLaunch: (LauncherEntry) -> Unit,
    onRetry: () -> Unit,
    onHomeSettings: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                TextButton(onClick = onHomeSettings) {
                    Text(stringResource(R.string.launcher_home_settings))
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text(stringResource(R.string.launcher_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            when {
                failed -> {
                    Text(stringResource(R.string.state_error))
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.launcher_retry)) }
                }
                entries == null -> Text(stringResource(R.string.state_loading))
                else -> {
                    val matches = searchLauncherEntries(entries, query)
                    if (matches.isEmpty()) Text(stringResource(R.string.launcher_empty))
                    LazyColumn(Modifier.weight(1f)) {
                        items(matches, key = { it.key }) { entry ->
                            TextButton(
                                onClick = { onLaunch(entry) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(entry.label, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
        }
    }
}
