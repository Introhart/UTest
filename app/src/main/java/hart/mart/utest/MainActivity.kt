package hart.mart.utest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dagger.hilt.android.AndroidEntryPoint
import hart.mart.utest.data.network.TileSource
import hart.mart.utest.domain.City
import hart.mart.utest.presentation.CitiesViewModel
import hart.mart.utest.presentation.CityDetailsViewModel
import hart.mart.utest.presentation.MapViewModel
import hart.mart.utest.ui.CitiesScreen
import hart.mart.utest.ui.CityTabs
import hart.mart.utest.ui.DetailsScreen
import hart.mart.utest.ui.map.MapScreen
import hart.mart.utest.ui.theme.UTestTheme
import javax.inject.Inject
import kotlinx.serialization.Serializable

@Serializable
private object Cities

@Serializable
private data class Details(val id: Long, val name: String, val country: String, val population: Long?)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val cities by viewModels<CitiesViewModel>()
    private val map by viewModels<MapViewModel>()
    @Inject internal lateinit var tiles: dagger.Lazy<TileSource>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.light(0, 0), SystemBarStyle.light(0, 0))
        setContent {
            UTestTheme {
                val nav = rememberNavController()
                Surface(Modifier.fillMaxSize()) {
                    NavHost(
                        nav,
                        startDestination = Cities,
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                        ),
                    ) {
                        composable<Cities> {
                            CityTabs(
                                map = { MapScreen(map, tiles.get()) },
                                onLeaveMap = { map.select(null) },
                            ) {
                                val state by cities.container.stateFlow.collectAsStateWithLifecycle()
                                CitiesScreen(
                                    state = state,
                                    onQuery = cities::changeQuery,
                                    onSubmit = cities::submitSearch,
                                    onNext = cities::loadNextPage,
                                    onRetry = cities::retry,
                                    onSelect = { city ->
                                        nav.navigate(Details(city.id, city.name, city.country, city.population)) {
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            }
                        }
                        composable<Details> { entry ->
                            val details = viewModel<CityDetailsViewModel> {
                                val args = entry.toRoute<Details>()
                                CityDetailsViewModel(City(args.id, args.name, args.country, args.population, null, null))
                            }
                            DetailsScreen(details) { nav.popBackStack() }
                        }
                    }
                }
            }
        }
    }
}
