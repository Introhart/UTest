package hart.mart.utest.presentation

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import hart.mart.utest.domain.CitiesRepository
import hart.mart.utest.domain.City
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.container

internal enum class LoadStatus { IDLE, DEBOUNCING, LOADING }
internal enum class LoadError { OFFLINE, REQUEST }

internal data class CitiesState(
    val query: String = "",
    val cities: List<City> = emptyList(),
    val nextPage: Int = 1,
    val endReached: Boolean = false,
    val status: LoadStatus = LoadStatus.LOADING,
    val error: LoadError? = null,
)

private typealias ListIntent = Syntax<CitiesState, Nothing>

@HiltViewModel
internal class CitiesViewModel @Inject constructor(
    private val repository: CitiesRepository,
) : ViewModel(), ContainerHost<CitiesState, Nothing> {
    private var activeRequest: Job? = null

    override val container = container<CitiesState, Nothing>(CitiesState()) {
        withContext(Dispatchers.Main.immediate) { load() }
    }

    // Confine request replacement and state transitions to the same dispatcher.
    private fun action(block: suspend ListIntent.() -> Unit) = intent {
        withContext(Dispatchers.Main.immediate) { block() }
    }

    fun changeQuery(text: String) = action {
        val filter = text.trim()
        if (filter == state.query.trim()) {
            reduce { state.copy(query = text) }
            return@action
        }
        activeRequest?.cancel()
        reduce {
            CitiesState(
                query = text,
                status = if (filter.isEmpty()) LoadStatus.LOADING else LoadStatus.DEBOUNCING,
            )
        }
        load()
    }

    fun submitSearch() = action {
        if (state.status == LoadStatus.DEBOUNCING) {
            activeRequest?.cancel()
            reduce { state.copy(status = LoadStatus.LOADING) }
            load()
        }
    }

    fun loadNextPage() = action {
        if (state.status == LoadStatus.IDLE && !state.endReached && state.error == null) load()
    }

    fun retry() = action {
        if (state.error != null) load()
    }

    private suspend fun ListIntent.load() {
        val request = currentCoroutineContext().job
        activeRequest = request
        if (state.status == LoadStatus.DEBOUNCING) delay(300)
        reduce { state.copy(status = LoadStatus.LOADING, error = null) }
        val page = state.nextPage
        try {
            val result = repository.getPage(state.query.trim(), page)
            request.ensureActive()
            check(result.page == page && result.limit > 0 && result.total >= 0)
            val last = result.items.isEmpty() || page.toLong() * result.limit >= result.total
            reduce {
                state.copy(
                    cities = (state.cities + result.items).distinctBy(City::id),
                    nextPage = page + 1,
                    endReached = last,
                    status = LoadStatus.IDLE,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            request.ensureActive()
            val error = when (failure) {
                is UnknownHostException, is NoRouteToHostException -> LoadError.OFFLINE
                else -> LoadError.REQUEST
            }
            reduce { state.copy(status = LoadStatus.IDLE, error = error) }
        } finally {
            if (activeRequest === request) activeRequest = null
        }
    }
}
