package hart.mart.utest.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import hart.mart.utest.data.RemoteCitiesRepository
import hart.mart.utest.data.network.CitiesApi
import hart.mart.utest.data.network.createCitiesClient
import hart.mart.utest.domain.CitiesRepository
import io.ktor.client.HttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object CitiesModule {
    @Provides
    @Singleton
    fun client(): HttpClient = createCitiesClient()

    @Provides
    fun api(client: HttpClient) = CitiesApi(client)

    @Provides
    fun repository(api: CitiesApi): CitiesRepository = RemoteCitiesRepository(api)
}
