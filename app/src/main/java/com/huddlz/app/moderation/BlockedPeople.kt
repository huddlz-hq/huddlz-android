package com.huddlz.app.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.huddlz.app.R
import com.huddlz.app.data.ApiException
import com.huddlz.app.data.BlockedPerson
import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.Page
import com.huddlz.app.ui.Message
import com.huddlz.app.ui.Pager
import com.huddlz.app.ui.Panel
import com.huddlz.app.ui.TitledPage
import com.huddlz.app.ui.paged
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BlockedPeopleViewModel(private val huddlz: Huddlz) : ViewModel() {
    private val _error = MutableStateFlow<String?>(null)
    private val pager = Pager(viewModelScope, BlockedPerson::id, { Page(huddlz.blocked(), null) }, { Page(emptyList(), null) })

    val error: StateFlow<String?> = _error.asStateFlow()
    val people = pager.state

    init {
        load()
    }

    fun load() = pager.load()

    fun unblock(person: BlockedPerson) {
        _error.value = null
        viewModelScope.launch {
            try {
                huddlz.unblock(person.id)
            } catch (e: ApiException) {
                _error.value = e.message
            }
            pager.refresh()
        }
    }
}

@Composable
fun BlockedPeopleScreen(model: BlockedPeopleViewModel, back: () -> Unit) {
    val people by model.people.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    TitledPage("Blocked people", "You don’t see huddlz they organize. They aren’t told.", back, scrolls = false) {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            paged(
                people,
                BlockedPerson::id,
                "Couldn’t load the people you blocked",
                model::load,
                {},
                empty = { Message(R.drawable.ic_block, "No one is blocked", "To block someone, open the More menu on one of their huddlz or groups.") },
            ) { person ->
                Panel {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(person.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TextButton({ model.unblock(person) }, Modifier.semantics { contentDescription = "Unblock ${person.name}" }) { Text("Unblock") }
                    }
                }
            }
        }
    }
}
