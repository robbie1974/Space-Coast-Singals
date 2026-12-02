package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.model.AvatarPreset
import java.io.ByteArrayOutputStream
import kotlin.math.max

fun encodeUriToCompressedBase64(context: Context, uri: Uri): String? {
    return try {
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null

        val maxDim = 480f
        val scale = max(rawBitmap.width, rawBitmap.height).let { largest ->
            if (largest > maxDim) maxDim / largest else 1f
        }
        val targetWidth = (rawBitmap.width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (rawBitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(rawBitmap, targetWidth, targetHeight, true)
        } else {
            rawBitmap
        }

        val out = ByteArrayOutputStream()
        var quality = 78
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        while (out.size() > 95_000 && quality > 35) {
            out.reset()
            quality -= 12
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}

@Composable
fun ProfilePortraitImage(
    photoBase64: String?,
    avatarPresetKey: String?,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val decodedBitmap = remember(photoBase64) {
        if (!photoBase64.isNullOrBlank()) {
            try {
                val bytes = Base64.decode(photoBase64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }

    Box(modifier = modifier) {
        if (decodedBitmap != null) {
            Image(
                bitmap = decodedBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val preset = AvatarPreset.fromKey(avatarPresetKey)
            Image(
                painter = painterResource(id = preset.drawableRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
