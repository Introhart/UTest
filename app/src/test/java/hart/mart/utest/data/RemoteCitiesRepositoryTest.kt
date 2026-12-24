package hart.mart.utest.data

import hart.mart.utest.data.network.CitiesApi
import hart.mart.utest.data.network.configureCitiesClient
import hart.mart.utest.domain.LoadError
import hart.mart.utest.domain.MapArea
import hart.mart.utest.domain.MapCities
import hart.mart.utest.domain.PageResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import java.net.UnknownHostException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteCitiesRepositoryTest {
    private fun fetch(engine: MockEngine, page: Int = 1): PageResult = runBlocking {
        HttpClient(engine) { configureCitiesClient() }.use { client ->
            RemoteCitiesRepository(CitiesApi(client)).getPage("", page)
        }
    }

    @Test
    fun reportsUnreachableHostAsOffline() {
        val result = fetch(MockEngine { throw UnknownHostException() })
        assertEquals(LoadError.OFFLINE, result)
    }

    @Test
    fun malformedJsonIsRecoverable() {
        val result = fetch(MockEngine {
            respond("""{"items":""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
        })
        assertEquals(LoadError.REQUEST, result)
    }

    @Test
    fun invalidPageIsNotMaskedAsNetworkError() {
        assertThrows(IllegalArgumentException::class.java) {
            fetch(MockEngine { error("Unexpected request") }, page = 0)
        }
    }

    @Test
    fun mapUsesCenterLngAndReadsLonWithoutDuplicatingPins() = runBlocking {
        val engine = MockEngine { request ->
            assertEquals("/api/cities/map", request.url.encodedPath)
            assertEquals("55.75", request.url.parameters["centerLat"])
            assertEquals("37.61", request.url.parameters["centerLng"])
            assertEquals("32000", request.url.parameters["radius"])
            respond(
                """
                {"count":3,"items":[
                  {"id":1,"name":"Moscow","country":"RU","lat":55.75,"lon":37.61},
                  {"id":1,"name":"Duplicate","country":"RU","lat":55.75,"lon":37.61},
                  {"id":2,"name":"Invalid","country":"RU","lat":120,"lon":37.5}
                ]}
                """.trimIndent(),
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        HttpClient(engine) { configureCitiesClient() }.use { client ->
            val result = RemoteCitiesRepository(CitiesApi(client)).citiesIn(MapArea(55.75, 37.61, 32000))
            val city = (result as MapCities).items.single()
            assertEquals("Moscow", city.name)
            assertEquals(37.61, requireNotNull(city.longitude), 0.00001)
        }
    }
}
