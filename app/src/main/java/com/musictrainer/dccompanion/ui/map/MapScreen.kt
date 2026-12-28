package com.musictrainer.dccompanion.ui.map

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.MapViewModel
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.components.Banner
import com.musictrainer.dccompanion.ui.theme.Brown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_ZOOM = 8f
private const val MAX_BITMAP_SIDE = 4096
private val MIME_TYPES = arrayOf("image/png", "image/jpeg", "image/webp")

/** Result of reading the chosen image: not yet known, readable, or inaccessible (deleted, moved, permission lost…). */
private sealed interface MapImage {
    data object Loading : MapImage
    data class Ready(val bitmap: Bitmap) : MapImage
    data object Unavailable : MapImage
}

@Composable
fun MapScreen(vm: MapViewModel) {
    val context = LocalContext.current
    val uriText: String? by vm.mapUri.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            keepAccess(context, picked, previous = uriText?.let { Uri.parse(it) })
            vm.onMapChosen(picked.toString())
        }
    }
    val choose = { picker.launch(MIME_TYPES) }

    val uri = uriText
    if (uri == null) {
        Column(
            Modifier.fillMaxSize().padding(24.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            Alignment.CenterHorizontally
        ) {
            Text("Aucune carte choisie", color = Brown, fontSize = 20.sp, textAlign = TextAlign.Center)
            BigButton("Choisir une carte", onClick = choose)
        }
        return
    }

    val image by produceMapImage(context, uri)
    when (val current = image) {
        MapImage.Loading -> Text("Chargement de la carte…", color = Brown, fontSize = 18.sp, modifier = Modifier.padding(16.dp))
        MapImage.Unavailable -> Column(Modifier.padding(16.dp)) {
            Banner("La carte n'est plus accessible.", "Choisir une autre carte", choose)
        }
        is MapImage.Ready -> Box(Modifier.fillMaxSize()) {
            ZoomableImage(current.bitmap, key = uri)
            BigButton("Changer de carte", Modifier.align(Alignment.BottomEnd).padding(12.dp), onClick = choose)
        }
    }
}

/** Zoom (pinch) and pan (drag); the image stays fitted in the available space at zoom 1. */
@Composable
private fun ZoomableImage(bitmap: Bitmap, key: Any) {
    var scale by remember(key) { mutableFloatStateOf(1f) }
    var offset by remember(key) { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    // Offsets are kept so the scaled view never leaves the container's bounds.
    fun clamp(o: Offset, s: Float): Offset {
        val maxX = size.width * (s - 1f) / 2f
        val maxY = size.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "Carte",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize().clipToBounds()
            .pointerInput(key) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
                    scale = newScale
                    offset = clamp(offset + pan, newScale)
                }
            }
            .graphicsLayer {
                size = IntSize(this.size.width.toInt(), this.size.height.toInt())
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }
    )
}

@Composable
private fun produceMapImage(context: Context, uriText: String) =
    produceState<MapImage>(MapImage.Loading, uriText) {
        value = MapImage.Loading
        value = withContext(Dispatchers.IO) { decode(context, Uri.parse(uriText)) }
    }

/** Decodes with sub-sampling so large images do not exhaust memory; any failure means "unavailable". */
private fun decode(context: Context, uri: Uri): MapImage = try {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_BITMAP_SIDE) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    if (bitmap != null) MapImage.Ready(bitmap) else MapImage.Unavailable
} catch (_: Exception) {
    MapImage.Unavailable
}

/** Keeps read access across restarts, and releases the previously chosen image's permission. */
private fun keepAccess(context: Context, picked: Uri, previous: Uri?) {
    val resolver = context.contentResolver
    try {
        resolver.takePersistableUriPermission(picked, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: SecurityException) {
        // The provider does not offer a persistable grant: the map will simply read as unavailable after a restart.
    }
    if (previous != null && previous != picked) {
        try {
            resolver.releasePersistableUriPermission(previous, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
        }
    }
}
