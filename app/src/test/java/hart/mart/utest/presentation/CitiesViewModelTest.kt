package hart.mart.utest.presentation

import hart.mart.utest.data.RemoteCitiesRepository
import hart.mart.utest.data.network.CitiesApi
import hart.mart.utest.data.network.configureCitiesClient
import hart.mart.utest.domain.CitiesRepository
import hart.mart.utest.domain.City
import hart.mart.utest.domain.CityPage
import hart.mart.utest.domain.LoadError
import hart.mart.utest.domain.PageResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.orbitmvi.orbit.test.test

@OptIn(ExperimentalCoroutinesApi::class)
class CitiesViewModelTest {
    private val calls = mutableListOf<Pair<String, Int>>()
    private var respond: suspend (String, Int) -> PageResult = { _, page -> result(page, 1..1, 1) }
    private val repository = object : CitiesRepository {
        override suspend fun getPage(query: String, page: Int): PageResult {
            calls += query to page
            return respond(query, page)
        }
    }

    private fun result(page: Int, ids: IntRange, total: Int = 41) = CityPage(
        items = ids.map { City(it.toLong(), "City $it", "RU", null, null, null) },
        page = page, limit = 20, total = total,
    )

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private suspend fun TestScope.checkList(block: suspend TestScope.(CitiesViewModel) -> Unit) {
        val scope = this
        CitiesViewModel(repository).test(scope) {
            runOnCreate()
            scope.runCurrent()
            scope.block(containerHost)
            cancelAndIgnoreRemainingItems()
        }
    }

    private val CitiesViewModel.state get() = container.stateFlow.value

    @Test
    fun debouncesAndCancelsOldRequests() = runTest {
        var cancelled = false
        respond = { query, page ->
            if (query == "Mos") {
                try {
                    awaitCancellation()
                } finally {
                    cancelled = true
                    withContext(NonCancellable) { delay(500) }
                }
            }
            result(page, 2..2)
        }
        checkList { vm ->
            vm.changeQuery("M")
            advanceTimeBy(100)
            vm.changeQuery("Mo")
            advanceTimeBy(100)
            vm.changeQuery("Mos")
            advanceTimeBy(299)
            assertEquals(listOf("" to 1), calls)
            advanceTimeBy(1)
            runCurrent()
            assertEquals("Mos" to 1, calls.last())
            vm.changeQuery("Paris")
            runCurrent()
            assertTrue(cancelled)
            advanceTimeBy(501)
            assertEquals(listOf("" to 1, "Mos" to 1, "Paris" to 1), calls)
            assertEquals("Paris", vm.state.query)
            assertEquals(LoadStatus.IDLE, vm.state.status)
            assertEquals(null, vm.state.error)
        }
    }

    @Test
    fun submitAndClearSkipDelayAndTrimDoesNotReload() = runTest {
        checkList { vm ->
            vm.changeQuery(" Rome ")
            vm.submitSearch(" Rome ")
            vm.submitSearch(" Rome ")
            vm.changeQuery("Rome")
            runCurrent()
            assertEquals(listOf("" to 1, "Rome" to 1), calls)
            vm.changeQuery("")
            runCurrent()
            assertEquals("" to 1, calls.last())
            advanceTimeBy(301)
            assertEquals(3, calls.size)
        }
    }

    @Test
    fun submitBeforeFieldObserverRunsSendsLatestTextOnce() = runTest {
        checkList { vm ->
            vm.submitSearch(" Paris ")
            vm.changeQuery(" Paris ")
            runCurrent()
            assertEquals(listOf("" to 1, "Paris" to 1), calls)
            advanceTimeBy(301)
            assertEquals(2, calls.size)
            assertEquals("Paris", vm.state.query)
        }
    }

    @Test
    fun idIndexIsScopedToFilterAndKeepsFirstOccurrence() = runTest {
        val city = City(1, "Paris", "FR", null, null, null)
        respond = { query, page ->
            val first = city.copy(name = query.ifEmpty { "Original" })
            CityPage(listOf(first, city.copy(name = "Duplicate")), page, 20, 2)
        }
        checkList { vm ->
            val original = vm.state
            assertEquals("Original", original.cities.single().name)
            vm.changeQuery("Paris").join()
            assertEquals(city, vm.state.cities.single())
            assertEquals("Original", original.cities.single().name)
        }
    }

    @Test
    fun stopsUsingRawTotalDespiteDuplicateIds() = runTest {
        respond = { _, page ->
            when (page) {
                1 -> result(1, 1..20)
                2 -> result(2, 20..39)
                else -> result(3, 40..40)
            }
        }
        checkList { vm ->
            repeat(3) { vm.loadNextPage().join() }
            assertEquals(listOf(1, 2, 3), calls.map { it.second })
            assertEquals((1L..40L).toList(), vm.state.cities.map { it.id })
            assertTrue(vm.state.endReached)
        }
    }

    @Test
    fun retryOnlyFailedPageAndStopOnEmptyResponse() = runTest {
        respond = { _, page ->
            if (page == 1) result(1, 1..20) else LoadError.REQUEST
        }
        checkList { vm ->
            vm.loadNextPage().join()
            assertEquals(LoadError.REQUEST, vm.state.error)
            assertEquals(20, vm.state.cities.size)
            vm.loadNextPage().join()
            respond = { _, page -> result(page, IntRange.EMPTY) }
            vm.retry().join()
            vm.retry().join()
            vm.loadNextPage().join()
            assertEquals(listOf(1, 2, 2), calls.map { it.second })
            assertTrue(vm.state.endReached)
            assertEquals(null, vm.state.error)
        }
    }

    @Test
    fun repeatedPageIsAnError() = runTest {
        respond = { _, _ -> result(1, 1..20) }
        checkList { vm ->
            vm.loadNextPage().join()
            assertEquals(LoadError.REQUEST, vm.state.error)
            assertEquals(2, vm.state.nextPage)
            assertEquals(20, vm.state.cities.size)
        }
    }

    @Test
    fun latePageCannotReplaceNewFilter() = runTest {
        respond = { query, page ->
            when {
                page == 2 -> withContext(NonCancellable) { delay(600); result(2, 21..40) }
                query.isEmpty() -> result(1, 1..20)
                else -> result(1, 99..99, 1)
            }
        }
        checkList { vm ->
            vm.loadNextPage()
            vm.loadNextPage()
            runCurrent()
            vm.changeQuery("New")
            advanceTimeBy(601)
            assertEquals(listOf("" to 1, "" to 2, "New" to 1), calls)
            assertEquals(listOf(99L), vm.state.cities.map { it.id })
            assertTrue(vm.state.endReached)
        }
    }

    @Test
    fun offlineRetryUsesFirstPage() = runTest {
        respond = { _, _ -> LoadError.OFFLINE }
        checkList { vm ->
            assertEquals(LoadError.OFFLINE, vm.state.error)
            respond = { _, page -> result(page, 1..1, 1) }
            vm.retry().join()
            assertEquals(listOf("" to 1, "" to 1), calls)
            assertEquals(1, vm.state.cities.size)
        }
    }

    @Test
    fun changingQueryCancelsInitialLoad() = runTest {
        respond = { query, page ->
            if (query.isEmpty()) awaitCancellation()
            result(page, 1..1, 1)
        }
        checkList { vm ->
            vm.changeQuery("Moscow").join()
            assertEquals(listOf("" to 1, "Moscow" to 1), calls)
            assertEquals(LoadStatus.IDLE, vm.state.status)
            assertEquals(1, vm.state.cities.size)
        }
    }

    @Test
    fun http500ThenSuccessAppendsSecondPageOnce() = runTest {
        val pages = mutableListOf<Int>()
        val engine = MockEngine { request ->
            val page = requireNotNull(request.url.parameters["page"]).toInt()
            pages += page
            if (pages.size == 2) {
                respond("Unavailable", HttpStatusCode.InternalServerError)
            } else {
                val ids = if (page == 1) 1..20 else 21..21
                val items = ids.joinToString { """{"id":$it,"name":"City $it","country":"RU"}""" }
                respond(
                    """{"page":$page,"limit":20,"total":21,"items":[$items]}""",
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        }
        HttpClient(engine) { configureCitiesClient() }.use { client ->
            val vm = CitiesViewModel(RemoteCitiesRepository(CitiesApi(client)))
            vm.test(this) {
                runOnCreate().join()
                vm.loadNextPage().join()
                assertEquals(LoadError.REQUEST, vm.state.error)
                assertEquals(20, vm.state.cities.size)
                vm.retry().join()
                vm.loadNextPage().join()
                assertEquals(listOf(1, 2, 2), pages)
                assertEquals((1L..21L).toList(), vm.state.cities.map { it.id })
                assertEquals("Россия", vm.state.cities.last().country)
                assertTrue(vm.state.endReached)
                cancelAndIgnoreRemainingItems()
            }
        }
    }
}
