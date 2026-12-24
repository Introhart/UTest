package hart.mart.utest.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

internal fun formatPopulation(population: Long?): String {
    if (population == null) return "Нет данных"
    val symbols = DecimalFormatSymbols.getInstance(Locale.ROOT).apply {
        groupingSeparator = '\u00A0'
    }
    return DecimalFormat("#,##0 'чел'", symbols).format(population)
}
