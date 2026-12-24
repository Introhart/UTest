package hart.mart.utest.ui.map

import hart.mart.utest.domain.MapArea
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan

private const val EARTH_RADIUS = 6_371_000.0
private const val MAX_LAT = 85.05112878
internal const val MIN_ZOOM = 9.0
internal const val MAX_ZOOM = 18.0

internal data class Tile(val z: Int, val x: Int, val y: Int)
internal data class Point(val x: Double, val y: Double)
internal data class TilePosition(val tile: Tile, val left: Double, val top: Double, val size: Double)

// Normalized Web Mercator, with the antimeridian at x = 0 and x = 1.
private fun project(lat: Double, lon: Double) = Point(
    (lon + 180) / 360,
    (1 - asinh(tan(Math.toRadians(lat.coerceIn(-MAX_LAT, MAX_LAT)))) / PI) / 2,
)

private fun latitudeAt(y: Double) = Math.toDegrees(atan(sinh(PI * (1 - 2 * y.coerceIn(0.0, 1.0)))))

internal data class Camera(
    val latitude: Double = 55.75,
    val longitude: Double = 37.61,
    val zoom: Double = 10.0,
) {
    private val center = project(latitude, longitude)
    private val world = 256.0 * 2.0.pow(zoom)

    // Pan and focal point are in dp relative to the viewport center.
    fun transform(dx: Double, dy: Double, scale: Double, focusX: Double = 0.0, focusY: Double = 0.0): Camera {
        val nextZoom = (zoom + log2(scale)).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val ratio = 2.0.pow(zoom - nextZoom)
        val x = center.x + (focusX - (focusX + dx) * ratio) / world
        val y = center.y + (focusY - (focusY + dy) * ratio) / world
        return Camera(latitudeAt(y), (x - floor(x)) * 360 - 180, nextZoom)
    }

    fun offset(lat: Double, lon: Double): Point {
        val point = project(lat, lon)
        val dx = point.x - center.x
        return Point((dx - round(dx)) * world, (point.y - center.y) * world)
    }

    fun area(width: Double, height: Double): MapArea {
        val lat = Math.toRadians(latitude)
        val halfLng = PI * width / world
        // Left and right corners are equidistant at each latitude.
        val radius = listOf(-1, 1).maxOf { sign ->
            val corner = Math.toRadians(latitudeAt(center.y + sign * height / (2 * world)))
            val a = sin((corner - lat) / 2).pow(2) + cos(lat) * cos(corner) * sin(halfLng / 2).pow(2)
            2 * EARTH_RADIUS * kotlin.math.asin(sqrt(a.coerceIn(0.0, 1.0)))
        }
        return MapArea(latitude, longitude, ceil(radius).toInt().coerceAtLeast(1))
    }

    fun visibleTiles(width: Double, height: Double, bottomInset: Double = 0.0): List<TilePosition> = buildList {
        val z = zoom.toInt()
        val count = 1 shl z
        val size = world / count
        val left = center.x * count - width / (2 * size)
        val top = center.y * count - height / (2 * size)
        for (x in floor(left).toInt() until ceil(left + width / size).toInt()) {
            for (y in floor(top).toInt() until ceil(top + (height + bottomInset) / size).toInt()) {
                if (y !in 0 until count) continue
                add(TilePosition(Tile(z, x.mod(count), y), (x - left) * size, (y - top) * size, size))
            }
        }
    }
}
