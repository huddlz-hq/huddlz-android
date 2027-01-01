package com.huddlz.app.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.huddlz.app.data.ApiException
import com.huddlz.app.data.Change
import com.huddlz.app.data.Group
import com.huddlz.app.data.Huddl
import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.Membership
import com.huddlz.app.ui.Pager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GroupState(
    val group: Group? = null,
    /** Why the page isn't here. */
    val error: String? = null,
    val signedIn: Boolean = false,
    /** Null until it's known. */
    val membership: Membership? = null,
    val saving: Boolean = false,
    val membershipError: String? = null,
)

class GroupViewModel(private val id: String, private val huddlz: Huddlz) : ViewModel() {
    private val _state = MutableStateFlow(GroupState())
    private val pager = Pager(viewModelScope, Huddl::id, { huddlz.groupHuddlz(id) }, huddlz::nextGroupHuddlz)
    private var loading: Job? = null

    val state: StateFlow<GroupState> = _state.asStateFlow()
    val upcoming = pager.state

    init {
        viewModelScope.launch {
            huddlz.user.map { it?.id }.distinctUntilChanged().collect { user ->
                _state.update { it.copy(signedIn = user != null, membership = null, membershipError = null) }
                load()
                pager.load()
            }
        }
        viewModelScope.launch {
            huddlz.changes.collect { change ->
                when (change) {
                    is Change.Rsvp -> pager.change { if (it.id == change.huddl.id) it.copy(attendance = change.huddl.attendance) else it }
                    Change.Visibility -> pager.refresh()
                }
            }
        }
    }

    fun load() {
        loading?.cancel()
        loading = viewModelScope.launch {
            _state.update { it.copy(error = null, membershipError = null) }
            val group = try {
                huddlz.group(id)
            } catch (e: ApiException) {
                _state.update { it.copy(error = e.message) }
                return@launch
            }
            _state.update { it.copy(group = group) }
            if (!_state.value.signedIn) return@launch
            try {
                val membership = when {
                    group.ownedByMe -> Membership.Owner
                    huddlz.isMember(id) -> Membership.Member
                    else -> Membership.None
                }
                _state.update { it.copy(membership = membership) }
            } catch (_: ApiException) {
                _state.update { it.copy(membershipError = "Couldn’t check your membership.") }
            }
        }
    }

    fun join() = change(Membership.Member) { huddlz.joinGroup(id) }

    fun leave() = change(Membership.None) { huddlz.leaveGroup(id) }

    fun retryHuddlz() = pager.load()

    fun loadMore() = pager.loadMore()

    private fun change(to: Membership, request: suspend () -> Unit) {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true, membershipError = null) }
        viewModelScope.launch {
            try {
                request()
                _state.update { it.copy(membership = to) }
            } catch (e: ApiException) {
                _state.update { it.copy(membershipError = e.message) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }
}
