package com.huddlz.app.huddl

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.huddlz.app.data.ApiException
import com.huddlz.app.data.Attendance
import com.huddlz.app.data.Attendee
import com.huddlz.app.data.Huddl
import com.huddlz.app.data.HuddlUpdate
import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.RsvpAction
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HuddlState(
    val huddl: Huddl? = null,
    /** Why the page isn't here. */
    val error: String? = null,
    val signedIn: Boolean = false,
    val savingRsvp: Boolean = false,
    /** An RSVP was turned away because every spot is taken. */
    val full: Boolean = false,
    val rsvpError: String? = null,
    /** Null unless this person is going or waitlisted, since only they can see who else is. */
    val people: List<Attendee>? = null,
    val updates: List<HuddlUpdate> = emptyList(),
)

class HuddlViewModel(private val id: String, private val huddlz: Huddlz) : ViewModel() {
    private val _state = MutableStateFlow(HuddlState(signedIn = huddlz.user.value != null))
    val state: StateFlow<HuddlState> = _state.asStateFlow()
    private var loading: Job? = null

    init {
        viewModelScope.launch {
            huddlz.user.map { it?.id }.distinctUntilChanged().drop(1).collect { user ->
                _state.update { it.copy(signedIn = user != null, full = false, rsvpError = null) }
                load()
            }
        }
    }

    /** Runs each time the page comes into view, since the RSVP may have changed on the website. */
    fun load() {
        if (_state.value.savingRsvp) return
        loading?.cancel()
        loading = viewModelScope.launch {
            _state.update { it.copy(error = null) }
            try {
                val huddl = huddlz.huddl(id)
                _state.update { it.copy(huddl = huddl, full = it.full && huddl.attendance == Attendance.None) }
                loadPeople(huddl)
            } catch (e: ApiException) {
                // What is already on screen is more useful than an error in its place.
                _state.update { if (it.huddl == null || e is ApiException.NotFound) it.copy(huddl = null, error = e.message) else it }
            }
        }
    }

    fun changeRsvp(action: RsvpAction) {
        if (_state.value.savingRsvp) return
        loading?.cancel()
        _state.update { it.copy(savingRsvp = true, rsvpError = null) }
        viewModelScope.launch {
            try {
                val huddl = huddlz.changeRsvp(id, action)
                _state.update { it.copy(huddl = huddl, full = false) }
                loading = launch { loadPeople(huddl) }
            } catch (e: ApiException) {
                val full = action == RsvpAction.Rsvp && e.message == FULL
                _state.update { it.copy(full = full, rsvpError = e.message.takeUnless { full }) }
            } finally {
                _state.update { it.copy(savingRsvp = false) }
            }
        }
    }

    /** Extras: when they don't arrive, the page is still worth reading without them. */
    private suspend fun loadPeople(huddl: Huddl) {
        if (huddl.attendance == Attendance.None && !huddl.organizedByMe) {
            _state.update { it.copy(people = null, updates = emptyList()) }
            return
        }
        try {
            val people = huddlz.attendees(id)
            _state.update { it.copy(people = people) }
            val updates = huddlz.updates(id)
            _state.update { it.copy(updates = updates) }
        } catch (_: ApiException) {
        }
    }

    private companion object {
        /** The API's words; it has no field that says a huddl is full. */
        const val FULL = "This huddl is full"
    }
}
