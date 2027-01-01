package com.huddlz.app.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huddlz.app.R
import com.huddlz.app.ui.PrimaryButton
import com.huddlz.app.ui.Symbol

@Composable
fun SignInScreen(model: SignInViewModel, done: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val browser = LocalUriHandler.current
    val email = rememberTextFieldState()
    // Not kept with the screen's saved state, which would write the password to disk.
    val password = remember { TextFieldState() }
    var showPassword by remember { mutableStateOf(false) }
    val submit = { model.signIn(email.text.toString(), password.text.toString(), done) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()),
    ) {
        IconButton(done, Modifier.padding(4.dp)) { Symbol(R.drawable.ic_close, description = "Close") }
        Column(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(16.dp)) {
            Text("Welcome back", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
            Text("Sign in to RSVP and see your agenda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                email,
                Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress + ContentType.Username },
                label = { Text("Email") },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                shape = MaterialTheme.shapes.small,
            )
            OutlinedSecureTextField(
                password,
                Modifier.fillMaxWidth().semantics { contentType = ContentType.Password },
                label = { Text("Password") },
                trailingIcon = {
                    IconButton({ showPassword = !showPassword }) {
                        Symbol(
                            if (showPassword) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                            description = if (showPassword) "Hide password" else "Show password",
                        )
                    }
                },
                textObfuscationMode = if (showPassword) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
                onKeyboardAction = { submit() },
                shape = MaterialTheme.shapes.small,
            )
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            PrimaryButton("Sign in", Modifier.fillMaxWidth(), enabled = email.text.isNotBlank() && password.text.isNotEmpty(), busy = state.busy, onClick = submit)
            Column {
                TextButton({ browser.openUri("$WEBSITE/reset") }) { Text("Forgot password?") }
                TextButton({ browser.openUri("$WEBSITE/register") }) { Text("New here? Create an account on huddlz.com") }
            }
        }
    }
}
