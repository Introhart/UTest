package hart.mart.utest.data.network

import kotlinx.serialization.Serializable

@Serializable
internal data class CitiesPageDto(
    val items: List<CityDto>,
    val page: Int,
    val limit: Int,
    val total: Int,
)

@Serializable
internal data class CityDto(
    val id: Long,
    val name: String,
    val country: String,
    val lat: Double? = null,
    val lon: Double? = null,
    val pop: Long? = null,
)

@Serializable
internal data class MapCitiesDto(val count: Int, val items: List<CityDto>)
