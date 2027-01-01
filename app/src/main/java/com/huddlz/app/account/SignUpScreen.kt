package com.huddlz.app.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.huddlz.app.data.Huddlz
import com.huddlz.app.ui.EmailField
import com.huddlz.app.ui.Form
import com.huddlz.app.ui.FormError
import com.huddlz.app.ui.Link
import com.huddlz.app.ui.NameField
import com.huddlz.app.ui.PasswordField
import com.huddlz.app.ui.PrimaryButton
import com.huddlz.app.ui.TitledPage
import com.huddlz.app.ui.openPage
import com.huddlz.app.ui.rememberPassword

@Composable
fun SignUpScreen(huddlz: Huddlz, back: () -> Unit, done: () -> Unit, signIn: () -> Unit) {
    val form = viewModel { Form() }
    val state by form.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val name = rememberTextFieldState()
    val email = rememberTextFieldState()
    val password = rememberPassword()
    var agreed by rememberSaveable { mutableStateOf(false) }
    val ready = agreed && name.text.isNotBlank() && email.text.isNotBlank() && password.text.length >= 8
    var joined by rememberSaveable { mutableStateOf(false) }
    val submit = { if (ready) form.submit({ joined = true }) { huddlz.signUp(name.text.toString(), email.text.toString(), password.text.toString()) } }

    if (joined) {
        TitledPage("Confirm your email", "We sent a link to ${email.text.trim()}. Open it, and you can RSVP and join groups.", done) {
            PrimaryButton("Start exploring", Modifier.fillMaxWidth(), onClick = done)
        }
    } else TitledPage("Create your account", "RSVP to huddlz and join groups near you.", back) {
        NameField(name)
        EmailField(email)
        PasswordField(password, isNew = true, hint = "At least 8 characters", submit = submit)
        Row(
            Modifier.fillMaxWidth().toggleable(agreed, role = Role.Checkbox) { agreed = it }.padding(vertical = 8.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Checkbox(agreed, null)
            Text(
                "I agree to the Terms of Service and Code of Conduct and acknowledge the Privacy Policy.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            listOf("Terms of Service" to "terms", "Code of Conduct" to "code-of-conduct", "Privacy Policy" to "privacy").forEach { (label, path) ->
                Link(label) { context.openPage("$WEBSITE/$path") }
            }
        }
        FormError(state)
        PrimaryButton("Create account", Modifier.fillMaxWidth(), ready, state.busy, submit)
        Link("Already have an account? Sign in", onClick = signIn)
    }
}
