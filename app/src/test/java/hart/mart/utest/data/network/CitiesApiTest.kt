package hart.mart.utest.data.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class CitiesApiTest {
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun parsesPageAndIgnoresExtraFields() = runBlocking {
        val engine = MockEngine { request ->
            assertEquals("http://dev-dep.tools.urent.tech:8080/api/cities", request.url.toString().substringBefore('?'))
            assertEquals("1", request.url.parameters["page"])
            assertEquals("20", request.url.parameters["limit"])
            assertNull(request.url.parameters["query"])
            respond(
                """
                {"page":1,"limit":20,"total":2,"extra":true,"items":[
                  {"id":524901,"name":"Moscow","country":"RU","lat":55.75204,"lon":37.61781,"pop":10381222,"extra":1},
                  {"id":3000000000,"name":"Other","country":"XX"}
                ]}
                """.trimIndent(),
                headers = jsonHeaders,
            )
        }
        HttpClient(engine) { configureCitiesClient() }.use { client ->
            val result = CitiesApi(client).getCities(1, "   ")
            assertEquals(
                CitiesPageDto(
                    items = listOf(
                        CityDto(524901, "Moscow", "RU", 55.75204, 37.61781, 10381222),
                        CityDto(3000000000, "Other", "XX"),
                    ),
                    page = 1, limit = 20, total = 2,
                ),
                result,
            )
        }
    }

    @Test
    fun sendsTrimmedQueryAsOneParameter() = runBlocking {
        val engine = MockEngine { request ->
            assertEquals(listOf("А & Б+В"), request.url.parameters.getAll("query"))
            assertEquals("2", request.url.parameters["page"])
            respond("""{"items":[],"page":2,"limit":20,"total":20}""", headers = jsonHeaders)
        }
        HttpClient(engine) { configureCitiesClient() }.use { client ->
            assertEquals(emptyList<CityDto>(), CitiesApi(client).getCities(2, " А & Б+В ").items)
        }
    }

    @Test
    fun rejectsUnexpectedOriginAndPageZeroBeforeSending() {
        val engine = MockEngine { error("Unexpected network request") }
        HttpClient(engine) { configureCitiesClient() }.use { client ->
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { CitiesApi(client).getCities(0) }
            }
            for (origin in listOf("http://dev-dep.tools.urent.tech:8081", "http://sub.dev-dep.tools.urent.tech:8080")) {
                assertThrows(IllegalArgumentException::class.java) {
                    runBlocking { client.get(origin) }
                }
            }
            assertEquals(0, engine.requestHistory.size)
        }
    }

    @Test
    fun surfacesServerErrorWithoutRetry() {
        val engine = MockEngine { respond("error", HttpStatusCode.InternalServerError) }
        HttpClient(engine) { configureCitiesClient() }.use { client ->
            assertThrows(ServerResponseException::class.java) {
                runBlocking { CitiesApi(client).getCities(1) }
            }
            assertEquals(1, engine.requestHistory.size)
        }
    }
}
