package hart.mart.utest.domain

internal data class City(
    val id: Long,
    val name: String,
    val country: String,
    val population: Long?,
    val latitude: Double?,
    val longitude: Double?,
)
