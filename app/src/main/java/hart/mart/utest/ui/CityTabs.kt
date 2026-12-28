package hart.mart.utest.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import hart.mart.utest.R
import hart.mart.utest.ui.theme.Muted
import hart.mart.utest.ui.theme.Purple

@Composable
internal fun CityTabs(
    map: @Composable () -> Unit,
    onLeaveMap: () -> Unit,
    list: @Composable () -> Unit,
) {
    var showMap by rememberSaveable { mutableStateOf(false) }
    val holder = rememberSaveableStateHolder()
    fun select(toMap: Boolean) {
        if (showMap && !toMap) onLeaveMap()
        showMap = toMap
    }
    BackHandler(enabled = showMap) { select(false) }
    // Keep the tab bar shadow inside the app, above the system gesture area.
    Column(Modifier.clipToBounds()) {
        Box(Modifier.weight(1f)) {
            holder.SaveableStateProvider(showMap) {
                if (showMap) map() else Box(Modifier.statusBarsPadding()) { list() }
            }
        }
        Surface(shadowElevation = 5.dp) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp).selectableGroup()) {
                for (isMap in listOf(false, true)) {
                    val selected = showMap == isMap
                    Box(
                        Modifier.weight(1f).fillMaxHeight().selectable(
                            selected = selected,
                            interactionSource = null,
                            indication = null,
                            role = Role.Tab,
                            onClick = { select(isMap) },
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(64.dp, 32.dp).background(
                                if (selected) Color(0xFFF4EDFF) else Color.Transparent,
                                RoundedCornerShape(16.dp),
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(if (isMap) R.drawable.ic_map else R.drawable.ic_cities),
                                stringResource(if (isMap) R.string.map_tab else R.string.cities_title),
                                tint = if (selected) Purple else Muted,
                            )
                        }
                    }
                }
            }
        }
    }
}
