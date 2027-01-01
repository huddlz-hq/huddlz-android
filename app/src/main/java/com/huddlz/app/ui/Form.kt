package com.huddlz.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.huddlz.app.data.ApiException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class FormState(val busy: Boolean = false, val error: String? = null)

/** One thing a person asks for and waits on, such as signing in. */
class Form : ViewModel() {
    private val _state = MutableStateFlow(FormState())
    val state: StateFlow<FormState> = _state.asStateFlow()

    fun submit(done: () -> Unit, work: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.value = FormState(busy = true)
        viewModelScope.launch {
            try {
                work()
                _state.value = FormState()
                done()
            } catch (e: ApiException) {
                _state.value = FormState(error = e.message)
            }
        }
    }
}
