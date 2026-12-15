@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package space.zenithw.app

import android.content.ContentResolver
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

internal object ImageResize {
    const val MAX_PIXELS = 16_000_000L
    fun dimensions(width: Int, height: Int, requestedWidth: String, requestedHeight: String, lock: Boolean): Pair<Int, Int> {
        require(width > 0 && height > 0)
        fun parse(value: String): Int? = if (value.isBlank()) null else requireNotNull(value.toIntOrNull()).also { require(it in 1..8192) }
        val w = parse(requestedWidth)
        val h = parse(requestedHeight)
        val dimensions = when {
            lock && w != null -> w to (height.toDouble() * w / width).roundToInt().coerceAtLeast(1)
            lock && h != null -> (width.toDouble() * h / height).roundToInt().coerceAtLeast(1) to h
            else -> (w ?: width) to (h ?: height)
        }
        require(dimensions.first in 1..8192 && dimensions.second in 1..8192 &&
            dimensions.first.toLong() * dimensions.second <= MAX_PIXELS)
        return dimensions
    }

    @Suppress("DEPRECATION")
    suspend fun export(resolver: ContentResolver, source: Uri, destination: Uri, w: String, h: String,
                       lock: Boolean, format: String, quality: Int) = withContext(Dispatchers.IO) {
        require(source.scheme == "content" && destination.scheme == "content" && source != destination)
        val original = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, source)) { decoder, info, _ ->
                val (width, height) = dimensions(info.size.width, info.size.height, w, h, lock)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize(width, height)
            }
        } else {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, options) }
            val (width, height) = dimensions(options.outWidth, options.outHeight, w, h, lock)
            var samples = 1
            while ((options.outWidth.toLong() / samples) * (options.outHeight.toLong() / samples) > MAX_PIXELS) samples *= 2
            val bitmap = resolver.openInputStream(source)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = samples })
            } ?: error("image_decode")
            try { Bitmap.createScaledBitmap(bitmap, width, height, true) }
            finally {
                if (bitmap.width != width || bitmap.height != height) bitmap.recycle()
            }
        }
        try {
            coroutineContext.ensureActive()
            val encoding = when (format) {
                "png" -> Bitmap.CompressFormat.PNG
                "webp" -> if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                else -> Bitmap.CompressFormat.JPEG
            }
            resolver.openOutputStream(destination, "wt")?.use {
                check(original.compress(encoding, quality.coerceIn(1, 100), it))
            } ?: error("image_output")
        } finally { original.recycle() }
    }
}

@Composable
internal fun ImageConverterSheet(onDismiss: () -> Unit) {
    val texts = LocalAppContext.current
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf<Uri?>(null) }
    var name by remember { mutableStateOf("") }
    var width by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var format by remember { mutableStateOf("png") }
    var quality by remember { mutableFloatStateOf(90f) }
    var lock by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Int?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            source = uri
            result = null
            name = runCatching {
                resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0).orEmpty() else "" }.orEmpty()
            }.getOrDefault("")
        }
    }
    val destination = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { selection ->
        val uri = selection.data?.data?.takeIf { selection.resultCode == android.app.Activity.RESULT_OK }
        val selected = source
        if (uri != null && selected != null) {
            busy = true
            result = null
            scope.launch {
                try {
                    ImageResize.export(resolver, selected, uri, width, height, lock, format, quality.roundToInt())
                    result = R.string.feature_done
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    result = R.string.image_tool_error
                } finally { busy = false }
            }
        }
    }
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetGesturesEnabled = !busy,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Panel, contentColor = Silver) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(texts.getString(R.string.image_tool_title), style = MaterialTheme.typography.headlineSmall)
            OutlinedButton(onClick = { picker.launch(arrayOf("image/*")) }, enabled = !busy) {
                Text(texts.getString(R.string.feature_import_file))
            }
            if (name.isNotBlank()) Text(name, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(width, { width = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f),
                    enabled = !busy, label = { Text(texts.getString(R.string.image_width)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(height, { height = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f),
                    enabled = !busy && (!lock || width.isBlank()), label = { Text(texts.getString(R.string.image_height)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            OptionSwitch(texts.getString(R.string.image_aspect), value = lock) { if (!busy) lock = it }
            if (!busy) OptionPicker(texts.getString(R.string.file_format),
                listOf("png" to "PNG", "jpg" to "JPEG", "webp" to "WebP"), format) { format = it }
            if (format != "png") {
                Text(texts.getString(R.string.quality) + " · " + quality.roundToInt())
                Slider(quality, { quality = it }, enabled = !busy, valueRange = 1f..100f)
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            result?.let { Text(texts.getString(it), color = if (it == R.string.image_tool_error) MaterialTheme.colorScheme.error else Silver) }
            Button(onClick = {
                val mime = when (format) { "jpg" -> "image/jpeg"; else -> "image/$format" }
                destination.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(mime).putExtra(Intent.EXTRA_TITLE, "ZenithW-image.$format"))
            }, enabled = source != null && !busy) {
                Text(texts.getString(R.string.feature_export))
            }
        }
    }
}
