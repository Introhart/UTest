package hart.mart.utest.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hart.mart.utest.data.network.TileSource
import hart.mart.utest.domain.City
import hart.mart.utest.ui.theme.Purple
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
internal fun TileLayer(
    tiles: List<TilePosition>,
    source: TileSource,
    attempt: Int,
    onFailure: (Tile, Boolean) -> Unit,
) {
    for ((tile, left, top, size) in tiles) key(tile) {
        var image by remember { mutableStateOf<ImageBitmap?>(null) }
        DisposableEffect(Unit) { onDispose { onFailure(tile, false) } }
        LaunchedEffect(attempt) {
            if (image != null) return@LaunchedEffect
            // Avoid fetching tiles that only flash past during a pan.
            delay(90)
            image = source.load(tile.z, tile.x, tile.y)?.asImageBitmap()
            onFailure(tile, image == null)
        }
        image?.let { bitmap ->
            Canvas(
                Modifier.offset { IntOffset((left * density).roundToInt(), (top * density).roundToInt()) }
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(size.dp)
            ) {
                // Overlap one physical pixel to avoid seams from fractional zoom.
                val side = this.size.width.roundToInt() + 1
                drawImage(bitmap, dstSize = IntSize(side, side))
            }
        }
    }
}

private data class Pin(val city: City, val x: Double, val y: Double)

private fun pins(
    camera: Camera, width: Double, height: Double, topInset: Double, cities: List<City>, selected: City?,
): List<Pin> {
    val visible = mutableListOf<Pin>()
    fun add(city: City) {
        val point = camera.offset(city.latitude ?: return, city.longitude ?: return)
        val x = width / 2 + point.x
        val y = height / 2 + point.y
        val margin = (city.name.length * 3.5 + 10).coerceAtMost(60.0)
        if (x !in margin..(width - margin) || y !in (40.0 + topInset)..height) return
        if (x < 190 && y > height - 23) return
        if (x > width - 80 && abs(y - height / 2 - 16) < 70) return
        if (visible.any { abs(it.x - x) < 130 && abs(it.y - y) < 118 }) return
        visible.add(Pin(city, x, y))
    }
    selected?.let { add(it) }
    for (city in cities) if (city.id != selected?.id) add(city)
    return visible
}

@Composable
internal fun MarkerLayer(
    camera: Camera,
    width: Double,
    height: Double,
    topInset: Double,
    cities: List<City>,
    selected: City?,
    onSelect: (City) -> Unit,
) {
    val pins = remember(camera, width, height, topInset, cities, selected) {
        pins(camera, width, height, topInset, cities, selected)
    }
    for ((city, x, y) in pins) key(city.id) {
        val color = if (selected?.id == city.id) Purple else Color(0xFF4A4557)
        Column(
            modifier = Modifier.layout { measurable, constraints ->
                val child = measurable.measure(constraints)
                layout(child.width, child.height) {
                    child.place((x * density).roundToInt() - child.width / 2, (y * density).roundToInt() - child.height)
                }
            }.clickable { onSelect(city) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val shape = RoundedCornerShape(50)
            Box(
                Modifier.widthIn(max = 120.dp).height(32.dp).shadow(3.dp, shape)
                    .background(color, shape).border(1.dp, Color.White, shape).padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(city.name, color = Color.White, fontWeight = FontWeight.Medium,
                    fontSize = 12.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Canvas(Modifier.size(12.dp, 6.dp)) {
                val triangle = Path().apply {
                    moveTo(0f, -2.dp.toPx())
                    lineTo(size.width / 2, size.height - 1.dp.toPx())
                    lineTo(size.width, -2.dp.toPx())
                }
                drawPath(triangle, Color.White, style = Stroke(2.dp.toPx()))
                drawPath(triangle, color)
                drawLine(color, Offset(0f, -2.dp.toPx()), Offset(size.width, -2.dp.toPx()), 2.dp.toPx())
            }
        }
    }
}
