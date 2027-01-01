package com.huddlz.app.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huddlz.app.R
import com.huddlz.app.account.WEBSITE
import com.huddlz.app.data.Group
import com.huddlz.app.data.Huddl
import com.huddlz.app.data.Membership
import com.huddlz.app.ui.Confirm
import com.huddlz.app.ui.HuddlRow
import com.huddlz.app.ui.LoadMoreNearEnd
import com.huddlz.app.ui.Loading
import com.huddlz.app.ui.Message
import com.huddlz.app.ui.PicturePage
import com.huddlz.app.ui.PrimaryButton
import com.huddlz.app.ui.RoundButton
import com.huddlz.app.ui.SectionTitle
import com.huddlz.app.ui.Symbol
import com.huddlz.app.ui.extras
import com.huddlz.app.ui.paged
import com.huddlz.app.ui.share
import com.huddlz.app.ui.sideRoom

@Composable
fun GroupScreen(model: GroupViewModel, back: () -> Unit, signIn: () -> Unit, openHuddl: (String) -> Unit, moderate: @Composable (Group) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val group = state.group
    PicturePage(
        group?.imageUrl,
        group?.name,
        back,
        actions = {
            if (group != null) {
                RoundButton(R.drawable.ic_share, "Share") { context.share(group.name, "$WEBSITE/groups/${group.slug}") }
                moderate(group)
            }
        },
        bar = group?.let { { MembershipBar(state, it, model, signIn) } },
    ) { picture ->
        when {
            group != null -> Details(group, model, openHuddl, picture)
            state.error != null -> Box(Modifier.statusBarsPadding().padding(top = 48.dp)) {
                Message(R.drawable.ic_groups, "Couldn’t open this group", state.error.orEmpty(), "Try again", model::load)
            }
            else -> Loading(Modifier.statusBarsPadding())
        }
    }
}

@Composable
private fun Details(group: Group, model: GroupViewModel, openHuddl: (String) -> Unit, picture: @Composable () -> Unit) {
    val upcoming by model.upcoming.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    LoadMoreNearEnd(list, upcoming, model::loadMore)

    LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { picture() }
        item {
            Column(Modifier.padding(horizontal = sideRoom(20.dp), vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
                Text(group.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                group.location?.let { location ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Symbol(R.drawable.ic_location_on, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(location, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                group.description?.let { description ->
                    SectionTitle("About this group")
                    SelectionContainer { Text(description, style = MaterialTheme.typography.bodyLarge) }
                }
                SectionTitle("Upcoming huddlz")
            }
        }
        paged(
            upcoming,
            Huddl::id,
            "Couldn’t load upcoming huddlz",
            model::retryHuddlz,
            model::loadMore,
            empty = {
                Text("Nothing planned yet. Check back for the group’s next huddl.", Modifier.padding(horizontal = sideRoom(20.dp)), color = MaterialTheme.colorScheme.onSurfaceVariant)
            },
        ) { Box(Modifier.padding(horizontal = sideRoom())) { HuddlRow(it, showDay = true) { openHuddl(it.id) } } }
    }
}

@Composable
private fun MembershipBar(state: GroupState, group: Group, model: GroupViewModel, signIn: () -> Unit) {
    var leaving by rememberSaveable { mutableStateOf(false) }
    state.membershipError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
    when {
        !state.signedIn -> PrimaryButton("Sign in to join", Modifier.fillMaxWidth(), onClick = signIn)
        state.membership == Membership.None -> PrimaryButton("Join group", Modifier.fillMaxWidth(), busy = state.saving, onClick = model::join)
        state.membership == Membership.Owner -> Belongs("You own this group")
        state.membership == Membership.Member -> Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Belongs("You’re a member")
            TextButton({ leaving = true }, enabled = !state.saving) { Text("Leave group") }
        }
        state.membershipError != null -> TextButton(model::load) { Text("Try again") }
        else -> PrimaryButton("Join group", Modifier.fillMaxWidth(), enabled = false) {}
    }
    if (leaving) Confirm(
        "Leave ${group.name}?",
        "You’ll give up your spots and waitlist places in members-only huddlz.",
        "Leave group",
        "Stay",
        close = { leaving = false },
        act = model::leave,
    )
}

@Composable
private fun Belongs(text: String) = Row(Modifier.padding(vertical = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
    Symbol(R.drawable.ic_check_circle, Modifier.size(18.dp), tint = MaterialTheme.extras.success)
    Text(text, color = MaterialTheme.extras.success, style = MaterialTheme.typography.labelMedium)
}
