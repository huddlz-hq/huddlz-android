package com.huddlz.app.agenda

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huddlz.app.R
import com.huddlz.app.ui.Header
import com.huddlz.app.ui.HuddlRow
import com.huddlz.app.ui.Loading
import com.huddlz.app.ui.Message
import com.huddlz.app.ui.ScrollToTop
import com.huddlz.app.ui.dayHeading
import com.huddlz.app.ui.sideRoom
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaScreen(model: AgendaViewModel, tabTaps: Flow<Unit>, openHuddl: (String) -> Unit, signIn: () -> Unit, explore: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    ScrollToTop(list, tabTaps)
    LifecycleResumeEffect(model) {
        model.load()
        onPauseOrDispose {}
    }

    Column(Modifier.fillMaxSize()) {
        Header("Agenda")
        if (!state.signedIn) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Message(R.drawable.ic_calendar_month, "Sign in to see your agenda", "When you RSVP to a huddl, it shows up here.", "Sign in", signIn)
            }
            return@Column
        }
        PullToRefreshBox(state.refreshing, { model.load(refreshing = true) }, Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                list,
                contentPadding = PaddingValues(start = sideRoom(), end = sideRoom(), top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val days = state.days
                when {
                    days == null && state.error != null -> item {
                        Message(R.drawable.ic_cloud_off, "Couldn’t load your agenda", state.error.orEmpty(), "Try again", model::load)
                    }
                    days == null -> item { Loading() }
                    days.isEmpty() -> item {
                        Message(
                            R.drawable.ic_calendar_month,
                            "Nothing on your agenda",
                            "When you RSVP or join a waitlist, the huddl will appear here.",
                            "Explore huddlz",
                            explore,
                        )
                    }
                    else -> {
                        state.error?.let { error ->
                            item { Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                        }
                        days.forEach { day ->
                            item {
                                Text(
                                    dayHeading(day.date),
                                    Modifier.padding(start = 4.dp, top = 10.dp).semantics { heading() },
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                            items(day.huddlz, key = { it.id }) { HuddlRow(it) { openHuddl(it.id) } }
                        }
                    }
                }
            }
        }
    }
}
