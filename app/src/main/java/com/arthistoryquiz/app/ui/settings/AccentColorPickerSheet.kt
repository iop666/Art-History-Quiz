package com.arthistoryquiz.app.ui.settings

import android.graphics.Color as AndroidColor
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.ui.components.ArtBottomSheet
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtTextField
import com.arthistoryquiz.app.ui.components.SheetHeader
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AccentColorPickerSheet(
    initialHex: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val colors = ArtTheme.colors
    val initialRgb = initialHex and 0xFFFFFF
    val initialHsv = remember(initialRgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(0xFF000000.toInt() or initialRgb, it) }
    }
    var hue by remember(initialRgb) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(initialRgb) { mutableFloatStateOf(initialHsv[1]) }
    var brightness by remember(initialRgb) { mutableFloatStateOf(initialHsv[2]) }
    val selectedArgb = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, brightness))
    val selectedColor = Color(selectedArgb)
    val originalColor = Color(0xFF000000L or initialRgb.toLong())
    var hexInput by remember(initialRgb) { mutableStateOf(String.format(Locale.ROOT, "%06X", initialRgb)) }

    LaunchedEffect(selectedArgb) {
        hexInput = String.format(Locale.ROOT, "%06X", selectedArgb and 0xFFFFFF)
    }

    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val panelScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.975f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 360f),
        label = "accentPickerScale",
    )
    val panelAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 520f),
        label = "accentPickerAlpha",
    )

    ArtBottomSheet(onDismissRequest = onDismiss, scrollable = true) {
        Column(
            modifier = Modifier.graphicsLayer {
                scaleX = panelScale
                scaleY = panelScale
                alpha = panelAlpha
            },
        ) {
            SheetHeader(
                title = "自定义强调色",
                subtitle = "拖动色域和色相滑条，或输入 6 位 HEX 色值",
            )
            ColorField(
                hue = hue,
                saturation = saturation,
                brightness = brightness,
                onSaturationBrightnessChange = { newSaturation, newBrightness ->
                    saturation = newSaturation
                    brightness = newBrightness
                },
            )
            Spacer(Modifier.height(14.dp))
            HueSlider(hue = hue, onHueChange = { hue = it })
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.width(92.dp)) {
                    Text("当前 / 新颜色", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, colors.separator, RoundedCornerShape(14.dp)),
                    ) {
                        Box(modifier = Modifier.weight(1f).fillMaxSize().background(originalColor))
                        Box(modifier = Modifier.weight(1f).fillMaxSize().background(selectedColor))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("HEX", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                    Spacer(Modifier.height(6.dp))
                    ArtTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
                                .take(6)
                                .uppercase(Locale.ROOT)
                            hexInput = cleaned
                            if (cleaned.length == 6) {
                                val rgb = cleaned.toIntOrNull(16)
                                if (rgb != null) {
                                    val hsv = FloatArray(3)
                                    AndroidColor.colorToHSV(0xFF000000.toInt() or rgb, hsv)
                                    hue = hsv[0]
                                    saturation = hsv[1]
                                    brightness = hsv[2]
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "RRGGBB",
                        singleLine = true,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ArtButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    style = ArtButtonStyle.GLASS,
                    size = ButtonSize.LARGE,
                )
                ArtButton(
                    text = "使用此颜色",
                    onClick = { onConfirm(selectedArgb and 0xFFFFFF) },
                    modifier = Modifier.weight(1f),
                    style = ArtButtonStyle.PRIMARY,
                    size = ButtonSize.LARGE,
                )
            }
        }
    }
}

@Composable
private fun ColorField(
    hue: Float,
    saturation: Float,
    brightness: Float,
    onSaturationBrightnessChange: (Float, Float) -> Unit,
) {
    val density = LocalDensity.current
    val thumbRadius = with(density) { 12.dp.toPx() }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(238.dp)) {
        val fieldWidth = with(density) { maxWidth.toPx() }
        val fieldHeight = with(density) { maxHeight.toPx() }
        fun update(positionX: Float, positionY: Float) {
            val newSaturation = (positionX / fieldWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val newBrightness = (1f - positionY / fieldHeight.coerceAtLeast(1f)).coerceIn(0f, 1f)
            onSaturationBrightnessChange(newSaturation, newBrightness)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, ArtTheme.colors.separator, RoundedCornerShape(24.dp))
                .pointerInput(fieldWidth, fieldHeight) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        update(down.position.x, down.position.y)
                        down.consume()
                        drag(down.id) { change ->
                            update(change.position.x, change.position.y)
                            change.consume()
                        }
                    }
                },
        ) {
            val pureHue = remember(hue) { Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f))) }
            val horizontalBrush = remember(pureHue) {
                Brush.horizontalGradient(listOf(Color.White, pureHue))
            }
            val verticalBrush = remember { Brush.verticalGradient(listOf(Color.Transparent, Color.Black)) }
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(brush = horizontalBrush)
                drawRect(brush = verticalBrush)
            }
            val thumbX = saturation * fieldWidth - thumbRadius
            val thumbY = (1f - brightness) * fieldHeight - thumbRadius
            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbX.roundToInt(), thumbY.roundToInt()) }
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color.Black.copy(alpha = 0.24f), CircleShape)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, brightness)))),
            )
        }
    }
}

@Composable
private fun HueSlider(
    hue: Float,
    onHueChange: (Float) -> Unit,
) {
    var trackWidth by remember { mutableIntStateOf(1) }
    val density = LocalDensity.current
    val thumbSize = 28.dp
    val thumbRadius = with(density) { thumbSize.toPx() / 2f }
    val rainbow = remember {
        Brush.horizontalGradient(
            listOf(
                Color.Red,
                Color.Yellow,
                Color.Green,
                Color.Cyan,
                Color.Blue,
                Color.Magenta,
                Color.Red,
            ),
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .onSizeChanged { trackWidth = it.width.coerceAtLeast(1) },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .align(Alignment.Center)
                .clip(ArtShapes.pill)
                .background(rainbow)
                .border(1.dp, ArtTheme.colors.separator, ArtShapes.pill),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(trackWidth) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        onHueChange((down.position.x / trackWidth).coerceIn(0f, 1f) * 360f)
                        down.consume()
                        drag(down.id) { change ->
                            onHueChange((change.position.x / trackWidth).coerceIn(0f, 1f) * 360f)
                            change.consume()
                        }
                    }
                },
        )
        Box(
            modifier = Modifier
                .offset { IntOffset((hue / 360f * trackWidth - thumbRadius).roundToInt(), 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f))))
                .border(3.dp, Color.White, CircleShape)
                .border(1.dp, Color.Black.copy(alpha = 0.2f), CircleShape),
        )
    }
}
