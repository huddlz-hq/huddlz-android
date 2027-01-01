package com.huddlz.app.discover

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.huddlz.app.R
import com.huddlz.app.data.Place
import com.huddlz.app.data.Search
import com.huddlz.app.ui.Symbol
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DISTANCES = listOf(5, 10, 25, 50, 100)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceSheet(search: Search, home: Place?, close: () -> Unit, pick: (Place?, Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var city by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf(emptyList<Place>()) }
    var looking by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val choose = { place: Place? ->
        pick(place, search.miles)
        close()
    }

    @SuppressLint("MissingPermission") // Only runs once location access is granted.
    fun locate() {
        scope.launch {
            looking = true
            problem = null
            val here = context.currentPlace()
            looking = false
            if (here != null) choose(here) else problem = "Couldn’t tell where you are. Search for your city instead."
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) locate() else problem = "Location access is off for huddlz. Search for your city instead."
    }

    LaunchedEffect(city) {
        found = emptyList()
        problem = null
        looking = city.trim().length > 1
        if (!looking) return@LaunchedEffect
        delay(400)
        val places = context.findPlaces(city.trim())
        looking = false
        found = places.orEmpty()
        problem = when {
            places == null -> "City search isn’t available right now."
            places.isEmpty() -> "No city found. Try adding the state or country."
            else -> null
        }
    }

    ModalBottomSheet(close, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.imePadding().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            Text("Find huddlz near", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                city,
                { city = it },
                Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
                label = { Text("City") },
                trailingIcon = { if (looking) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
            )
            problem?.let { Text(it, Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            found.forEach { Choice(R.drawable.ic_location_on, it.name) { choose(it) } }
            if (city.isBlank()) {
                Choice(R.drawable.ic_my_location, "Use my current location") {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (granted) locate() else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
                home?.let { Choice(R.drawable.ic_home, it.name, "Your home city") { choose(it) } }
                Choice(R.drawable.ic_explore, "Anywhere") { choose(null) }
            }
            if (search.place != null) {
                Text("Within", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DISTANCES.forEach { miles ->
                        FilterChip(miles == search.miles, { pick(search.place, miles) }, { Text("$miles mi") }, shape = CircleShape)
                    }
                }
            }
        }
    }
}

@Composable
private fun Choice(icon: Int, title: String, detail: String? = null, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Symbol(icon, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            detail?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        }
    }
