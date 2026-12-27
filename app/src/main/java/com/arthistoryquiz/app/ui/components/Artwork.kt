package com.arthistoryquiz.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arthistoryquiz.app.data.model.QuestionImage
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Decodes packaged artwork lazily off the main thread and keeps a byte-bounded memory cache.
 * Built-in images use `asset://artworks/...`; imported packages resolve inside filesDir/packages.
 */
object ArtworkLoader {
    private val cache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 10L).coerceIn(8L * 1024 * 1024, 24L * 1024 * 1024).toInt(),
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    suspend fun load(context: Context, bookId: String, src: String, maxEdge: Int = 1400): Bitmap? = withContext(Dispatchers.IO) {
        val key = "$bookId|$src|$maxEdge"
        cache.get(key)?.let { return@withContext it }
        val bitmap = runCatching {
            when {
                src.startsWith("asset://") -> decodeAsset(context, src.removePrefix("asset://"), maxEdge)
                src.startsWith("file://") -> File(src.removePrefix("file://")).takeIf { it.isFile }?.let { decodeFile(it, maxEdge) }
                src.startsWith("content://") -> context.contentResolver.openInputStream(android.net.Uri.parse(src))?.use { decodeStream(it, maxEdge) }
                else -> {
                    val file = File(context.filesDir, "packages/$bookId/$src")
                    if (file.isFile) decodeFile(file, maxEdge) else null
                }
            }
        }.getOrNull()
        if (bitmap != null) cache.put(key, bitmap)
        bitmap
    }

    private fun decodeAsset(context: Context, path: String, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
    }

    private fun decodeFile(file: File, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, options)
    }

    private fun decodeStream(stream: java.io.InputStream, maxEdge: Int): Bitmap? {
        val bytes = stream.readBytes()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private fun sampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= maxEdge && h / 2 >= maxEdge) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }
}

private data class ArtworkLoadState(val bitmap: ImageBitmap? = null, val failed: Boolean = false)

@Composable
fun ArtworkImage(
    bookId: String,
    image: QuestionImage,
    modifier: Modifier = Modifier,
    shape: Shape = ArtShapes.artwork,
    contentScale: ContentScale = ContentScale.Crop,
    onClick: (() -> Unit)? = null,
    onAspectRatio: ((Float) -> Unit)? = null,
) {
    val colors = ArtTheme.colors
    val context = LocalContext.current
    val state by produceState(initialValue = ArtworkLoadState(), key1 = bookId, key2 = image.src) {
        val bmp = ArtworkLoader.load(context, bookId, image.src)
        value = ArtworkLoadState(bmp?.asImageBitmap(), bmp == null)
    }
    val alpha by animateFloatAsState(
        targetValue = if (state.bitmap != null) 1f else 0f,
        animationSpec = tween(320),
        label = "artworkFade",
    )
    LaunchedEffect(state.bitmap) {
        state.bitmap?.let { bitmap ->
            if (bitmap.width > 0 && bitmap.height > 0) {
                onAspectRatio?.invoke(bitmap.width.toFloat() / bitmap.height.toFloat())
            }
        }
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.fillQuaternary)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Image,
                        onClick = onClick,
                    )
                } else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (state.bitmap == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = null,
                    tint = colors.accent.copy(alpha = 0.55f),
                    modifier = Modifier.size(38.dp),
                )
                if (state.failed) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "配图待补充",
                        style = ArtType.Caption1Medium,
                        color = colors.labelSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            Image(
                bitmap = state.bitmap!!,
                contentDescription = image.alt.ifBlank { image.caption },
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha },
            )
        }
        if (onClick != null && state.bitmap != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(32.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = "查看大图", tint = Color.White, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
fun ArtworkLightbox(
    bookId: String,
    image: QuestionImage,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 4.5f)
        scale = newScale
        offset = if (newScale > 1.001f) {
            val maxX = boxSize.width * (newScale - 1f) / 2f
            val maxY = boxSize.height * (newScale - 1f) / 2f
            Offset(
                x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
            )
        } else {
            Offset.Zero
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF2000000))
                .systemBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = image.alt.ifBlank { "作品大图" },
                        style = ArtType.Headline,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("双指缩放 · 双击复位", style = ArtType.Caption1, color = Color.White.copy(alpha = 0.6f))
                }
                ArtIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭大图",
                    onClick = onDismiss,
                    style = ArtButtonStyle.GLASS,
                    size = 42.dp,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 78.dp, bottom = 132.dp, start = 12.dp, end = 12.dp)
                    .onSizeChanged { boxSize = it }
                    .transformable(state = transformState)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.01f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.2f
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                ArtworkImage(
                    bookId = bookId,
                    image = image,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                    shape = RectangleShape,
                    contentScale = ContentScale.Fit,
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
            ) {
                if (image.caption.isNotBlank()) {
                    Text(image.caption, style = ArtType.Subheadline, color = Color.White.copy(alpha = 0.92f))
                }
                if (image.credit.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(image.credit, style = ArtType.Caption1, color = Color.White.copy(alpha = 0.6f))
                }
            }
        }
    }
}
