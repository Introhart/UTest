package hart.mart.utest.domain

internal interface CitiesRepository {
    suspend fun getPage(query: String, page: Int): CityPage
}

internal data class CityPage(
    val items: List<City>,
    val page: Int,
    val limit: Int,
    val total: Int,
)
