package hart.mart.utest.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import hart.mart.utest.data.RemoteCitiesRepository
import hart.mart.utest.data.network.CitiesApi
import hart.mart.utest.data.network.createCitiesClient
import hart.mart.utest.domain.CitiesRepository
import hart.mart.utest.domain.MapRepository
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
    @Singleton
    fun repository(api: CitiesApi) = RemoteCitiesRepository(api)

    @Provides
    fun cities(repository: RemoteCitiesRepository): CitiesRepository = repository

    @Provides
    fun map(repository: RemoteCitiesRepository): MapRepository = repository
}
