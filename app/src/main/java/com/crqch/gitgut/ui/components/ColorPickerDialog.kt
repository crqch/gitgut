package com.crqch.gitgut.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.crqch.gitgut.config.argbToHex
import com.crqch.gitgut.config.normalizeHexColor
import com.crqch.gitgut.config.parseHexColor

/**
 * Material 3 color picker: saturation/value pad, hue bar, hex field and quick swatches.
 * Colors are opaque sRGB `#RRGGBB`; background opacity is a separate widget setting.
 */
@Composable
fun ColorPickerDialog(
    title: String,
    initialHex: String,
    palette: List<String>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val initialArgb = parseHexColor(initialHex)
    val initialHsv = remember(initialArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialArgb, it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexText by remember { mutableStateOf(argbToHex(initialArgb)) }

    fun currentArgb(): Int = android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value))

    fun syncHexFromHsv() {
        hexText = argbToHex(currentArgb())
    }

    val normalized = normalizeHexColor(hexText)
    val currentColor = Color(if (normalized != null) parseHexColor(normalized) else currentArgb())

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(currentColor)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = normalized ?: "Enter a 6-digit hex color",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                var padSize by remember { mutableStateOf(IntSize.Zero) }
                fun updatePad(position: Offset) {
                    if (padSize.width <= 0 || padSize.height <= 0) return
                    saturation = (position.x / padSize.width).coerceIn(0f, 1f)
                    value = 1f - (position.y / padSize.height).coerceIn(0f, 1f)
                    syncHexFromHsv()
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .onSizeChanged { padSize = it }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                updatePad(down.position)
                                drag(down.id) { change ->
                                    updatePad(change.position)
                                    change.consume()
                                }
                            }
                        },
                ) {
                    val pureHue = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                    drawRect(Brush.horizontalGradient(listOf(Color.White, pureHue)))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val cx = saturation * size.width
                    val cy = (1f - value) * size.height
                    drawCircle(Color.Black.copy(alpha = 0.35f), radius = 11.dp.toPx(), center = Offset(cx, cy), style = Stroke(4.dp.toPx()))
                    drawCircle(Color.White, radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(3.dp.toPx()))
                }

                Spacer(Modifier.height(14.dp))

                var hueWidth by remember { mutableStateOf(0) }
                fun updateHue(x: Float) {
                    if (hueWidth <= 0) return
                    hue = (x / hueWidth).coerceIn(0f, 1f) * 360f
                    syncHexFromHsv()
                }
                val hueColors = remember {
                    listOf(
                        Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00),
                        Color(0xFF00FFFF), Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000),
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .onSizeChanged { hueWidth = it.width }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                updateHue(down.position.x)
                                drag(down.id) { change ->
                                    updateHue(change.position.x)
                                    change.consume()
                                }
                            }
                        },
                ) {
                    drawRect(Brush.horizontalGradient(hueColors))
                    val cx = (hue / 360f) * size.width
                    drawCircle(Color.Black.copy(alpha = 0.4f), radius = 11.dp.toPx(), center = Offset(cx, size.height / 2f), style = Stroke(4.dp.toPx()))
                    drawCircle(Color.White, radius = 9.dp.toPx(), center = Offset(cx, size.height / 2f), style = Stroke(3.dp.toPx()))
                }

                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = hexText,
                    onValueChange = { raw ->
                        val filtered = raw.uppercase().filter { it in "#0123456789ABCDEF" }.take(7)
                        hexText = filtered
                        val parsed = normalizeHexColor(filtered)
                        if (parsed != null) {
                            val hsv = FloatArray(3).also {
                                android.graphics.Color.colorToHSV(parseHexColor(parsed), it)
                            }
                            hue = hsv[0]
                            saturation = hsv[1]
                            value = hsv[2]
                        }
                    },
                    label = { Text("Hex color") },
                    singleLine = true,
                    isError = normalized == null,
                    supportingText = { if (normalized == null) Text("Use #RRGGBB") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (palette.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("From this theme", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        palette.map { it }.distinct().forEach { hex ->
                            val swatch = Color(parseHexColor(hex))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    .clickable {
                                        val hsv = FloatArray(3).also {
                                            android.graphics.Color.colorToHSV(parseHexColor(hex), it)
                                        }
                                        hue = hsv[0]
                                        saturation = hsv[1]
                                        value = hsv[2]
                                        hexText = argbToHex(parseHexColor(hex))
                                    },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { normalized?.let(onSelect) },
                        enabled = normalized != null,
                    ) { Text("Apply") }
                }
            }
        }
    }
}
