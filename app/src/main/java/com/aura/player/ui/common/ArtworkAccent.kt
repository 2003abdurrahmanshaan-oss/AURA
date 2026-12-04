package com.aura.player.ui.common

import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A readable accent colour taken from the artwork (null while loading, when disabled, or if there is no artwork). */
@Composable
fun rememberArtworkAccent(artworkUri: String?, enabled: Boolean): Color? {
    val context = LocalContext.current
    var accent by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(artworkUri, enabled) {
        if (!enabled || artworkUri.isNullOrEmpty()) { accent = null; return@LaunchedEffect }
        val request = ImageRequest.Builder(context).data(artworkUri).allowHardware(false).size(160).build()
        val bitmap = ((context.imageLoader.execute(request) as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
        accent = bitmap?.let { bmp ->
            withContext(Dispatchers.Default) {
                val p = Palette.from(bmp).generate()
                val swatch = p.vibrantSwatch ?: p.lightVibrantSwatch ?: p.mutedSwatch ?: p.dominantSwatch
                swatch?.let { Color(it.rgb) }?.let { c -> if (c.luminance() < 0.3f) lerp(c, Color.White, 0.45f) else c }
            }
        }
    }
    return accent
}
