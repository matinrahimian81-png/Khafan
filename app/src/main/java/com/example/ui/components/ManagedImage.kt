package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.SupabaseStorage

/**
 * Displays a remote Supabase Storage image when [imageUrl] is a valid HTTP(S) URL,
 * falling back cleanly to the bundled [fallbackRes] drawable offline or when unset.
 */
@Composable
fun ManagedImage(
    imageUrl: String?,
    @DrawableRes fallbackRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val validUrl = remember(imageUrl) {
        if (SupabaseStorage.isValidImageUrl(imageUrl)) imageUrl?.trim() else null
    }
    if (validUrl != null) {
        val context = LocalContext.current
        val request = remember(context, validUrl) {
            ImageRequest.Builder(context)
                .data(validUrl)
                .crossfade(true)
                .build()
        }
        val fallbackPainter = painterResource(id = fallbackRes)
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            placeholder = fallbackPainter,
            error = fallbackPainter,
            fallback = fallbackPainter,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    }
}
