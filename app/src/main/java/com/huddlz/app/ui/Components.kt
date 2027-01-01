package com.huddlz.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.huddlz.app.R
import com.huddlz.app.data.Attendance
import com.huddlz.app.data.Huddl
import com.huddlz.app.data.HuddlStatus
import kotlinx.coroutines.flow.Flow

/** Room at the sides, so lines of text and pictures stay a comfortable width on a wide screen and clear of a camera. */
@Composable
fun sideRoom(least: Dp = 16.dp): Dp = with(LocalDensity.current) {
    val edges = WindowInsets.safeDrawing
    val edge = maxOf(edges.getLeft(this, LayoutDirection.Ltr), edges.getRight(this, LayoutDirection.Ltr)).toDp()
    maxOf(least + edge, (LocalWindowInfo.current.containerSize.width.toDp() - 640.dp) / 2)
}

/** Keeps buttons at the edge of the screen clear of a camera. */
@Composable
fun Modifier.clearOfSides() = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))

@Composable
private fun screenHeight(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }

/** Such as a phone on its side. */
@Composable
fun isShortScreen() = screenHeight() < 480.dp

/** The colored band a tab opens with. On a short screen it takes one line. */
@Composable
fun Header(title: String, content: (@Composable () -> Unit)? = null) {
    val band = Modifier.fillMaxWidth().background(MaterialTheme.extras.header).statusBarsPadding()
        .padding(horizontal = sideRoom(20.dp)).padding(top = 14.dp, bottom = 16.dp)
    val heading = @Composable {
        Text(title, Modifier.semantics { heading() }, color = MaterialTheme.extras.onHeader, style = MaterialTheme.typography.headlineLarge)
    }
    if (isShortScreen()) Row(band, Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
        heading()
        content?.invoke()
    } else Column(band, Arrangement.spacedBy(14.dp)) {
        heading()
        content?.invoke()
    }
}

@Composable
fun Symbol(@DrawableRes icon: Int, modifier: Modifier = Modifier, description: String? = null, tint: Color = MaterialTheme.colorScheme.onSurface) =
    Icon(painterResource(icon), description, modifier, tint)

private val Huddl.coverName get() = group?.name ?: title

/** A picture over the yellow initial the website shows without one. */
@Composable
fun Cover(imageUrl: String?, name: String, modifier: Modifier = Modifier, initialSize: Int) {
    Box(modifier.background(Sunflower).clearAndSetSemantics {}, Alignment.Center) {
        Text(
            name.take(1).lowercase(),
            color = Ink,
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = initialSize.sp, lineHeight = initialSize.sp),
        )
        AsyncImage(imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** A cover across the top of a card or page. Without a picture there is little to see, so it takes less room. */
@Composable
fun WideCover(imageUrl: String?, name: String, ratio: Float, plain: Dp) = BoxWithConstraints {
    val height = if (imageUrl == null) plain else minOf(maxWidth / ratio, screenHeight() * 0.45f)
    Cover(imageUrl, name, Modifier.fillMaxWidth().height(height), initialSize = 72)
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

@Composable
fun StatusTag(status: HuddlStatus) {
    when (status) {
        HuddlStatus.InProgress -> Tag("Live now", Alert, Color.White)
        HuddlStatus.Cancelled -> Tag("Cancelled", Ink, Color.White)
        else -> {}
    }
}

/** A huddl as Discover lists it. Without a picture it is only as tall as its words. */
@Composable
fun HuddlCard(huddl: Huddl, onClick: () -> Unit) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Panel(onClick = onClick) {
        if (huddl.imageUrl != null) Box {
            WideCover(huddl.imageUrl, huddl.coverName, ratio = 2f, plain = 0.dp)
            DateStamp(huddl, Modifier.padding(12.dp))
            Row(Modifier.align(Alignment.TopEnd).padding(12.dp), Arrangement.spacedBy(6.dp)) {
                StatusTag(huddl.status)
                Tag(huddl.type.label)
            }
        }
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp)) {
            if (huddl.imageUrl == null) DateStamp(huddl)
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                if (huddl.imageUrl == null) StatusTag(huddl.status)
                huddl.group?.let { Text(it.name, color = quiet, style = MaterialTheme.typography.titleSmall) }
                Text(huddl.title, style = MaterialTheme.typography.titleLarge)
                Text(huddl.startDayAndTime, color = quiet, style = MaterialTheme.typography.bodyMedium)
                huddl.yourTime()?.let { Text(it, color = quiet, style = MaterialTheme.typography.bodyMedium) }
                Text(huddl.venue, color = quiet, style = MaterialTheme.typography.bodyMedium)
                AttendanceLabel(huddl.attendance)
            }
        }
    }
}

/** A huddl in a compact list. Its day is left out under a heading that already names it. */
@Composable
fun HuddlRow(huddl: Huddl, showDay: Boolean = false, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Row(Modifier.padding(12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Cover(huddl.imageUrl, huddl.coverName, Modifier.size(84.dp).clip(MaterialTheme.shapes.small), initialSize = 40)
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Text(if (showDay) huddl.startDayAndTime else huddl.startTime, style = MaterialTheme.typography.titleSmall)
                Text(huddl.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(huddl.venue, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                AttendanceLabel(huddl.attendance)
            }
        }
    }
}

/** A person's picture over their initial. */
@Composable
fun Avatar(name: String, pictureUrl: String?, size: Dp = 56.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer).clearAndSetSemantics {}, Alignment.Center) {
        Text(name.take(1).uppercase(), color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.titleLarge)
        AsyncImage(pictureUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** One thing worth knowing, and where tapping it goes. */
@Composable
fun Fact(@DrawableRes icon: Int, title: String, detail: String? = null, @DrawableRes goes: Int = R.drawable.ic_open_in_new, onClick: (() -> Unit)? = null) =
    Panel(onClick = onClick) {
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
                Symbol(icon, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                detail?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
            }
            if (onClick != null) Symbol(goes, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

/** A quiet button that lines up with the text around it. */
@Composable
fun Link(text: String, color: Color = MaterialTheme.colorScheme.onSurface, enabled: Boolean = true, onClick: () -> Unit) =
    TextButton(onClick, enabled = enabled, contentPadding = PaddingValues(vertical = 12.dp)) { Text(text, color = color, style = MaterialTheme.typography.titleSmall) }

/** Goes back to the top of a list when its tab is tapped again. */
@Composable
fun ScrollToTop(list: LazyListState, tabTaps: Flow<Unit>) = LaunchedEffect(list) { tabTaps.collect { list.animateScrollToItem(0) } }

@Composable
fun SectionTitle(text: String) =
    Text(text, Modifier.padding(top = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)

/** A button that stays readable on top of a picture. */
@Composable
fun RoundButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) =
    IconButton(onClick, Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surface)) { Symbol(icon, description = description) }

/** A page that opens with a picture behind the status bar, and keeps its main action in reach at the bottom. */
@Composable
fun PicturePage(
    imageUrl: String?,
    name: String?,
    back: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    bar: (@Composable ColumnScope.() -> Unit)?,
    content: @Composable (picture: @Composable () -> Unit) -> Unit,
) {
    val page = MaterialTheme.colorScheme.background
    var pictureBottom by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var buttonsBottom by remember { mutableFloatStateOf(0f) }
    // Day's dark clock already reads well on the plain yellow cover.
    val shade = if (imageUrl == null && !isSystemInDarkTheme()) Color.Transparent else page.copy(alpha = 0.8f)
    val pastPicture by remember { derivedStateOf { pictureBottom <= buttonsBottom } }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            content {
                Box(Modifier.onGloballyPositioned { pictureBottom = it.boundsInRoot().bottom }) {
                    WideCover(imageUrl, name.orEmpty(), ratio = 4f / 3f, plain = 200.dp)
                }
                DisposableEffect(Unit) { onDispose { pictureBottom = 0f } }
            }
            Row(
                // Keeps the clock readable over any picture, and the buttons off the words once the picture has scrolled away.
                Modifier.fillMaxWidth()
                    .background(if (pastPicture) SolidColor(page) else Brush.verticalGradient(listOf(shade, Color.Transparent)))
                    .onGloballyPositioned { buttonsBottom = it.boundsInRoot().bottom }
                    .statusBarsPadding().clearOfSides().padding(8.dp),
            ) {
                RoundButton(R.drawable.ic_arrow_back, "Back", back)
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
            }
        }
        if (bar != null) Surface(color = MaterialTheme.colorScheme.surface) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = sideRoom(20.dp), vertical = 12.dp),
                    Arrangement.spacedBy(8.dp),
                    content = bar,
                )
            }
        }
    }
}

@Composable
fun SearchField(text: String, prompt: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    TextField(
        text,
        onChange,
        Modifier.fillMaxWidth(),
        placeholder = { Text(prompt) },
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

/** Asks for the next page as the end of the list comes near. */
@Composable
fun LoadMoreNearEnd(list: LazyListState, shown: Paged<*>, loadMore: () -> Unit) {
    val nearEnd by remember { derivedStateOf { list.layoutInfo.run { (visibleItemsInfo.lastOrNull()?.index ?: 0) >= totalItemsCount - 4 } } }
    LaunchedEffect(nearEnd, shown.next, shown.moreFailed) {
        if (nearEnd && !shown.moreFailed) loadMore()
    }
}

/** Everything a growing list can show: its rows, or why there are none. */
fun <T> LazyListScope.paged(
    shown: Paged<T>,
    key: (T) -> Any,
    failure: String,
    retry: () -> Unit,
    loadMore: () -> Unit,
    empty: @Composable () -> Unit,
    row: @Composable (T) -> Unit,
) {
    when {
        shown.loading -> item { Loading() }
        shown.items.isEmpty() && shown.error != null -> item { Message(R.drawable.ic_cloud_off, failure, shown.error, "Try again", retry) }
        shown.items.isEmpty() -> item { empty() }
        else -> {
            shown.error?.let { error ->
                item { Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
            items(shown.items, key) { row(it) }
            if (shown.loadingMore) item { Loading() }
            if (shown.moreFailed) item {
                Box(Modifier.fillMaxWidth(), Alignment.Center) { OutlinedButton(loadMore) { Text("Try loading more again") } }
            }
        }
    }
}

/** Asks before giving something up. */
@Composable
fun Confirm(title: String, text: String, yes: String, no: String, close: () -> Unit, act: () -> Unit) = AlertDialog(
    close,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton({ close(); act() }) { Text(yes, color = MaterialTheme.colorScheme.error) } },
    dismissButton = { TextButton(close) { Text(no) } },
)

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
