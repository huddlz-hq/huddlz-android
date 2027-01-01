package com.huddlz.app.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huddlz.app.R
import com.huddlz.app.data.Group
import com.huddlz.app.ui.Cover
import com.huddlz.app.ui.Header
import com.huddlz.app.ui.LoadMoreNearEnd
import com.huddlz.app.ui.Message
import com.huddlz.app.ui.Panel
import com.huddlz.app.ui.ScrollToTop
import com.huddlz.app.ui.SearchField
import com.huddlz.app.ui.paged
import com.huddlz.app.ui.sideRoom
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupsScreen(model: GroupsViewModel, tabTaps: Flow<Unit>, openGroup: (String) -> Unit, signIn: () -> Unit) {
    val filter by model.filter.collectAsStateWithLifecycle()
    val groups by model.results.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    LoadMoreNearEnd(list, groups, model::loadMore)
    ScrollToTop(list, tabTaps)

    Column(Modifier.fillMaxSize()) {
        Header("Groups") { SearchField(filter.text, "Search groups", model::type) }
        PullToRefreshBox(groups.refreshing, model::refresh, Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                list,
                PaddingValues(start = sideRoom(), end = sideRoom(), top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { Whose(filter.mine, model::show) }
                if (filter.mine && !filter.signedIn) item {
                    Message(R.drawable.ic_groups, "Sign in to see your groups", "The groups you join and the ones you run show up here.", "Sign in", signIn)
                } else paged(
                    groups,
                    Group::id,
                    "Couldn’t load groups",
                    model::retry,
                    model::loadMore,
                    empty = {
                        when {
                            filter.text.isNotBlank() -> Message(R.drawable.ic_search_off, "No groups found", "Try another search.", "Clear search") { model.type("") }
                            filter.mine -> Message(R.drawable.ic_groups, "No groups yet", "Groups you join will appear here.", "Explore groups") { model.show(mine = false) }
                            else -> Message(R.drawable.ic_groups, "No groups yet", "Check back soon.")
                        }
                    },
                ) { GroupRow(it) { openGroup(it.id) } }
            }
        }
    }
}

@Composable
private fun Whose(mine: Boolean, show: (Boolean) -> Unit) = SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
    listOf(false to "All groups", true to "Your groups").forEachIndexed { index, (value, label) ->
        SegmentedButton(
            mine == value,
            { show(value) },
            SegmentedButtonDefaults.itemShape(index, 2),
            colors = SegmentedButtonDefaults.colors(inactiveContainerColor = MaterialTheme.colorScheme.surface),
        ) { Text(label, style = MaterialTheme.typography.titleSmall) }
    }
}

@Composable
private fun GroupRow(group: Group, onClick: () -> Unit) = Panel(onClick = onClick) {
    Row(Modifier.padding(12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Cover(group.imageUrl, group.name, Modifier.size(84.dp).clip(MaterialTheme.shapes.small), initialSize = 40)
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            Text(group.name, style = MaterialTheme.typography.titleMedium)
            group.location?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
            group.description?.let {
                Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
