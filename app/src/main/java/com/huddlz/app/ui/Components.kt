package com.huddlz.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.huddlz.app.R
import com.huddlz.app.data.Attendance
import com.huddlz.app.data.Huddl
import com.huddlz.app.data.HuddlStatus

/** The colored band a tab opens with. */
@Composable
fun Header(title: String, content: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.extras.header).statusBarsPadding().padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(title, Modifier.semantics { heading() }, color = MaterialTheme.extras.onHeader, style = MaterialTheme.typography.headlineLarge)
        content()
    }
}

@Composable
fun Symbol(@DrawableRes icon: Int, modifier: Modifier = Modifier, description: String? = null, tint: Color = MaterialTheme.colorScheme.onSurface) =
    Icon(painterResource(icon), description, modifier, tint)

/** The huddl's picture over the yellow initial the website shows without one. */
@Composable
fun Cover(huddl: Huddl, modifier: Modifier = Modifier, initialSize: Int = 72) {
    Box(modifier.background(Sunflower).clearAndSetSemantics {}, Alignment.Center) {
        Text(
            (huddl.group?.name ?: huddl.title).take(1).lowercase(),
            color = Ink,
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = initialSize.sp, lineHeight = initialSize.sp),
        )
        AsyncImage(huddl.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
fun DateStamp(huddl: Huddl, modifier: Modifier = Modifier) {
    Column(
        modifier.size(54.dp, 58.dp).clip(RoundedCornerShape(14.dp)).background(Sunflower).clearAndSetSemantics {},
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        Text(huddl.startMonth, color = Ink, style = MaterialTheme.typography.labelSmall)
        Text(huddl.startDayOfMonth, color = Ink, style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, lineHeight = 26.sp))
    }
}

@Composable
fun Tag(text: String, background: Color = Color.White, color: Color = Ink) = Text(
    text,
    Modifier.clip(CircleShape).background(background).padding(horizontal = 12.dp, vertical = 6.dp),
    color = color,
    style = MaterialTheme.typography.labelMedium,
)

@Composable
fun AttendanceLabel(attendance: Attendance) {
    if (attendance == Attendance.None) return
    val going = attendance == Attendance.Going
    val color = if (going) MaterialTheme.extras.success else MaterialTheme.extras.warn
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Symbol(if (going) R.drawable.ic_check_circle else R.drawable.ic_schedule, Modifier.size(18.dp), tint = color)
        Text(if (going) "Going" else "On the waitlist", color = color, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick == null) Card(modifier.fillMaxWidth(), colors = colors, border = border) { content() }
    else Card(onClick, modifier.fillMaxWidth(), colors = colors, border = border) { content() }
}

/** A huddl as Discover lists it. */
@Composable
fun HuddlCard(huddl: Huddl, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Box {
            Cover(huddl, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            DateStamp(huddl, Modifier.padding(12.dp))
            Row(Modifier.align(Alignment.TopEnd).padding(12.dp), Arrangement.spacedBy(6.dp)) {
                when (huddl.status) {
                    HuddlStatus.InProgress -> Tag("Live now", Alert, Color.White)
                    HuddlStatus.Cancelled -> Tag("Cancelled", Ink, Color.White)
                    else -> {}
                }
                Tag(huddl.type.label)
            }
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 18.dp), Arrangement.spacedBy(6.dp)) {
            huddl.group?.let { Text(it.name, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall) }
            Text(huddl.title, style = MaterialTheme.typography.titleLarge)
            Text(huddl.startDayAndTime, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Text(huddl.venue, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            AttendanceLabel(huddl.attendance)
        }
    }
}

/** A huddl under a heading that already names its day. */
@Composable
fun HuddlRow(huddl: Huddl, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Row(Modifier.padding(12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Cover(huddl, Modifier.size(84.dp).clip(MaterialTheme.shapes.small), initialSize = 40)
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Text(huddl.startTime, style = MaterialTheme.typography.titleSmall)
                Text(huddl.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(huddl.venue, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                AttendanceLabel(huddl.attendance)
            }
        }
    }
}

@Composable
fun Loading(modifier: Modifier = Modifier) =
    Box(modifier.fillMaxWidth().padding(vertical = 64.dp), Alignment.Center) { CircularProgressIndicator() }

/** What a page says when it has nothing to list, and the way on from there. */
@Composable
fun Message(@DrawableRes icon: Int, title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 56.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), Alignment.Center) {
            Symbol(icon, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Text(title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (action != null) PrimaryButton(action, Modifier.padding(top = 10.dp), onClick = onAction)
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false, onClick: () -> Unit) {
    Button(onClick, modifier.heightIn(min = 52.dp), enabled = enabled && !busy) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
        }
        Text(text)
    }
}
