package com.ghostmode.launcher

import android.content.Context
import android.util.LruCache
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A launchable app as shown on the home screen and in the picker. */
data class AppInfo(val packageName: String, val label: String)

/** Accent colors a profile can take (ARGB). */
val AccentPalette: List<Long> = listOf(
    0xFF7C6AFFL, 0xFF2EC4B6L, 0xFFFF8A5BL, 0xFFF25F8DL, 0xFF4CC9F0L, 0xFF9CCC65L
)

fun launchApp(context: Context, packageName: String) {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName)
    val opened = intent != null && runCatching { context.startActivity(intent) }.isSuccess
    if (!opened) Toast.makeText(context, "Couldn't open this app", Toast.LENGTH_SHORT).show()
}

/** Decoded app icons, kept in memory so scrolling stays smooth. */
object IconCache {
    private val cache = LruCache<String, ImageBitmap>(256)

    fun peek(packageName: String): ImageBitmap? = cache.get(packageName)

    fun load(context: Context, packageName: String): ImageBitmap? {
        cache.get(packageName)?.let { return it }
        val bitmap = runCatching {
            context.packageManager.getApplicationIcon(packageName).toBitmap(144, 144).asImageBitmap()
        }.getOrNull() ?: return null
        cache.put(packageName, bitmap)
        return bitmap
    }
}

@Composable
fun AppIcon(packageName: String, label: String, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val icon by produceState(IconCache.peek(packageName), packageName) {
        value = withContext(Dispatchers.IO) { IconCache.load(context, packageName) }
    }
    val bitmap = icon

    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .background(Color.White.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap, contentDescription = label, modifier = Modifier.fillMaxSize())
        } else {
            Text(label.take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
        }
    }
}
