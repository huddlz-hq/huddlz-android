package com.huddlz.app.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.huddlz.app.R
import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.ReportReason
import com.huddlz.app.data.Subject
import com.huddlz.app.ui.Form
import com.huddlz.app.ui.PrimaryButton
import com.huddlz.app.ui.RoundButton
import com.huddlz.app.ui.Symbol
import com.huddlz.app.ui.toast

private val Subject.person get() = if (this is Subject.Organizer) "the organizer" else "the group’s owner"
private val Subject.report get() = if (this is Subject.Organizer) "Report organizer" else "Report group"
private val Subject.block get() = if (this is Subject.Organizer) "Block organizer" else "Block group owner"

private enum class Step { Report, Block }

/** Reporting or blocking whoever is behind the page it sits on. */
@Composable
fun ModerationMenu(subject: Subject, huddlz: Huddlz, signIn: () -> Unit, blocked: () -> Unit) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableStateOf<Step?>(null) }
    val user by huddlz.user.collectAsStateWithLifecycle()

    Box {
        RoundButton(R.drawable.ic_more_vert, "More") { open = true }
        DropdownMenu(open, { open = false }) {
            val choose = { next: Step ->
                open = false
                if (user == null) signIn() else step = next
            }
            DropdownMenuItem({ Text(subject.report) }, { choose(Step.Report) }, leadingIcon = { Symbol(R.drawable.ic_flag) })
            DropdownMenuItem({ Text(subject.block) }, { choose(Step.Block) }, leadingIcon = { Symbol(R.drawable.ic_block) })
        }
    }
    when (step) {
        Step.Report -> ReportSheet(subject, close = { step = null }, send = { reason, details -> huddlz.report(subject, reason, details) })
        Step.Block -> BlockDialog(subject, close = { step = null }, block = { huddlz.block(subject) }) {
            step = null
            context.toast("Blocked. You won’t see huddlz they organize.")
            blocked()
        }
        null -> {}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportSheet(subject: Subject, close: () -> Unit, send: suspend (ReportReason, String) -> Unit) {
    val form = viewModel(key = "report") { Form() }
    val state by form.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var reason by rememberSaveable { mutableStateOf(ReportReason.Spam) }
    var details by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(close, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)), containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.imePadding().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            Text(subject.report, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            Text(
                "Only huddlz staff can review your report and see who sent it. We won’t notify ${subject.person} or send you updates about the outcome.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ReportReason.entries.forEach { choice ->
                Row(
                    Modifier.fillMaxWidth().selectable(reason == choice, role = Role.RadioButton) { reason = choice }.padding(vertical = 8.dp),
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterVertically,
                ) {
                    RadioButton(reason == choice, null)
                    Column {
                        Text(choice.label, style = MaterialTheme.typography.titleMedium)
                        Text(choice.detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            OutlinedTextField(
                details,
                { details = it },
                Modifier.fillMaxWidth(),
                label = { Text("Details (optional)") },
                minLines = 3,
                shape = MaterialTheme.shapes.small,
            )
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            PrimaryButton("Send report", Modifier.fillMaxWidth(), busy = state.busy) {
                form.submit(done = { close(); context.toast("Thanks. We’ve received your report.") }) { send(reason, details) }
            }
        }
    }
}

@Composable
private fun BlockDialog(subject: Subject, close: () -> Unit, block: suspend () -> Unit, done: () -> Unit) {
    val form = viewModel(key = "block") { Form() }
    val state by form.state.collectAsStateWithLifecycle()
    AlertDialog(
        close,
        title = { Text("${subject.block}?") },
        text = {
            Text(
                state.error
                    ?: "You won’t see huddlz they organize when you search or browse groups. They won’t be told. You can unblock them from your account.",
            )
        },
        confirmButton = {
            TextButton({ form.submit(done, block) }, enabled = !state.busy) { Text("Block", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } },
    )
}
