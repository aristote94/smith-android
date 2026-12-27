package fr.smith.android.launcher

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.text.format.DateFormat
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import fr.smith.android.R
import fr.smith.android.iconpack.IconPackCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class HomeReadout(val time: String, val date: String, val day: String, val battery: Int?)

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
            // Langue des textes de l'application, pour ne pas mêler deux langues dans la phrase.
            day = SimpleDateFormat("EEEE", Locale.forLanguageTag(context.getString(R.string.launcher_language))).format(now),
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
internal fun HomeBackdrop(preferences: LauncherPreferences, quiet: Boolean) {
    val context = LocalContext.current.applicationContext
    if (preferences.showsSystemWallpaper) {
        val shade = when {
            preferences.highContrast -> 0.78f
            quiet -> 0.68f
            else -> 0.38f
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = shade)))
        return
    }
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
    val texture = remember(context) { mutableStateOf<Bitmap?>(null) }
    val textured = preferences.texture && preferences.wallpaperUri == null
    LaunchedEffect(textured, context) {
        if (textured && texture.value == null) {
            texture.value = withContext(Dispatchers.IO) {
                BitmapFactory.decodeResource(context.resources, R.drawable.texture_foam)
            }
        }
    }
    // La texture appartient à l'accueil ; elle s'efface derrière la liste et la recherche.
    val presence = animateFloatAsState(
        if (texture.value == null) 0f else if (quiet) 0.18f else 0.85f, label = "texture",
    )
    Box(Modifier.fillMaxSize().background(baseColor)) {
        if (textured) {
            texture.value?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = presence.value },
                    contentScale = ContentScale.Crop,
                )
            }
        }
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

    /** Bloquant : à appeler hors du fil principal. */
    fun load(context: Context, entry: LauncherEntry): Bitmap? = this[entry.key] ?: try {
        context.packageManager.getActivityIcon(ComponentName(entry.packageName, entry.activityName))
            .toBitmap(width = 96, height = 96)
            .also {
                it.prepareToDraw()
                this[entry.key] = it
            }
    } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
        null
    } catch (_: RuntimeException) {
        null
    }
}

/**
 * Version au trait d'une icône : la couche monochrome fournie par l'application (Android 13+),
 * sinon l'icône d'origine en niveaux de gris.
 */
private fun loadLineIcon(context: Context, entry: LauncherEntry): Bitmap? {
    val key = "line:${entry.key}"
    LauncherIconCache[key]?.let { return it }
    return try {
        val icon = context.packageManager.getActivityIcon(ComponentName(entry.packageName, entry.activityName))
        val size = 108
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val line = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (icon as? AdaptiveIconDrawable)?.monochrome?.mutate()
        } else {
            null
        }
        if (line != null) {
            // Les marges d'une icône adaptative sont rognées pour que le trait remplisse la case.
            val bleed = (size * 0.38f).toInt()
            line.setBounds(-bleed, -bleed, size + bleed, size + bleed)
            line.setTint(android.graphics.Color.WHITE)
            line.draw(canvas)
        } else {
            canvas.clipPath(Path().apply { addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW) })
            val grey = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
            }
            canvas.drawBitmap(icon.toBitmap(size, size), 0f, 0f, grey)
        }
        bitmap.also { LauncherIconCache[key] = it }
    } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
        null
    } catch (_: RuntimeException) {
        null
    }
}

/** Icône de l'accueil : petite, sans nom ni cadre. */
@Composable
internal fun HomeIcon(entry: LauncherEntry, preferences: LauncherPreferences) {
    if (!preferences.lineIcons) {
        LauncherIcon(entry, preferences.smithIcons, Modifier.size(36.dp))
        return
    }
    val context = LocalContext.current.applicationContext
    val bitmap = remember(entry.key) { mutableStateOf(LauncherIconCache["line:${entry.key}"]) }
    LaunchedEffect(entry.key) {
        if (bitmap.value == null) bitmap.value = withContext(Dispatchers.IO) { loadLineIcon(context, entry) }
    }
    val icon = bitmap.value
    if (icon != null) {
        Image(icon.asImageBitmap(), null, Modifier.size(32.dp))
    } else {
        Text(entry.label.take(1).uppercase(), color = Color.White)
    }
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
        bitmap.value = withContext(Dispatchers.IO) { LauncherIconCache.load(context, entry) }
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
