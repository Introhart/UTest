package hart.mart.utest.presentation

import android.content.Intent
import hart.mart.utest.domain.City
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.orbitmvi.orbit.test.test
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class CityDetailsViewModelTest {
    @Test
    fun searchEmitsOneBrowserIntentWithOriginalName() = runTest {
        val city = City(1, "А & Б+В", "Россия", null, null, null)
        CityDetailsViewModel(city).test(this) {
            containerHost.search().join()
            val effect = awaitSideEffect()
            assertEquals(Intent.ACTION_VIEW, effect.action)
            val uri = requireNotNull(effect.data)
            assertEquals("https", uri.scheme)
            assertEquals("www.google.com", uri.host)
            assertEquals("/search", uri.path)
            assertEquals(setOf("q"), uri.queryParameterNames)
            assertEquals(listOf(city.name), uri.getQueryParameters("q"))
            expectNoItems()
        }
    }
}
