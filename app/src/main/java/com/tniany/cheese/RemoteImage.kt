package com.tniany.cheese

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private val remoteImageCache = object : LruCache<String, ImageBitmap>(40) {}

@Composable
fun RemoteImage(
    url: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    if (url.isBlank()) {
        Box(modifier = modifier)
        return
    }
    val cached = remoteImageCache.get(url)
    val bitmap by produceState<ImageBitmap?>(initialValue = cached, key1 = url) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 10000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android) CheeseWorkshop")
                    setRequestProperty("Accept", "image/*")
                }
                val bm = try {
                    conn.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
                } finally {
                    conn.disconnect()
                }
                bm?.asImageBitmap()
            }.getOrNull()?.also { remoteImageCache.put(url, it) }
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = null,
            modifier = modifier,
            contentScale = contentScale,
        )
    } else {
        Box(modifier = modifier.background(androidx.compose.ui.graphics.Color.Transparent))
    }
}
