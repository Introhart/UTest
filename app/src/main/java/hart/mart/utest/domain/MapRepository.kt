package hart.mart.utest.domain

internal data class MapArea(val latitude: Double, val longitude: Double, val radiusMeters: Int)

internal fun interface MapRepository {
    suspend fun citiesIn(area: MapArea): MapResult
}

internal sealed interface MapResult
internal data class MapCities(val items: List<City>) : MapResult
