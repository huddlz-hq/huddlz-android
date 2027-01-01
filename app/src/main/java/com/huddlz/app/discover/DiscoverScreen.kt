package com.huddlz.app.discover

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huddlz.app.R
import com.huddlz.app.data.DateFilter
import com.huddlz.app.data.Huddl
import com.huddlz.app.data.HuddlType
import com.huddlz.app.data.Search
import com.huddlz.app.ui.Header
import com.huddlz.app.ui.HuddlCard
import com.huddlz.app.ui.LoadMoreNearEnd
import com.huddlz.app.ui.Message
import com.huddlz.app.ui.ScrollToTop
import com.huddlz.app.ui.SearchField
import com.huddlz.app.ui.Symbol
import com.huddlz.app.ui.paged
import com.huddlz.app.ui.sideRoom
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(model: DiscoverViewModel, tabTaps: Flow<Unit>, openHuddl: (String) -> Unit) {
    val search by model.search.collectAsStateWithLifecycle()
    val huddlz by model.results.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    LoadMoreNearEnd(list, huddlz, model::loadMore)
    ScrollToTop(list, tabTaps)

    Column(Modifier.fillMaxSize()) {
        Header("Discover") { SearchField(search.text, "Search huddlz", model::type) }
        Filters(model, search)
        PullToRefreshBox(huddlz.refreshing, model::refresh, Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                list,
                PaddingValues(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                paged(
                    huddlz,
                    Huddl::id,
                    "Couldn’t load huddlz",
                    model::retry,
                    model::loadMore,
                    empty = {
                        Message(
                            R.drawable.ic_search_off,
                            "No huddlz found",
                            "Try another search, a wider area, or different dates.",
                            "Clear search and filters".takeIf { search != Search() },
                            model::clear,
                        )
                    },
                ) { Box(Modifier.padding(horizontal = sideRoom())) { HuddlCard(it) { openHuddl(it.id) } } }
            }
        }
    }
}

@Composable
private fun Filters(model: DiscoverViewModel, search: Search) {
    val home by model.home.collectAsStateWithLifecycle()
    var choosingPlace by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = sideRoom(), vertical = 6.dp), Arrangement.spacedBy(8.dp)) {
        Chip(search.place?.let { "${it.name} · ${search.miles} mi" } ?: "Anywhere", search.place != null) {
            // Otherwise the keyboard comes back over the results when the sheet closes.
            focus.clearFocus()
            choosingPlace = true
        }
        Filter(search.dates, DateFilter.Upcoming, DateFilter.entries.map { it to it.label }, model::pick)
        Filter(
            search.type,
            null,
            listOf<Pair<HuddlType?, String>>(null to "Any type") + HuddlType.entries.map { it to it.label },
            model::pick,
        )
    }
    if (choosingPlace) PlaceSheet(search, home, close = { choosingPlace = false }, pick = model::pick)
}

@Composable
private fun <T> Filter(chosen: T, unset: T, options: List<Pair<T, String>>, pick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Chip(options.first { it.first == chosen }.second, chosen != unset) { open = true }
        DropdownMenu(open, { open = false }) {
            options.forEach { (value, name) ->
                DropdownMenuItem(
                    { Text(name) },
                    { open = false; pick(value) },
                    Modifier.semantics { selected = value == chosen },
                    trailingIcon = { if (value == chosen) Symbol(R.drawable.ic_check) },
                )
            }
        }
    }
}

@Composable
private fun Chip(label: String, active: Boolean, onClick: () -> Unit) = FilterChip(
    active,
    onClick,
    { Text(label, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleSmall) },
    trailingIcon = {
        Symbol(R.drawable.ic_expand_more, Modifier.size(18.dp), tint = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
    },
    shape = CircleShape,
    colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface),
)
