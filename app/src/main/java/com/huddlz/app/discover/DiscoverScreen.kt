package com.huddlz.app.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huddlz.app.R
import com.huddlz.app.data.DateFilter
import com.huddlz.app.data.HuddlType
import com.huddlz.app.data.Search
import com.huddlz.app.ui.Header
import com.huddlz.app.ui.HuddlCard
import com.huddlz.app.ui.Loading
import com.huddlz.app.ui.Message
import com.huddlz.app.ui.Symbol

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(model: DiscoverViewModel, openHuddl: (String) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val nearEnd by remember { derivedStateOf { list.layoutInfo.run { (visibleItemsInfo.lastOrNull()?.index ?: 0) >= totalItemsCount - 4 } } }

    LaunchedEffect(nearEnd, state.next, state.moreFailed) {
        if (nearEnd && !state.moreFailed) model.loadMore()
    }

    Column(Modifier.fillMaxSize()) {
        Header("Discover") { SearchField(state.search.text, model::type) }
        PullToRefreshBox(state.refreshing, model::refresh, Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                list,
                PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { Filters(state.search, model::pick, model::pick) }
                when {
                    state.loading -> item { Loading() }
                    state.huddlz.isEmpty() && state.error != null -> item {
                        Message(R.drawable.ic_cloud_off, "Couldn’t load huddlz", state.error.orEmpty(), "Try again", model::retry)
                    }
                    state.huddlz.isEmpty() -> item {
                        Message(
                            R.drawable.ic_search_off,
                            "No huddlz found",
                            "Try another search, a different type, or a wider date range.",
                            "Clear search and filters".takeIf { state.search != Search() },
                            model::clear,
                        )
                    }
                    else -> {
                        state.error?.let { error ->
                            item { Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                        }
                        items(state.huddlz, key = { it.id }) { HuddlCard(it) { openHuddl(it.id) } }
                        if (state.loadingMore) item { Loading() }
                        if (state.moreFailed) item {
                            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                                OutlinedButton(model::loadMore) { Text("Try loading more again") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(text: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    TextField(
        text,
        onChange,
        Modifier.fillMaxWidth(),
        placeholder = { Text("Search huddlz") },
        leadingIcon = { Symbol(R.drawable.ic_search, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingIcon = {
            if (text.isNotEmpty()) IconButton({ onChange("") }) { Symbol(R.drawable.ic_close, description = "Clear search") }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
private fun Filters(search: Search, pickDates: (DateFilter) -> Unit, pickType: (HuddlType?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Filter(search.dates.label, search.dates != DateFilter.Upcoming, DateFilter.entries.map { it to it.label }, pickDates)
        Filter(
            search.type?.label ?: "Any type",
            search.type != null,
            listOf<Pair<HuddlType?, String>>(null to "Any type") + HuddlType.entries.map { it to it.label },
            pickType,
        )
    }
}

@Composable
private fun <T> Filter(label: String, active: Boolean, options: List<Pair<T, String>>, pick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            active,
            { open = true },
            { Text(label, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleSmall) },
            trailingIcon = { Symbol(R.drawable.ic_expand_more, Modifier.size(18.dp), tint = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) },
            shape = CircleShape,
            colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface),
        )
        DropdownMenu(open, { open = false }) {
            options.forEach { (value, name) ->
                DropdownMenuItem({ Text(name) }, { open = false; pick(value) })
            }
        }
    }
}
