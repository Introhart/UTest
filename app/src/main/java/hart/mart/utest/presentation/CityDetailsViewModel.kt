package hart.mart.utest.presentation

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import hart.mart.utest.domain.City
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.viewmodel.container

internal class CityDetailsViewModel(city: City) : ViewModel(), ContainerHost<City, Intent> {
    override val container = container<City, Intent>(city)

    fun search() = intent {
        val uri = Uri.parse("https://www.google.com/search").buildUpon()
            .appendQueryParameter("q", state.name)
            .build()
        postSideEffect(Intent(Intent.ACTION_VIEW, uri))
    }
}
