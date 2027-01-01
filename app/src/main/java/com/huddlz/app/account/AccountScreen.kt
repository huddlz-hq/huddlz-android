package com.huddlz.app.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.huddlz.app.R
import com.huddlz.app.data.User
import com.huddlz.app.ui.Header
import com.huddlz.app.ui.Message
import com.huddlz.app.ui.Panel
import com.huddlz.app.ui.Symbol
import kotlinx.coroutines.launch

const val WEBSITE = "https://huddlz.com"

@Composable
fun AccountScreen(user: User?, sessionExpired: Boolean, signIn: () -> Unit, signOut: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        Header("Account")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(16.dp)) {
            if (user == null) {
                Message(
                    R.drawable.ic_person,
                    if (sessionExpired) "Your session has expired" else "Find your people",
                    "Sign in to RSVP and keep track of your huddlz.",
                    "Sign in",
                    signIn,
                )
            } else {
                Identity(user)
            }
            Links()
            if (user != null) {
                OutlinedButton({ scope.launch { signOut() } }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Sign out") }
            }
        }
    }
}

@Composable
private fun Identity(user: User) = Panel {
    Row(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        val name = user.displayName?.ifBlank { null }
        Box(Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), Alignment.Center) {
            Text((name ?: user.email).take(1).uppercase(), color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.titleLarge)
            AsyncImage(user.avatarUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Column {
            name?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
            Text(user.email, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Links() {
    val browser = LocalUriHandler.current
    val pages = listOf("Help" to "help", "Privacy Policy" to "privacy", "Terms of Service" to "terms", "Code of Conduct" to "code-of-conduct")
    Panel {
        pages.forEachIndexed { index, (label, path) ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().clickable { browser.openUri("$WEBSITE/$path") }.padding(16.dp),
                Arrangement.SpaceBetween,
                Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                Symbol(R.drawable.ic_open_in_new, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
