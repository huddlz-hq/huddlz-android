package com.huddlz.app.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huddlz.app.R
import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.User
import com.huddlz.app.ui.Avatar
import com.huddlz.app.ui.Header
import com.huddlz.app.ui.Link
import com.huddlz.app.ui.Message
import com.huddlz.app.ui.Panel
import com.huddlz.app.ui.Symbol
import com.huddlz.app.ui.openPage
import com.huddlz.app.ui.sideRoom
import kotlinx.coroutines.launch

const val WEBSITE = "https://huddlz.com"

@Composable
fun AccountScreen(
    huddlz: Huddlz,
    signIn: () -> Unit,
    signUp: () -> Unit,
    editName: () -> Unit,
    blockedPeople: () -> Unit,
    deleteAccount: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by huddlz.user.collectAsStateWithLifecycle()
    val expired by huddlz.sessionExpired.collectAsStateWithLifecycle()
    val pages = listOf("Help" to "help", "Privacy Policy" to "privacy", "Terms of Service" to "terms", "Code of Conduct" to "code-of-conduct")

    Column(Modifier.fillMaxSize()) {
        Header("Account")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = sideRoom(), vertical = 16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            when (val person = user) {
                null -> {
                    Message(
                        R.drawable.ic_person,
                        if (expired) "Your session has expired" else "Find your people",
                        "Sign in to RSVP, join groups, and keep track of your huddlz.",
                        "Sign in",
                        signIn,
                    )
                    Link("New here? Create an account", onClick = signUp)
                }
                else -> {
                    Identity(person)
                    Rows(R.drawable.ic_chevron_right, listOf("Edit display name" to editName, "Blocked people" to blockedPeople))
                }
            }
            Rows(R.drawable.ic_open_in_new, pages.map { (label, path) -> label to { context.openPage("$WEBSITE/$path") } })
            if (user != null) {
                OutlinedButton({ scope.launch { huddlz.signOut() } }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Sign out", color = MaterialTheme.colorScheme.onSurface) }
                Link("Delete account", MaterialTheme.colorScheme.error, onClick = deleteAccount)
            }
        }
    }
}

@Composable
private fun Identity(user: User) = Panel {
    Row(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        val name = user.displayName?.ifBlank { null }
        Avatar(name ?: user.email, user.avatarUrl)
        Column {
            name?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
            Text(user.email, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Rows(goes: Int, rows: List<Pair<String, () -> Unit>>) = Panel {
    rows.forEachIndexed { index, (label, open) ->
        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Symbol(goes, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
