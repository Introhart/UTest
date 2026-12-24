package hart.mart.utest.presentation

import hart.mart.utest.domain.City
import hart.mart.utest.domain.LoadError
import hart.mart.utest.domain.MapArea
import hart.mart.utest.domain.MapCities
import hart.mart.utest.domain.MapRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.orbitmvi.orbit.test.test

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {
    private val area = MapArea(55.75, 37.61, 32000)
    private val city = City(1, "Moscow", "Россия", 1, 55.75, 37.61)
    private val other = city.copy(id = 2, name = "Khimki")

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun firstLoadIsImmediateAndOnlyLastCameraWins() = runTest {
        val calls = mutableListOf<MapArea>()
        val vm = MapViewModel { target ->
            calls += target
            if (target == area) {
                withContext(NonCancellable) { delay(900) }
                MapCities(listOf(city))
            } else MapCities(listOf(other))
        }
        vm.test(this) {
            vm.move(area)
            runCurrent()
            assertEquals(listOf(area), calls)
            vm.move(area.copy(radiusMeters = 16000))
            advanceTimeBy(100)
            val last = area.copy(radiusMeters = 8000)
            vm.move(last)
            advanceTimeBy(349)
            assertEquals(listOf(area), calls)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf(area, last), calls)
            advanceTimeBy(500)
            assertEquals(listOf(other), vm.container.stateFlow.value.cities)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun retriesCurrentAreaAndClearsSelectionWhenCityLeaves() = runTest {
        val calls = mutableListOf<MapArea>()
        val vm = MapViewModel { target ->
            calls += target
            when (calls.size) {
                1 -> LoadError.REQUEST
                2 -> MapCities(listOf(city, other))
                else -> MapCities(emptyList())
            }
        }
        vm.test(this) {
            vm.move(area).join()
            assertEquals(LoadError.REQUEST, vm.container.stateFlow.value.error)
            vm.retry().join()
            vm.move(area).join()
            assertEquals(listOf(area, area), calls)
            vm.select(city).join()
            vm.select(other).join()
            assertEquals(other, vm.container.stateFlow.value.selected)
            vm.move(area.copy(latitude = 56.8)).join()
            assertNull(vm.container.stateFlow.value.selected)
            cancelAndIgnoreRemainingItems()
        }
    }
}
