package fr.smith.android.launcher

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.BatteryManager
import android.text.format.DateFormat
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import fr.smith.android.iconpack.IconPackCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Date

internal data class HomeReadout(val time: String, val date: String, val battery: Int?)

@Composable
internal fun homeReadout(): HomeReadout {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    fun current(): HomeReadout {
        val now = Date()
        val manager = context.getSystemService(BatteryManager::class.java)
        return HomeReadout(
            time = DateFormat.getTimeFormat(context).format(now),
            date = DateFormat.getLongDateFormat(context).format(now),
            battery = manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                ?.takeIf { it in 0..100 },
        )
    }
    val readout = remember(owner, context) { mutableStateOf(current()) }
    LaunchedEffect(owner, context) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                readout.value = current()
                delay(60_000L - System.currentTimeMillis() % 60_000L)
            }
        }
    }
    return readout.value
}

@Composable
internal fun HomeBackdrop(preferences: LauncherPreferences) {
    val context = LocalContext.current.applicationContext
    val bitmap = remember(preferences.wallpaperUri, context) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(preferences.wallpaperUri, context) {
        bitmap.value = withContext(Dispatchers.IO) {
            preferences.wallpaperUri?.let { decodeWallpaper(context, Uri.parse(it)) }
        }
    }
    val baseColor = if (preferences.palette == LauncherPalette.AMOLED) {
        Color.Black
    } else {
        Color(0xFF17191C)
    }
    Box(Modifier.fillMaxSize().background(baseColor)) {
        bitmap.value?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (preferences.highContrast) 0.82f else 0.6f)))
        }
    }
}

private fun decodeWallpaper(context: Context, uri: Uri): Bitmap? {
    if (!uri.isLauncherWallpaper()) return null
    return try {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 1920 || bounds.outHeight / sample > 2560) sample *= 2
        resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    } catch (_: java.io.IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** Évite que les icônes clignotent pendant le défilement rapide de l'alphabet. */
internal object LauncherIconCache {
    private val icons = LruCache<String, Bitmap>(256)
    operator fun get(key: String): Bitmap? = icons[key]
    operator fun set(key: String, icon: Bitmap) { icons.put(key, icon) }
    fun clear() = icons.evictAll()
}

@Composable
internal fun LauncherIcon(entry: LauncherEntry, useSmithIcons: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val resource = if (useSmithIcons) IconPackCatalog.entries.firstOrNull {
        it.packageName == entry.packageName
    }?.iconRes else null
    val bitmap = remember(entry.key, resource, context) { mutableStateOf(LauncherIconCache[entry.key]) }
    LaunchedEffect(entry.key, resource, context) {
        if (resource != null || bitmap.value != null) return@LaunchedEffect
        bitmap.value = withContext(Dispatchers.IO) {
            try {
                context.packageManager.getActivityIcon(
                    ComponentName(entry.packageName, entry.activityName),
                ).toBitmap(width = 96, height = 96).also { LauncherIconCache[entry.key] = it }
            } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
                null
            } catch (_: RuntimeException) {
                null
            }
        }
    }
    Box(
        modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF27292C)),
        contentAlignment = Alignment.Center,
    ) {
        if (resource != null) {
            Image(painterResource(resource), null, Modifier.size(40.dp))
        } else {
            val icon = bitmap.value
            if (icon != null) Image(icon.asImageBitmap(), null, Modifier.size(38.dp))
            else Text(entry.label.take(1).uppercase(), color = Color.White)
        }
    }
}
