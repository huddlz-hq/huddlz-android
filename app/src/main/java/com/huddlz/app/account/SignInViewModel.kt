package com.huddlz.app.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.huddlz.app.data.ApiException
import com.huddlz.app.data.Huddlz
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SignInState(val busy: Boolean = false, val error: String? = null)

class SignInViewModel(private val huddlz: Huddlz) : ViewModel() {
    private val _state = MutableStateFlow(SignInState())
    val state: StateFlow<SignInState> = _state.asStateFlow()

    fun signIn(email: String, password: String, onSignedIn: () -> Unit) {
        if (_state.value.busy || email.isBlank() || password.isEmpty()) return
        _state.value = SignInState(busy = true)
        viewModelScope.launch {
            try {
                huddlz.signIn(email, password)
                _state.value = SignInState()
                onSignedIn()
            } catch (e: ApiException) {
                _state.value = SignInState(error = e.message)
            }
        }
    }
}
