package com.huddlz.app.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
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
import com.huddlz.app.ui.rememberPassword

@Composable
fun ResetPasswordScreen(huddlz: Huddlz, back: () -> Unit) {
    val form = viewModel { Form() }
    val state by form.state.collectAsStateWithLifecycle()
    val email = rememberTextFieldState()
    var sent by rememberSaveable { mutableStateOf(false) }

    if (sent) TitledPage("Check your email", "If ${email.text.trim()} has an account, a link to choose a new password is on its way. Then come back here to sign in.", back) {
        PrimaryButton("Back to sign in", Modifier.fillMaxWidth(), onClick = back)
    } else TitledPage("Reset your password", "We’ll email you a link to choose a new one on huddlz.com.", back) {
        EmailField(email, ImeAction.Done)
        FormError(state)
        PrimaryButton("Send reset link", Modifier.fillMaxWidth(), email.text.isNotBlank(), state.busy) {
            form.submit({ sent = true }) { huddlz.resetPassword(email.text.toString()) }
        }
    }
}

@Composable
fun DisplayNameScreen(huddlz: Huddlz, back: () -> Unit, done: () -> Unit) {
    val form = viewModel { Form() }
    val state by form.state.collectAsStateWithLifecycle()
    val current = huddlz.user.collectAsStateWithLifecycle().value?.displayName.orEmpty()
    val name = rememberTextFieldState(current)
    val typed = name.text.trim().toString()

    TitledPage("Edit display name", "This is how others see you on huddlz.", back) {
        NameField(name, ImeAction.Done)
        FormError(state)
        PrimaryButton("Save name", Modifier.fillMaxWidth(), typed.isNotEmpty() && typed != current, state.busy) {
            form.submit(done) { huddlz.saveDisplayName(typed) }
        }
    }
}

@Composable
fun DeleteAccountScreen(huddlz: Huddlz, back: () -> Unit, done: () -> Unit) {
    val form = viewModel { Form() }
    val state by form.state.collectAsStateWithLifecycle()
    val password = rememberPassword()
    val submit = { if (password.text.isNotEmpty()) form.submit(done) { huddlz.deleteAccount(password.text.toString()) } }

    TitledPage("Delete your account?", "This can’t be undone.", back) {
        Text(
            "Your name, email, photo, and API keys are removed, and you leave your groups and give up your upcoming RSVPs. " +
                "Groups you own are archived and their upcoming huddlz cancelled. Archived groups keep their name, description, photos, " +
                "and past huddlz for members. Past huddlz show you as “Deleted member.” Enter your password to confirm.",
        )
        PasswordField(password, submit = submit)
        FormError(state)
        Button(
            submit,
            Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = password.text.isNotEmpty() && !state.busy,
            colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError),
        ) { Text(if (state.busy) "Deleting…" else "Delete account") }
        Link("Keep my account", enabled = !state.busy, onClick = back)
    }
}
