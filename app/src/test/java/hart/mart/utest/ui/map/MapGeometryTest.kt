package hart.mart.utest.ui.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapGeometryTest {
    @Test
    fun moscowRadiusCoversFarthestCornerAndShrinksOnZoom() {
        val camera = Camera()
        val area = camera.area(360.0, 656.0)
        assertEquals(55.75, area.latitude, 0.000001)
        assertEquals(37.61, area.longitude, 0.000001)
        assertTrue(area.radiusMeters in 32100..32400)
        val zoomed = camera.transform(0.0, 0.0, 2.0)
        assertTrue(zoomed.area(360.0, 656.0).radiusMeters in 16000..16200)
    }

    @Test
    fun keepsPinUnderMovingFingers() {
        val camera = Camera()
        val focus = camera.offset(55.9, 37.4)
        val moved = camera.transform(10.0, -20.0, 1.5, focus.x, focus.y)
        val pin = moved.offset(55.9, 37.4)
        assertEquals(focus.x + 10.0, pin.x, 0.001)
        assertEquals(focus.y - 20.0, pin.y, 0.001)
    }

    @Test
    fun wrapsAcrossDateLineAndClampsZoom() {
        val camera = Camera(0.0, 179.999, MIN_ZOOM).transform(-50.0, 0.0, 0.5)
        assertTrue(camera.longitude in -180.0..-179.0)
        assertEquals(MIN_ZOOM, camera.zoom, 0.0)
        val tiles = camera.visibleTiles(360.0, 640.0).map { it.tile }
        assertTrue(tiles.all { it.x in 0..511 && it.y in 0..511 })
        assertTrue(tiles.any { it.x == 511 } && tiles.any { it.x == 0 })
    }
}
