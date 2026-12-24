package hart.mart.utest.data

import hart.mart.utest.data.network.CitiesApi
import hart.mart.utest.domain.CitiesRepository
import hart.mart.utest.domain.CityPage
import hart.mart.utest.domain.LoadError
import hart.mart.utest.domain.MapArea
import hart.mart.utest.domain.MapCities
import hart.mart.utest.domain.MapRepository
import hart.mart.utest.domain.MapResult
import hart.mart.utest.domain.PageResult
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.plugins.ResponseException
import io.ktor.serialization.ContentConvertException
import java.io.IOException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

internal class RemoteCitiesRepository(private val api: CitiesApi) :
    CitiesRepository, MapRepository {
    override suspend fun getPage(query: String, page: Int): PageResult {
        val response = request({ return it }) { api.getCities(page, query) }
        return CityPage(
            items = response.items.map { it.toCity() },
            page = response.page,
            limit = response.limit,
            total = response.total,
        )
    }

    override suspend fun citiesIn(area: MapArea): MapResult {
        val response = request({ return it }) { api.getMapCities(area) }
        return withContext(Dispatchers.Default) {
            val cities = response.items.asSequence()
                .filter { it.lat != null && it.lat in -85.05112878..85.05112878 }
                .filter { it.lon != null && it.lon in -180.0..180.0 }
                .distinctBy { it.id }
                .sortedByDescending { it.pop }
                .map { it.toCity() }
                .toList()
            MapCities(cities)
        }
    }

    private inline fun <T> request(onError: (LoadError) -> Nothing, block: () -> T): T =
        try {
            block()
        } catch (_: UnknownHostException) {
            onError(LoadError.OFFLINE)
        } catch (_: NoRouteToHostException) {
            onError(LoadError.OFFLINE)
        } catch (_: IOException) {
            onError(LoadError.REQUEST)
        } catch (_: ResponseException) {
            onError(LoadError.REQUEST)
        } catch (_: ContentConvertException) {
            onError(LoadError.REQUEST)
        } catch (_: SerializationException) {
            onError(LoadError.REQUEST)
        } catch (_: NoTransformationFoundException) {
            onError(LoadError.REQUEST)
        }
}
