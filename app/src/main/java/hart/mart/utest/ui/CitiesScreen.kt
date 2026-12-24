package hart.mart.utest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import hart.mart.utest.R
import hart.mart.utest.domain.City
import hart.mart.utest.domain.LoadError
import hart.mart.utest.presentation.CitiesState
import hart.mart.utest.presentation.LoadStatus
import hart.mart.utest.ui.theme.DividerColor
import hart.mart.utest.ui.theme.Field
import hart.mart.utest.ui.theme.Hint
import hart.mart.utest.ui.theme.Ink
import hart.mart.utest.ui.theme.Muted
import hart.mart.utest.ui.theme.Placeholder
import hart.mart.utest.ui.theme.Purple
import kotlinx.coroutines.flow.first

private const val PREFETCH_DISTANCE = 5

@Composable
internal fun CitiesScreen(
    state: CitiesState,
    onQuery: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onSelect: (City) -> Unit,
) {
    val field = rememberTextFieldState(initialText = state.query)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { onQuery(it) }
    }
    val list = rememberSaveable(state.query, saver = LazyListState.Saver) { LazyListState() }
    if (state.cities.isEmpty() && state.error == LoadError.OFFLINE) {
        OfflineScreen(onRetry)
        return
    }
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.cities_title))
        Column(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) {
            SearchField(field, onSubmit)
            Spacer(Modifier.height(8.dp))
            when {
                state.cities.isNotEmpty() -> Results(state, list, onSelect, onNext, onRetry)
                state.error != null -> RetryRow(onRetry)
                state.status != LoadStatus.IDLE -> Skeleton()
                else -> Text(
                    stringResource(R.string.no_results),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp),
                    color = Muted,
                )
            }
        }
    }
}

@Composable
private fun SearchField(field: TextFieldState, onSubmit: (String) -> Unit) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val style = MaterialTheme.typography.titleMedium
    val search = {
        focus.clearFocus()
        onSubmit(field.text.toString())
    }
    BasicTextField(
        state = field,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = style.copy(color = Ink),
        cursorBrush = SolidColor(Purple),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { search() },
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (focused) Modifier.shadow(4.dp, shape).background(Color.White, shape)
                    .border(1.dp, Purple, shape)
                else Modifier.background(Field, shape)
            ),
        decorator = { input ->
            Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (field.text.isEmpty()) {
                        Text(stringResource(R.string.city_hint), color = Hint, style = style)
                    }
                    input()
                }
                IconButton(onClick = search) {
                    Icon(painterResource(R.drawable.ic_search), stringResource(R.string.search))
                }
            }
        },
    )
}

@Composable
private fun Results(
    state: CitiesState,
    list: LazyListState,
    onSelect: (City) -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
) {
    if (state.canLoadMore) {
        LaunchedEffect(list, state.nextPage) {
            snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
                .first { it >= 0 && it >= state.cities.size - PREFETCH_DISTANCE }
            onNext()
        }
    }
    LazyColumn(state = list, modifier = Modifier.fillMaxWidth()) {
        itemsIndexed(state.cities, key = { _, city -> city.id }) { index, city ->
            if (index > 0) HorizontalDivider(color = DividerColor)
            CityRow(Modifier.clickable { onSelect(city) }) {
                Text(
                    stringResource(R.string.city_row, city.name, city.country),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        if (state.error != null) {
            item { RetryRow(onRetry) }
        } else if (state.status == LoadStatus.LOADING) {
            item {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
        }
    }
}

@Composable
private fun CityRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 54.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(R.drawable.ic_pin), contentDescription = null, tint = Muted)
        content()
    }
}

@Composable
private fun Skeleton() {
    repeat(5) { index ->
        if (index > 0) HorizontalDivider(color = DividerColor)
        CityRow {
            val width = if (index % 2 == 0) 144.dp else 180.dp
            Spacer(Modifier.size(width, 22.dp).background(Placeholder, RoundedCornerShape(50)))
        }
    }
}

@Composable
private fun RetryRow(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.load_error))
        TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}
