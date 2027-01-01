package com.huddlz.app.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.huddlz.app.data.Change
import com.huddlz.app.data.Group
import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.Page
import com.huddlz.app.ui.Pager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GroupFilter(val text: String = "", val mine: Boolean = false, val signedIn: Boolean = false)

class GroupsViewModel(private val huddlz: Huddlz) : ViewModel() {
    private val _filter = MutableStateFlow(GroupFilter())
    private val pager = Pager(viewModelScope, Group::id, ::first, huddlz::nextGroups)

    val filter: StateFlow<GroupFilter> = _filter.asStateFlow()
    val results = pager.state

    init {
        viewModelScope.launch {
            huddlz.user.map { it?.id }.distinctUntilChanged().collect { user ->
                _filter.update { it.copy(signedIn = user != null) }
                pager.load()
            }
        }
        viewModelScope.launch {
            huddlz.changes.collect { if (it == Change.Visibility) pager.refresh() }
        }
    }

    private suspend fun first(): Page<Group> {
        val (text, mine, signedIn) = _filter.value
        return when {
            !mine -> huddlz.groups(text)
            signedIn -> Page(huddlz.myGroups().filter { it.name.contains(text.trim(), ignoreCase = true) }, null)
            else -> Page(emptyList(), null)
        }
    }

    fun type(text: String) {
        if (text == _filter.value.text) return
        _filter.update { it.copy(text = text) }
        pager.load(wait = if (text.isBlank()) 0 else 300)
    }

    fun show(mine: Boolean) {
        if (mine == _filter.value.mine) return
        _filter.update { it.copy(mine = mine) }
        pager.load()
    }

    fun retry() = pager.load()

    fun refresh() = pager.refresh()

    fun loadMore() = pager.loadMore()
}
