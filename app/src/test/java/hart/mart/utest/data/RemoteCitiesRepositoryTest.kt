package hart.mart.utest.data

import hart.mart.utest.data.network.CitiesApi
import hart.mart.utest.data.network.configureCitiesClient
import hart.mart.utest.domain.LoadError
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
}
