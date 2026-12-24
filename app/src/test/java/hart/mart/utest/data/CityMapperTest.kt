package hart.mart.utest.data

import hart.mart.utest.data.network.CityDto
import hart.mart.utest.domain.City
import hart.mart.utest.domain.formatPopulation
import org.junit.Assert.assertEquals
import org.junit.Test

class CityMapperTest {
    @Test
    fun localizesCountryAndPreservesApiValues() {
        val dto = CityDto(524901, "Moscow", "RU", 55.75204, 37.61781, 10381222)
        assertEquals(City(524901, "Moscow", "Россия", 10381222, 55.75204, 37.61781), dto.toCity())
    }

    @Test
    fun keepsUnknownCountryAsReceived() {
        for (raw in listOf("xx", "Unknown")) {
            assertEquals(raw, CityDto(1, "City", raw).toCity().country)
        }
    }

    @Test
    fun groupsThousandsWithNonBreakingSpaces() {
        assertEquals("10\u00A0381\u00A0222 чел", formatPopulation(10381222))
        assertEquals("3\u00A0000\u00A0000\u00A0000 чел", formatPopulation(3000000000))
    }

    @Test
    fun distinguishesZeroFromMissingPopulation() {
        assertEquals("0 чел", formatPopulation(0))
        assertEquals("Нет данных", formatPopulation(null))
    }
}
