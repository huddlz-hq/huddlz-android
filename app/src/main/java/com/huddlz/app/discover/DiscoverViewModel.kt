package com.huddlz.app.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.huddlz.app.data.ApiException
import com.huddlz.app.data.DateFilter
import com.huddlz.app.data.Huddl
import com.huddlz.app.data.HuddlType
import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.Search
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiscoverState(
    val search: Search = Search(),
    val huddlz: List<Huddl> = emptyList(),
    val next: String? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    /** Why the list isn't here, or isn't newer. */
    val error: String? = null,
    val moreFailed: Boolean = false,
)

class DiscoverViewModel(private val huddlz: Huddlz) : ViewModel() {
    private val _state = MutableStateFlow(DiscoverState())
    val state: StateFlow<DiscoverState> = _state.asStateFlow()
    private var request: Job? = null

    init {
        // The first search runs as whoever is signed in, and again when that changes.
        viewModelScope.launch {
            huddlz.user.map { it?.id }.distinctUntilChanged().collect { load() }
        }
        viewModelScope.launch {
            huddlz.rsvps.collect { changed ->
                _state.update { state ->
                    state.copy(huddlz = state.huddlz.map { if (it.id == changed.id) it.copy(attendance = changed.attendance) else it })
                }
            }
        }
    }

    fun type(text: String) = search(_state.value.search.copy(text = text), wait = if (text.isBlank()) 0 else 300)

    fun pick(dates: DateFilter) = search(_state.value.search.copy(dates = dates))

    fun pick(type: HuddlType?) = search(_state.value.search.copy(type = type))

    fun clear() = search(Search())

    fun retry() = load()

    private fun search(search: Search, wait: Long = 0) {
        if (search == _state.value.search) return
        // The old search's next page must not load over this one while it waits for a pause in typing.
        _state.update { it.copy(search = search, next = null) }
        load(wait)
    }

    private fun load(wait: Long = 0) = start {
        delay(wait)
        _state.update { it.copy(huddlz = emptyList(), next = null, loading = true, refreshing = false, loadingMore = false, error = null, moreFailed = false) }
        val page = huddlz.search(_state.value.search)
        _state.update { it.copy(huddlz = page.huddlz, next = page.next) }
    }

    /** Keeps the cards on screen while newer ones are on their way, and if they don't arrive. */
    fun refresh() = start {
        _state.update { it.copy(refreshing = true, loadingMore = false, error = null, moreFailed = false) }
        val page = huddlz.search(_state.value.search)
        _state.update { it.copy(huddlz = page.huddlz, next = page.next) }
    }

    fun loadMore() {
        val state = _state.value
        val next = state.next ?: return
        if (state.loading || state.refreshing || state.loadingMore) return
        start(onFailure = { copy(moreFailed = true) }) {
            _state.update { it.copy(loadingMore = true, moreFailed = false) }
            val page = huddlz.nextPage(next)
            _state.update { it.copy(huddlz = (it.huddlz + page.huddlz).distinctBy(Huddl::id), next = page.next) }
        }
    }

    /** One request at a time: a new one replaces whatever was still running. */
    private fun start(
        onFailure: DiscoverState.(String?) -> DiscoverState = { copy(error = it) },
        work: suspend () -> Unit,
    ) {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                work()
            } catch (e: ApiException) {
                _state.update { it.onFailure(e.message) }
            }
            _state.update { it.copy(loading = false, refreshing = false, loadingMore = false) }
        }
    }
}
