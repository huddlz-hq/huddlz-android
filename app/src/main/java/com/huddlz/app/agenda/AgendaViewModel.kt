package com.huddlz.app.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.huddlz.app.data.ApiException
import com.huddlz.app.data.Huddl
import com.huddlz.app.data.Huddlz
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AgendaDay(val date: LocalDate, val huddlz: List<Huddl>)

data class AgendaState(
    val signedIn: Boolean = false,
    /** Null until the agenda has loaded once. */
    val days: List<AgendaDay>? = null,
    val refreshing: Boolean = false,
    val error: String? = null,
)

class AgendaViewModel(private val huddlz: Huddlz) : ViewModel() {
    private val _state = MutableStateFlow(AgendaState(signedIn = huddlz.user.value != null))
    val state: StateFlow<AgendaState> = _state.asStateFlow()
    private var loading: Job? = null

    init {
        viewModelScope.launch {
            huddlz.user.map { it?.id }.distinctUntilChanged().drop(1).collect { user ->
                loading?.cancel()
                _state.value = AgendaState(signedIn = user != null)
                load()
            }
        }
    }

    /** Runs each time the agenda comes into view, so it has RSVPs made here and on the website. */
    fun load(refreshing: Boolean = false) {
        if (!_state.value.signedIn) return
        loading?.cancel()
        loading = viewModelScope.launch {
            _state.update { it.copy(refreshing = refreshing, error = null) }
            try {
                val days = byDay(huddlz.agenda())
                _state.update { it.copy(days = days, refreshing = false) }
            } catch (e: ApiException) {
                _state.update { it.copy(refreshing = false, error = e.message) }
            }
        }
    }

    /** Each huddl's day is the one in its own time zone, so a date can come up twice. */
    private fun byDay(huddlz: List<Huddl>): List<AgendaDay> = huddlz.fold(emptyList()) { days, huddl ->
        val date = huddl.startsAt.atZone(huddl.zone).toLocalDate()
        val last = days.lastOrNull()
        if (last != null && last.date == date) days.dropLast(1) + last.copy(huddlz = last.huddlz + huddl)
        else days + AgendaDay(date, listOf(huddl))
    }
}
