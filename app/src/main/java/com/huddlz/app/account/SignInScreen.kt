package com.huddlz.app.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.huddlz.app.data.Huddlz
import com.huddlz.app.ui.EmailField
import com.huddlz.app.ui.Form
import com.huddlz.app.ui.FormError
import com.huddlz.app.ui.Link
import com.huddlz.app.ui.PasswordField
import com.huddlz.app.ui.PrimaryButton
import com.huddlz.app.ui.TitledPage
import com.huddlz.app.ui.rememberPassword

@Composable
fun SignInScreen(huddlz: Huddlz, back: () -> Unit, done: () -> Unit, resetPassword: () -> Unit, signUp: () -> Unit) {
    val form = viewModel { Form() }
    val state by form.state.collectAsStateWithLifecycle()
    val email = rememberTextFieldState()
    val password = rememberPassword()
    val ready = email.text.isNotBlank() && password.text.isNotEmpty()
    val submit = { if (ready) form.submit(done) { huddlz.signIn(email.text.toString(), password.text.toString()) } }

    TitledPage("Sign in", "RSVP, join groups, and keep track of your huddlz.", back) {
        EmailField(email)
        PasswordField(password, submit = submit)
        FormError(state)
        PrimaryButton("Sign in", Modifier.fillMaxWidth(), ready, state.busy, submit)
        Column {
            Link("Forgot password?", onClick = resetPassword)
            Link("New here? Create an account", onClick = signUp)
        }
    }
}
