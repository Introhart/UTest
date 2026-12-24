package hart.mart.utest.presentation

import android.content.Intent
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import hart.mart.utest.domain.City
import hart.mart.utest.domain.LoadError
import hart.mart.utest.domain.MapArea
import hart.mart.utest.domain.MapCities
import hart.mart.utest.domain.MapRepository
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.viewmodel.container

private const val CAMERA_DELAY_MS = 350L

internal data class MapState(
    val area: MapArea? = null,
    val cities: List<City> = emptyList(),
    val selected: City? = null,
    val error: LoadError? = null,
)

@HiltViewModel
internal class MapViewModel @Inject constructor(
    private val repository: MapRepository,
) : ViewModel(), ContainerHost<MapState, Intent> {
    override val container = container<MapState, Intent>(MapState())
    private var request: Job? = null

    fun move(area: MapArea) = update(area)
    fun retry() = update(null)

    private fun update(target: MapArea?) = intent {
        withContext(Dispatchers.Main.immediate) {
            val area = target ?: state.area ?: return@withContext
            if (target != null && area == state.area) return@withContext
            val wait = target != null && state.area != null
            request?.cancel()
            val current = currentCoroutineContext().job
            request = current
            try {
                reduce { state.copy(area = area, error = null) }
                if (wait) delay(CAMERA_DELAY_MS)
                val response = repository.citiesIn(area)
                current.ensureActive()
                reduce {
                    when (response) {
                        is LoadError -> state.copy(error = response)
                        is MapCities -> state.copy(
                            cities = response.items,
                            selected = response.items.find { it.id == state.selected?.id },
                        )
                    }
                }
            } finally {
                if (request === current) request = null
            }
        }
    }

    fun select(city: City?) = intent {
        reduce { state.copy(selected = city) }
    }

    fun search() = intent {
        state.selected?.let { postSideEffect(citySearchIntent(it.name)) }
    }
}
