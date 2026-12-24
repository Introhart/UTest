package hart.mart.utest.data.network

import hart.mart.utest.domain.MapArea
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.URLProtocol
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

private const val HOST = "dev-dep.tools.urent.tech"
private const val PORT = 8080
private const val PAGE_SIZE = 20

// Android's network security config restricts cleartext by host, not by port.
private val CitiesOrigin = createClientPlugin("CitiesOrigin") {
    onRequest { request, _ ->
        val url = request.url.build()
        require(url.protocol == URLProtocol.HTTP && url.host == HOST && url.port == PORT) {
            "Unexpected cities API origin"
        }
    }
}

internal fun HttpClientConfig<*>.configureCitiesClient() {
    expectSuccess = true
    followRedirects = false
    install(CitiesOrigin)
    install(HttpTimeout) {
        connectTimeoutMillis = 5_000
        requestTimeoutMillis = 15_000
        socketTimeoutMillis = 10_000
    }
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
}

internal fun createCitiesClient(): HttpClient = HttpClient(OkHttp) {
    configureCitiesClient()
}

internal class CitiesApi(private val client: HttpClient) {
    suspend fun getCities(page: Int, query: String = ""): CitiesPageDto {
        require(page >= 1)
        return client.get("http://$HOST:$PORT/api/cities") {
            query.trim().takeIf { it.isNotEmpty() }?.let { parameter("query", it) }
            parameter("page", page)
            parameter("limit", PAGE_SIZE)
        }.body()
    }

    suspend fun getMapCities(area: MapArea): MapCitiesDto =
        client.get("http://$HOST:$PORT/api/cities/map") {
            parameter("centerLat", area.latitude)
            parameter("centerLng", area.longitude)
            parameter("radius", area.radiusMeters)
        }.body()
}
