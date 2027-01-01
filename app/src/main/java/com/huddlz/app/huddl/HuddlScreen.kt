package com.huddlz.app.huddl

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.net.toUri
import com.huddlz.app.R
import com.huddlz.app.account.WEBSITE
import com.huddlz.app.data.Attendance
import com.huddlz.app.data.Huddl
import com.huddlz.app.data.HuddlStatus
import com.huddlz.app.data.HuddlType
import com.huddlz.app.data.RsvpAction
import com.huddlz.app.ui.AttendanceLabel
import com.huddlz.app.ui.Cover
import com.huddlz.app.ui.DateStamp
import com.huddlz.app.ui.Loading
import com.huddlz.app.ui.Message
import com.huddlz.app.ui.Panel
import com.huddlz.app.ui.PrimaryButton
import com.huddlz.app.ui.Symbol
import com.huddlz.app.ui.Tag
import com.huddlz.app.ui.startDay
import com.huddlz.app.ui.timeRange

@Composable
fun HuddlScreen(model: HuddlViewModel, back: () -> Unit, signIn: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(model) {
        model.load()
        onPauseOrDispose {}
    }

    val huddl = state.huddl
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when {
                huddl != null -> Details(huddl)
                state.error != null -> Box(Modifier.statusBarsPadding().padding(top = 48.dp)) {
                    Message(R.drawable.ic_event_busy, "Couldn’t open this huddl", state.error.orEmpty(), "Try again", model::load)
                }
                else -> Loading(Modifier.statusBarsPadding())
            }
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), Arrangement.SpaceBetween) {
                RoundButton(R.drawable.ic_arrow_back, "Back", back)
                if (huddl != null) Actions(huddl)
            }
        }
        if (huddl != null) RsvpBar(state, huddl, signIn, model::changeRsvp)
    }
}

@Composable
private fun Details(huddl: Huddl) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Cover(huddl, Modifier.fillMaxWidth().aspectRatio(4f / 3f), initialSize = 120)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp), Arrangement.spacedBy(16.dp)) {
            Tag(huddl.type.label, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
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
                    }
                }
            }
            if (huddl.type != HuddlType.Online) {
                val address = huddl.address
                if (address == null) Place(R.drawable.ic_location_on, "Location to be announced")
                else Place(R.drawable.ic_location_on, huddl.venue.removeSuffix(" + online"), address.substringAfter(',', "").trim().ifEmpty { null }) {
                    context.open(Intent(Intent.ACTION_VIEW, "geo:0,0?q=${Uri.encode(address)}".toUri()), "No maps app found.")
                }
            }
            if (huddl.type != HuddlType.InPerson) {
                val link = huddl.joinLink
                if (link == null) Place(R.drawable.ic_videocam, "Online", if (huddl.takesRsvps()) "RSVP to see the link." else null)
                else Place(R.drawable.ic_videocam, "Join online", link.toUri().host) { context.openPage(link) }
            }
            huddl.group?.let { group ->
                Place(R.drawable.ic_groups, group.name, "Hosted by") { context.openPage("$WEBSITE/groups/${group.slug}") }
            }
            Text("About this huddl", Modifier.padding(top = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            SelectionContainer {
                Text(huddl.description ?: "The organizer hasn’t added a description yet.", style = MaterialTheme.typography.bodyLarge)
            }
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
private fun Place(icon: Int, title: String, detail: String? = null, onClick: (() -> Unit)? = null) = Panel(onClick = onClick) {
    Row(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
            Symbol(icon, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            detail?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
        }
        if (onClick != null) Symbol(R.drawable.ic_open_in_new, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Actions(huddl: Huddl) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RoundButton(R.drawable.ic_event, "Add to calendar") { context.open(calendarEntry(huddl), "No calendar app found.") }
        huddl.group?.let { group ->
            RoundButton(R.drawable.ic_share, "Share") {
                val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TITLE, huddl.title)
                    .putExtra(Intent.EXTRA_TEXT, "$WEBSITE/groups/${group.slug}/huddlz/${huddl.id}")
                context.startActivity(Intent.createChooser(share, null))
            }
        }
    }
}

@Composable
private fun RoundButton(icon: Int, description: String, onClick: () -> Unit) =
    IconButton(onClick, Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surface)) { Symbol(icon, description = description) }

/** Pinned under the page, so the RSVP stays in reach however far people read. */
@Composable
private fun RsvpBar(state: HuddlState, huddl: Huddl, signIn: () -> Unit, change: (RsvpAction) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
                state.rsvpError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                when {
                    huddl.attendance != Attendance.None -> Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        AttendanceLabel(huddl.attendance)
                        if (huddl.takesRsvps()) TextButton({ change(RsvpAction.Cancel) }, enabled = !state.savingRsvp) {
                            Text(if (huddl.attendance == Attendance.Waitlisted) "Leave waitlist" else "Cancel RSVP")
                        }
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
        }
    }
}

private fun calendarEntry(huddl: Huddl) = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
    .putExtra(CalendarContract.Events.TITLE, huddl.title)
    .putExtra(CalendarContract.Events.DESCRIPTION, huddl.description)
    .putExtra(CalendarContract.Events.EVENT_LOCATION, huddl.address)
    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, huddl.startsAt.toEpochMilli())
    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, huddl.endsAt.toEpochMilli())

private fun Context.openPage(url: String) = open(Intent(Intent.ACTION_VIEW, url.toUri()), "No browser found.")

private fun Context.open(intent: Intent, otherwise: String) = try {
    startActivity(intent)
} catch (_: ActivityNotFoundException) {
    Toast.makeText(this, otherwise, Toast.LENGTH_SHORT).show()
}
