package com.huddlz.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.huddlz.app.R

/** A page that is about one task, with a way back. */
@Composable
fun TitledPage(title: String, subtitle: String, back: () -> Unit, scrolls: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)) {
        Column(Modifier.fillMaxWidth().background(MaterialTheme.extras.header).statusBarsPadding().padding(bottom = 20.dp)) {
            IconButton(back, Modifier.clearOfSides().padding(4.dp)) { Symbol(R.drawable.ic_arrow_back, description = "Back", tint = MaterialTheme.extras.onHeader) }
            Column(Modifier.padding(horizontal = sideRoom(24.dp)), Arrangement.spacedBy(6.dp)) {
                Text(title, Modifier.semantics { heading() }, color = MaterialTheme.extras.onHeader, style = MaterialTheme.typography.headlineLarge)
                Text(subtitle, color = MaterialTheme.extras.onHeader)
            }
        }
        Column(Modifier.padding(horizontal = sideRoom(24.dp), vertical = 20.dp), Arrangement.spacedBy(16.dp), content = content)
    }
}

/** Why it didn't work, scrolled out from behind the keyboard. */
@Composable
fun FormError(state: FormState) {
    val error = state.error ?: return
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(error) { view.bringIntoView() }
    Text(error, Modifier.bringIntoViewRequester(view), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun NameField(name: TextFieldState, next: ImeAction = ImeAction.Next) = OutlinedTextField(
    name,
    Modifier.fillMaxWidth(),
    label = { Text("Display name") },
    lineLimits = TextFieldLineLimits.SingleLine,
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = next),
    shape = MaterialTheme.shapes.small,
)

@Composable
fun EmailField(email: TextFieldState, next: ImeAction = ImeAction.Next) = OutlinedTextField(
    email,
    Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress + ContentType.Username },
    label = { Text("Email") },
    lineLimits = TextFieldLineLimits.SingleLine,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = next),
    shape = MaterialTheme.shapes.small,
)

/** Not kept with a screen's saved state, which would write the password to disk. */
@Composable
fun rememberPassword() = remember { TextFieldState() }

@Composable
fun PasswordField(password: TextFieldState, isNew: Boolean = false, hint: String? = null, submit: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedSecureTextField(
        password,
        Modifier.fillMaxWidth().semantics { contentType = if (isNew) ContentType.NewPassword else ContentType.Password },
        label = { Text("Password") },
        supportingText = hint?.let { { Text(it) } },
        trailingIcon = {
            IconButton({ visible = !visible }) {
                Symbol(if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility, description = if (visible) "Hide password" else "Show password")
            }
        },
        textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
        onKeyboardAction = { submit() },
        shape = MaterialTheme.shapes.small,
    )
}
