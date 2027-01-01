package com.huddlz.app.ui

import com.huddlz.app.data.ApiException
import com.huddlz.app.data.Page
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Paged<T>(
    val items: List<T> = emptyList(),
    val next: String? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    /** Why the list isn't here, or isn't newer. */
    val error: String? = null,
    val moreFailed: Boolean = false,
)

/** A list that grows as people scroll. */
class Pager<T>(
    private val scope: CoroutineScope,
    private val id: (T) -> String,
    private val first: suspend () -> Page<T>,
    private val following: suspend (String) -> Page<T>,
) {
    private val _state = MutableStateFlow(Paged<T>())
    val state: StateFlow<Paged<T>> = _state.asStateFlow()
    private var request: Job? = null

    /** Starts over, once `wait` milliseconds pass without another call. */
    fun load(wait: Long = 0) {
        // The old list's next page must not load over the new one during the wait.
        _state.update { it.copy(next = null) }
        start {
            delay(wait)
            _state.value = Paged()
            show(first())
        }
    }

    /** Keeps the list on screen while a newer one is on its way, and if it doesn't arrive. */
    fun refresh() = start {
        _state.update { it.copy(refreshing = true, loadingMore = false, error = null, moreFailed = false) }
        show(first())
    }

    fun loadMore() {
        val state = _state.value
        val next = state.next ?: return
        if (state.loading || state.refreshing || state.loadingMore) return
        start(onFailure = { copy(moreFailed = true) }) {
            _state.update { it.copy(loadingMore = true, moreFailed = false) }
            val page = following(next)
            _state.update { it.copy(items = (it.items + page.items).distinctBy(id), next = page.next) }
        }
    }

    fun change(each: (T) -> T) = _state.update { it.copy(items = it.items.map(each)) }

    private fun show(page: Page<T>) = _state.update { it.copy(items = page.items, next = page.next) }

    /** One request at a time: a new one replaces whatever was still running. */
    private fun start(onFailure: Paged<T>.(String?) -> Paged<T> = { copy(error = it) }, work: suspend () -> Unit) {
        request?.cancel()
        request = scope.launch {
            try {
                work()
            } catch (e: ApiException) {
                _state.update { it.onFailure(e.message) }
            }
            _state.update { it.copy(loading = false, refreshing = false, loadingMore = false) }
        }
    }
}
