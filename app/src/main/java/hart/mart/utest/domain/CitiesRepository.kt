package hart.mart.utest.domain

internal interface CitiesRepository {
    suspend fun getPage(query: String, page: Int): PageResult
}

internal sealed interface PageResult

internal enum class LoadError : PageResult, MapResult { OFFLINE, REQUEST }

internal data class CityPage(
    val items: List<City>,
    val page: Int,
    val limit: Int,
    val total: Int,
) : PageResult {
    val isLast: Boolean get() = items.isEmpty() || page.toLong() * limit >= total
}
