package hart.mart.utest.ui.map

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hart.mart.utest.R
import hart.mart.utest.data.network.TileSource
import hart.mart.utest.domain.City
import hart.mart.utest.presentation.MapViewModel
import hart.mart.utest.ui.BrowserEffects
import hart.mart.utest.ui.CityInfo
import hart.mart.utest.ui.PrimaryButton
import hart.mart.utest.ui.openBrowser
import hart.mart.utest.ui.theme.DividerColor
import hart.mart.utest.ui.theme.Ink

private val cameraSaver = listSaver<Camera, Double>(
    save = { listOf(it.latitude, it.longitude, it.zoom) },
    restore = { Camera(it[0], it[1], it[2]) },
)

@Composable
internal fun MapScreen(viewModel: MapViewModel, source: TileSource) {
    val state by viewModel.container.stateFlow.collectAsStateWithLifecycle()
    var camera by rememberSaveable(stateSaver = cameraSaver) { mutableStateOf(Camera()) }
    var attempt by remember { mutableIntStateOf(0) }
    val failed = remember { mutableStateMapOf<Tile, Boolean>() }
    val selected = state.selected
    val close: () -> Unit = { viewModel.select(null) }
    BackHandler(enabled = selected != null, onBack = close)
    BrowserEffects(viewModel.container.sideEffectFlow)

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(Color(0xFFE6EBEA))) {
        val sheetHeight = if (selected == null) 0.dp else minOf(306.dp, maxHeight * 0.64f)
        val width = maxWidth.value.toDouble()
        val height = (maxHeight - sheetHeight).value.toDouble()
        if (height <= 0 || width <= 0) return@BoxWithConstraints
        LaunchedEffect(camera, width, height) { viewModel.move(camera.area(width, height)) }

        Box(
            Modifier.fillMaxWidth().height(height.dp)
                .pointerInput(Unit) {
                    detectTransformGestures { focus, pan, zoom, _ ->
                        camera = camera.transform(
                            pan.x.toDouble() / density, pan.y.toDouble() / density, zoom.toDouble(),
                            (focus.x - size.width / 2.0) / density, (focus.y - size.height / 2.0) / density,
                        )
                    }
                }
                .pointerInput(Unit) { detectTapGestures(onTap = { close() }) },
        ) {
            val tiles = remember(camera, width, height) {
                camera.visibleTiles(width, height, minOf(sheetHeight, 24.dp).value.toDouble())
            }
            TileLayer(tiles, source, attempt) { tile, error ->
                if (error) failed[tile] = true else failed.remove(tile)
            }
            val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            MarkerLayer(camera, width, height, topInset.value.toDouble(), state.cities, selected) { city ->
                camera = Camera(requireNotNull(city.latitude), requireNotNull(city.longitude), camera.zoom)
                viewModel.select(city)
            }
            ZoomButtons(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp)) { step ->
                camera = camera.copy(zoom = (camera.zoom + step).coerceIn(MIN_ZOOM, MAX_ZOOM))
            }
            val context = LocalContext.current
            Text(
                "© OpenStreetMap contributors",
                Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 4.dp)
                    .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(4.dp))
                    .clickable {
                        val uri = "https://www.openstreetmap.org/copyright".toUri()
                        context.openBrowser(Intent(Intent.ACTION_VIEW, uri))
                    }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                color = Ink, fontSize = 10.sp, lineHeight = 12.sp,
            )
            if (failed.isNotEmpty() || state.error != null) {
                Surface(
                    Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(8.dp),
                    shape = RoundedCornerShape(16.dp), shadowElevation = 4.dp,
                ) {
                    Row(
                        Modifier.padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val message = if (failed.isNotEmpty()) R.string.tiles_error else R.string.load_error
                        Text(stringResource(message), Modifier.weight(1f, fill = false), fontSize = 14.sp)
                        TextButton(onClick = {
                            if (failed.isNotEmpty()) {
                                failed.clear()
                                attempt++
                            }
                            if (state.error != null) viewModel.retry()
                        }) { Text(stringResource(R.string.retry)) }
                    }
                }
            }
        }
        if (selected != null) {
            MapSheet(selected, Modifier.align(Alignment.BottomCenter).height(sheetHeight), close) {
                viewModel.search()
            }
        }
    }
}

@Composable
private fun ZoomButtons(modifier: Modifier, zoom: (Int) -> Unit) {
    Surface(modifier, shape = RoundedCornerShape(20.dp), shadowElevation = 5.dp) {
        Column {
            for (step in listOf(1, -1)) {
                val label = stringResource(if (step > 0) R.string.zoom_in else R.string.zoom_out)
                Box(
                    Modifier.size(52.dp, 48.dp).semantics { contentDescription = label }
                        .clickable { zoom(step) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (step > 0) "+" else "−", fontSize = 26.sp)
                    if (step > 0) HorizontalDivider(Modifier.align(Alignment.BottomCenter), color = DividerColor)
                }
            }
        }
    }
}

@Composable
private fun MapSheet(city: City, modifier: Modifier, close: () -> Unit, search: () -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(city.id) { scroll.scrollTo(0) }
    Surface(
        modifier.fillMaxWidth().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (scroll.canScrollBackward) return@awaitEachGesture
                // Observe the downward swipe before the scrollable info column consumes it.
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                    val delta = pointer.position - down.position
                    if (delta.y < -viewConfiguration.touchSlop) break
                    if (delta.y > 40.dp.toPx() && delta.y > kotlin.math.abs(delta.x)) {
                        pointer.consume()
                        close()
                        break
                    }
                } while (pointer.pressed)
            }
        },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        shadowElevation = 6.dp,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.padding(vertical = 8.dp).size(48.dp, 4.dp)
                .background(Color(0xFFE4E4E4), RoundedCornerShape(2.dp)))
            Column(Modifier.weight(1f).verticalScroll(scroll)) { CityInfo(city) }
            Box(Modifier.padding(16.dp)) {
                PrimaryButton(stringResource(R.string.web_search), search)
            }
        }
    }
}
