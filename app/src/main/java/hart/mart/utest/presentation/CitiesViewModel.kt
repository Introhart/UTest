package hart.mart.utest.presentation

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import hart.mart.utest.domain.CitiesRepository
import hart.mart.utest.domain.CityPage
import hart.mart.utest.domain.LoadError
import javax.inject.Inject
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

private const val SEARCH_DELAY_MS = 300L
private typealias ListIntent = Syntax<CitiesState, Nothing>

@HiltViewModel
internal class CitiesViewModel @Inject constructor(
    private val repository: CitiesRepository,
) : ViewModel(), ContainerHost<CitiesState, Nothing> {
    private var activeRequest: Job? = null

    override val container = container<CitiesState, Nothing>(CitiesState()) {
        withContext(Dispatchers.Main.immediate) { load() }
    }

    // Keep request replacement and state transitions on the same dispatcher.
    private fun action(block: suspend ListIntent.() -> Unit) = intent {
        withContext(Dispatchers.Main.immediate) { block() }
    }

    fun changeQuery(text: String) = search(text.trim(), immediate = false)

    fun submitSearch(text: String) = search(text.trim(), immediate = true)

    private fun search(filter: String, immediate: Boolean) = action {
        val pending = state.status == LoadStatus.DEBOUNCING
        if (filter == state.query && !(immediate && pending)) return@action

        activeRequest?.cancel()
        val debounce = filter.isNotEmpty() && !immediate
        val status = if (debounce) LoadStatus.DEBOUNCING else LoadStatus.LOADING
        reduce { CitiesState(query = filter, status = status) }
        load()
    }

    fun loadNextPage() = action {
        if (state.canLoadMore) load()
    }

    fun retry() = action {
        if (state.error != null) load()
    }

    private suspend fun ListIntent.load() {
        val request = currentCoroutineContext().job
        activeRequest = request
        try {
            if (state.status == LoadStatus.DEBOUNCING) delay(SEARCH_DELAY_MS)
            reduce { state.copy(status = LoadStatus.LOADING, error = null) }
            val result = repository.getPage(state.query, state.nextPage)
            request.ensureActive()
            reduce {
                when (result) {
                    is CityPage -> state.append(result)
                    is LoadError -> state.failed(result)
                }
            }
        } finally {
            if (activeRequest === request) activeRequest = null
        }
    }
}
