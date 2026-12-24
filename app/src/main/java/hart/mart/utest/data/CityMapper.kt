package hart.mart.utest.data

import hart.mart.utest.data.network.CityDto
import hart.mart.utest.domain.City
import java.util.Locale

private val russian = Locale.forLanguageTag("ru")
private val countryCodes = Locale.getISOCountries().toSet()

internal fun CityDto.toCity() = City(
    id = id,
    name = name,
    country = localizedCountry(country),
    population = pop,
    latitude = lat,
    longitude = lon,
)

private fun localizedCountry(raw: String): String {
    val code = raw.uppercase(Locale.ROOT)
    if (code !in countryCodes) return raw
    val translated = Locale.Builder().setRegion(code).build().getDisplayCountry(russian)
    return translated.takeUnless { it.isBlank() || it == code } ?: raw
}
