package com.huddlz.app.huddl

import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huddlz.app.R
import com.huddlz.app.account.WEBSITE
import com.huddlz.app.data.Attendance
import com.huddlz.app.data.Attendee
import com.huddlz.app.data.Huddl
import com.huddlz.app.data.HuddlStatus
import com.huddlz.app.data.HuddlType
import com.huddlz.app.data.HuddlUpdate
import com.huddlz.app.data.RsvpAction
import com.huddlz.app.ui.AttendanceLabel
import com.huddlz.app.ui.Avatar
import com.huddlz.app.ui.Confirm
import com.huddlz.app.ui.DateStamp
import com.huddlz.app.ui.Fact
import com.huddlz.app.ui.Loading
import com.huddlz.app.ui.Message
import com.huddlz.app.ui.Panel
import com.huddlz.app.ui.PicturePage
import com.huddlz.app.ui.PrimaryButton
import com.huddlz.app.ui.RoundButton
import com.huddlz.app.ui.SectionTitle
import com.huddlz.app.ui.StatusTag
import com.huddlz.app.ui.Tag
import com.huddlz.app.ui.open
import com.huddlz.app.ui.openPage
import com.huddlz.app.ui.share
import com.huddlz.app.ui.sideRoom
import com.huddlz.app.ui.startDay
import com.huddlz.app.ui.timeRange
import com.huddlz.app.ui.yourTime
import kotlinx.coroutines.delay

@Composable
fun HuddlScreen(model: HuddlViewModel, back: () -> Unit, signIn: () -> Unit, openGroup: (String) -> Unit, moderate: @Composable (Huddl) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(model) {
        model.load()
        onPauseOrDispose {}
    }

    val huddl = state.huddl
    PicturePage(
        huddl?.imageUrl,
        huddl?.group?.name ?: huddl?.title,
        back,
        actions = {
            if (huddl != null) {
                Actions(huddl)
                moderate(huddl)
            }
        },
        bar = huddl?.let { { Rsvp(state, it, signIn, model::changeRsvp) } },
    ) { picture ->
        when {
            huddl != null -> Details(state, huddl, openGroup, picture)
            state.error != null -> Box(Modifier.statusBarsPadding().padding(top = 48.dp)) {
                Message(R.drawable.ic_event_busy, "Couldn’t open this huddl", state.error.orEmpty(), "Try again", model::load)
            }
            else -> Loading(Modifier.statusBarsPadding())
        }
    }
}

@Composable
private fun Details(state: HuddlState, huddl: Huddl, openGroup: (String) -> Unit, picture: @Composable () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        picture()
        Column(Modifier.padding(horizontal = sideRoom(20.dp), vertical = 20.dp), Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusTag(huddl.status)
                Tag(huddl.type.label, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Text(huddl.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            when (huddl.status) {
                HuddlStatus.Cancelled -> Notice("This huddl has been cancelled", huddl.cancellationReason)
                HuddlStatus.Completed -> Notice("This huddl has ended")
                else -> {}
            }
            Panel {
                Row(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    DateStamp(huddl)
                    Column {
                        Text(huddl.startDay, style = MaterialTheme.typography.titleMedium)
                        Text(huddl.timeRange, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        huddl.yourTime()?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
            if (huddl.type != HuddlType.Online) {
                val address = huddl.address
                if (address == null) Fact(R.drawable.ic_location_on, "Location to be announced")
                else Fact(R.drawable.ic_location_on, huddl.venue.removeSuffix(" + online"), address.substringAfter(',', "").trim().ifEmpty { null }) {
                    context.open(Intent(Intent.ACTION_VIEW, "geo:0,0?q=${Uri.encode(address)}".toUri()), "No maps app found.")
                }
            }
            if (huddl.type != HuddlType.InPerson) {
                val link = huddl.joinLink
                if (link == null) Fact(R.drawable.ic_videocam, "Online", if (huddl.takesRsvps()) "RSVP to see the link." else null)
                else Fact(R.drawable.ic_videocam, "Join online", link.toUri().host) { context.openPage(link) }
            }
            huddl.group?.let { group ->
                Fact(R.drawable.ic_groups, "Hosted by ${group.name}", "See the group", R.drawable.ic_chevron_right) { openGroup(group.id) }
            }
            if (state.updates.isNotEmpty()) Updates(state.updates)
            SectionTitle("About this huddl")
            SelectionContainer {
                Text(huddl.description ?: "The organizer hasn’t added a description yet.", style = MaterialTheme.typography.bodyLarge)
            }
            People(state, huddl)
        }
    }
}

@Composable
private fun Updates(updates: List<HuddlUpdate>) {
    SectionTitle("Updates")
    updates.forEach { update ->
        Panel {
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
                Text(
                    "${update.author} · ${DateUtils.getRelativeTimeSpanString(update.sentAt.toEpochMilli())}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleSmall,
                )
                SelectionContainer { Text(update.body, style = MaterialTheme.typography.bodyLarge) }
            }
        }
    }
}

@Composable
private fun People(state: HuddlState, huddl: Huddl) {
    val people = state.people
    if (people == null) {
        if (huddl.attendance != Attendance.None || !huddl.takesRsvps()) return
        SectionTitle("Who’s going")
        Text(
            if (state.signedIn) "RSVP to see who’s going." else "Sign in and RSVP to see who’s going.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val (waiting, going) = people.partition { it.waitlisted }
    if (going.isNotEmpty()) {
        SectionTitle("Who’s going (${going.size})")
        Faces(going)
    }
    if (waiting.isNotEmpty()) {
        SectionTitle("On the waitlist (${waiting.size})")
        Faces(waiting)
    }
}

@Composable
private fun Faces(people: List<Attendee>) = LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    items(people, key = { it.id }) { person ->
        Column(Modifier.width(72.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
            Avatar(person.name, person.pictureUrl)
            Text(person.name, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Notice(title: String, detail: String? = null) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun Actions(huddl: Huddl) {
    val context = LocalContext.current
    RoundButton(R.drawable.ic_event, "Add to calendar") { context.open(calendarEntry(huddl), "No calendar app found.") }
    huddl.group?.let { group ->
        RoundButton(R.drawable.ic_share, "Share") { context.share(huddl.title, "$WEBSITE/groups/${group.slug}/huddlz/${huddl.id}") }
    }
}

@Composable
private fun Rsvp(state: HuddlState, huddl: Huddl, signIn: () -> Unit, changeRsvp: (RsvpAction) -> Unit) {
    // Each answer puts a different button in the same spot, where the second tap of a double tap would land.
    var settled by remember(huddl.attendance, state.full) { mutableStateOf(false) }
    LaunchedEffect(huddl.attendance, state.full) {
        delay(600)
        settled = true
    }
    val change = { action: RsvpAction -> if (settled) changeRsvp(action) }
    state.rsvpError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
    when {
        huddl.attendance != Attendance.None -> Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            val (leave, warning) = if (huddl.attendance == Attendance.Waitlisted) "Leave waitlist" to "You’ll lose your place in line."
            else "Cancel RSVP" to "Your spot goes to someone else if there’s a waitlist."
            var leaving by rememberSaveable { mutableStateOf(false) }
            AttendanceLabel(huddl.attendance)
            if (huddl.takesRsvps()) TextButton({ leaving = settled }, enabled = !state.savingRsvp) { Text(leave) }
            if (leaving) Confirm("$leave?", warning, leave, "Keep it", close = { leaving = false }) { change(RsvpAction.Cancel) }
        }
        !huddl.takesRsvps() -> Text("RSVPs are closed for this huddl.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        !state.signedIn -> PrimaryButton("Sign in to RSVP", Modifier.fillMaxWidth(), onClick = signIn)
        state.full -> {
            Text("This huddl is full.", style = MaterialTheme.typography.titleMedium)
            PrimaryButton("Join waitlist", Modifier.fillMaxWidth(), busy = state.savingRsvp) { change(RsvpAction.JoinWaitlist) }
        }
        else -> PrimaryButton("RSVP", Modifier.fillMaxWidth(), busy = state.savingRsvp) { change(RsvpAction.Rsvp) }
    }
}

private fun calendarEntry(huddl: Huddl) = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
    .putExtra(CalendarContract.Events.TITLE, huddl.title)
    .putExtra(CalendarContract.Events.DESCRIPTION, huddl.description)
    .putExtra(CalendarContract.Events.EVENT_LOCATION, huddl.address)
    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, huddl.startsAt.toEpochMilli())
    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, huddl.endsAt.toEpochMilli())
