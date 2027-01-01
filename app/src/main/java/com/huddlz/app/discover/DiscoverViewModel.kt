package com.huddlz.app.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.huddlz.app.data.Change
import com.huddlz.app.data.DateFilter
import com.huddlz.app.data.Huddl
import com.huddlz.app.data.HuddlType
import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.Place
import com.huddlz.app.data.Search
import com.huddlz.app.ui.Pager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class DiscoverViewModel(private val huddlz: Huddlz) : ViewModel() {
    private val _search = MutableStateFlow(Search())
    private val _home = MutableStateFlow<Place?>(null)
    private val pager = Pager(viewModelScope, Huddl::id, { huddlz.search(_search.value) }, huddlz::nextPage)
    private var choseArea = false

    val search: StateFlow<Search> = _search.asStateFlow()
    val results = pager.state

    /** Where the signed-in person's profile says they live. */
    val home: StateFlow<Place?> = _home.asStateFlow()

    init {
        // The first search runs as whoever is signed in, and again when that changes.
        viewModelScope.launch {
            huddlz.user.map { it?.id }.distinctUntilChanged().collect {
                val start = huddlz.startingSearch()
                _home.value = start.place
                if (!choseArea) _search.value = _search.value.copy(place = start.place, miles = start.miles)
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

    fun type(text: String) = search(_search.value.copy(text = text), wait = if (text.isBlank()) 0 else 300)

    fun pick(dates: DateFilter) = search(_search.value.copy(dates = dates))

    fun pick(type: HuddlType?) = search(_search.value.copy(type = type))

    fun pick(place: Place?, miles: Int) {
        choseArea = true
        search(_search.value.copy(place = place, miles = miles))
    }

    fun clear() {
        choseArea = true
        search(Search())
    }

    fun retry() = pager.load()

    fun refresh() = pager.refresh()

    fun loadMore() = pager.loadMore()

    private fun search(search: Search, wait: Long = 0) {
        if (search == _search.value) return
        _search.value = search
        pager.load(wait)
    }
}
