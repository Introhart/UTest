package hart.mart.utest.data

import hart.mart.utest.data.network.CitiesApi
import hart.mart.utest.domain.CitiesRepository
import hart.mart.utest.domain.CityPage

internal class RemoteCitiesRepository(private val api: CitiesApi) : CitiesRepository {
    override suspend fun getPage(query: String, page: Int): CityPage {
        val response = api.getCities(page, query)
        return CityPage(
            items = response.items.map { it.toCity() },
            page = response.page,
            limit = response.limit,
            total = response.total,
        )
    }
}
