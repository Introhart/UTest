package hart.mart.utest.presentation

import hart.mart.utest.domain.City
import hart.mart.utest.domain.CityPage
import hart.mart.utest.domain.LoadError
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentHashSetOf
import kotlinx.collections.immutable.persistentListOf

internal enum class LoadStatus { IDLE, DEBOUNCING, LOADING }

internal data class CitiesState(
    val query: String = "",
    val cities: PersistentList<City> = persistentListOf(),
    private val seenIds: PersistentSet<Long> = persistentHashSetOf(),
    val nextPage: Int = 1,
    val endReached: Boolean = false,
    val status: LoadStatus = LoadStatus.LOADING,
    val error: LoadError? = null,
) {
    val canLoadMore: Boolean
        get() = status == LoadStatus.IDLE && !endReached && error == null

    fun failed(reason: LoadError) = copy(status = LoadStatus.IDLE, error = reason)

    fun append(page: CityPage): CitiesState {
        if (page.page != nextPage || page.limit <= 0 || page.total < 0) return failed(LoadError.REQUEST)

        val ids = seenIds.builder()
        val rows = cities.builder()
        for (city in page.items) {
            if (ids.add(city.id)) rows.add(city)
        }
        return copy(
            cities = rows.build(),
            seenIds = ids.build(),
            nextPage = nextPage + 1,
            endReached = page.isLast,
            status = LoadStatus.IDLE,
            error = null,
        )
    }
}
