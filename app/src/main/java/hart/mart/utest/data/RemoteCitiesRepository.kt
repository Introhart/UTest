package hart.mart.utest.data

import hart.mart.utest.data.network.CitiesApi
import hart.mart.utest.domain.CitiesRepository
import hart.mart.utest.domain.CityPage
import hart.mart.utest.domain.LoadError
import hart.mart.utest.domain.PageResult
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.plugins.ResponseException
import io.ktor.serialization.ContentConvertException
import java.io.IOException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import kotlinx.serialization.SerializationException

internal class RemoteCitiesRepository(private val api: CitiesApi) : CitiesRepository {
    override suspend fun getPage(query: String, page: Int): PageResult {
        val response = try {
            api.getCities(page, query)
        } catch (_: UnknownHostException) {
            return LoadError.OFFLINE
        } catch (_: NoRouteToHostException) {
            return LoadError.OFFLINE
        } catch (_: IOException) {
            return LoadError.REQUEST
        } catch (_: ResponseException) {
            return LoadError.REQUEST
        } catch (_: ContentConvertException) {
            return LoadError.REQUEST
        } catch (_: SerializationException) {
            return LoadError.REQUEST
        } catch (_: NoTransformationFoundException) {
            return LoadError.REQUEST
        }
        return CityPage(
            items = response.items.map { it.toCity() },
            page = response.page,
            limit = response.limit,
            total = response.total,
        )
    }
}
