package hart.mart.utest.ui

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import hart.mart.utest.R
import hart.mart.utest.domain.City
import hart.mart.utest.domain.formatPopulation
import hart.mart.utest.presentation.CityDetailsViewModel

@Composable
internal fun DetailsScreen(viewModel: CityDetailsViewModel, onBack: () -> Unit) {
    val city by viewModel.container.stateFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.container.sideEffectFlow.collect { intent ->
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, R.string.browser_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.city_details), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
            CityInfo(city)
        }
        Box(Modifier.padding(16.dp)) {
            PrimaryButton(stringResource(R.string.web_search)) { viewModel.search() }
        }
    }
}

@Composable
internal fun CityInfo(city: City) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        InfoRow(stringResource(R.string.city), city.name)
        InfoRow(stringResource(R.string.country), city.country)
        InfoRow(stringResource(R.string.population), formatPopulation(city.population))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
