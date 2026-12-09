package com.macau.taxihelper

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import org.json.JSONArray
import org.json.JSONObject

data class MacauLocation(
    val name: String,
    val zh: String,
    val pt: String,
    val sub: String,
    val cat: String,
    val taxi: String,
    val note: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val embeddedLocations = loadLocationsFromAssets(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF10B981),
                    onPrimary = Color(0xFF0A0A0A),
                    background = Color(0xFF0B1114),
                    surface = Color(0xFF151E24),
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                MacauDirectoryScreen(embeddedLocations)
            }
        }
    }

    private fun loadLocationsFromAssets(context: Context): List<MacauLocation> {
        val jsonStr = context.assets.open("macau_locations.json").bufferedReader().use { it.readText() }
        val arr = JSONArray(jsonStr)
        val list = ArrayList<MacauLocation>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                MacauLocation(
                    name = obj.getString("name"),
                    zh = obj.getString("zh"),
                    pt = obj.optString("pt", ""),
                    sub = obj.getString("sub"),
                    cat = obj.getString("cat"),
                    taxi = obj.getString("taxi"),
                    note = obj.optString("note", "")
                )
            )
        }
        return list
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacauDirectoryScreen(embeddedLocations: List<MacauLocation>) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp
    val isCompactCoverScreen = screenWidthDp < 380
    val isUnfoldedLargeScreen = screenWidthDp >= 600

    var foldingFeature by remember { mutableStateOf<FoldingFeature?>(null) }
    LaunchedEffect(context) {
        val activity = context as? ComponentActivity ?: return@LaunchedEffect
        WindowInfoTracker.getOrCreate(activity)
            .windowLayoutInfo(activity)
            .collect { layoutInfo ->
                foldingFeature = layoutInfo.displayFeatures
                    .filterIsInstance<FoldingFeature>()
                    .firstOrNull()
            }
    }

    val prefs = remember { context.getSharedPreferences("macau_taxi_saved", Context.MODE_PRIVATE) }
    var savedLocations by remember {
        mutableStateOf(loadSavedPlaces(prefs.getString("places", "[]") ?: "[]"))
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }

    val categories = listOf(
        "All",
        "Hotels & Resorts",
        "Ports, Ferries & LRT",
        "Attractions",
        "Malls",
        "Restaurants & Cafes",
        "Streets & Markets",
        "Hospitals & Emergency",
        "Venues & Campuses",
        "My Saved"
    )

    val quickPhrases = listOf(
        Triple("Stop Here", "唔該，前面有落", "Please drop me off just ahead"),
        Triple("Receipt", "唔該要機印收據", "Please print a taxi receipt"),
        Triple("Main Lobby", "唔該去正門大堂", "Please drop off at the Main Lobby"),
        Triple("Trunk / Luggage", "唔該開尾箱放行李", "Please open the trunk for luggage"),
        Triple("Wait a Moment", "唔該等一陣", "Please wait a moment"),
        Triple("Keep Change", "唔使找，唔該", "Keep the change, thank you")
    )

    val allLocations = remember(embeddedLocations, savedLocations) {
        savedLocations + embeddedLocations
    }

    val filteredLocations = remember(allLocations, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        allLocations.filter { loc ->
            val matchesCat = when (selectedCategory) {
                "All" -> true
                "My Saved" -> loc.cat == "My Saved"
                else -> loc.cat == selectedCategory
            }
            val matchesSearch = q.isEmpty() ||
                loc.name.lowercase().contains(q) ||
                loc.pt.lowercase().contains(q) ||
                loc.sub.lowercase().contains(q) ||
                loc.cat.lowercase().contains(q) ||
                loc.zh.contains(q)
            matchesCat && matchesSearch
        }
    }

    val horizontalPadding = when {
        isUnfoldedLargeScreen -> 20.dp
        isCompactCoverScreen -> 10.dp
        else -> 14.dp
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF10191E))
                    .statusBarsPadding()
                    .padding(horizontal = horizontalPadding, vertical = if (isCompactCoverScreen) 8.dp else 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Macau Taxi Helper",
                            fontSize = if (isCompactCoverScreen) 18.sp else 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF34D399),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val modeLabel = when {
                            isUnfoldedLargeScreen -> "Unfolded Dual-Column View"
                            isCompactCoverScreen -> "Cover Screen View"
                            else -> "Offline · Traditional Chinese + PT"
                        }
                        Text(
                            text = "${filteredLocations.size} Places · $modeLabel",
                            fontSize = if (isCompactCoverScreen) 11.sp else 12.sp,
                            color = Color(0xFF9CA3AF),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF34D399),
                            contentColor = Color.Black
                        ),
                        contentPadding = PaddingValues(
                            horizontal = if (isCompactCoverScreen) 10.dp else 14.dp,
                            vertical = 6.dp
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isCompactCoverScreen) "+ Save" else "+ Save Place",
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompactCoverScreen) 12.sp else 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = if (isCompactCoverScreen) "Search Cotai resorts, ferries, cafes..." else "Search Venetian, Galaxy, Taipa Ferry, Senado Sq, egg tarts, LRT...",
                            fontSize = if (isCompactCoverScreen) 13.sp else 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF34D399),
                        unfocusedBorderColor = Color(0xFF334155),
                        focusedContainerColor = Color(0xFF19242B),
                        unfocusedContainerColor = Color(0xFF19242B)
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactCoverScreen) 6.dp else 8.dp)
                ) {
                    categories.forEach { cat ->
                        val isSelected = selectedCategory == cat
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = cat },
                            label = {
                                Text(
                                    text = cat,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = if (isCompactCoverScreen) 12.sp else 13.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF34D399),
                                selectedLabelColor = Color.Black,
                                containerColor = Color(0xFF19242B),
                                labelColor = Color(0xFFE2E8F0)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Phrases:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF94A3B8)
                    )
                    quickPhrases.forEach { (enLabel, zhPhrase, noteEn) ->
                        AssistChip(
                            onClick = {
                                val intent = Intent(context, DriverCardActivity::class.java).apply {
                                    putExtra("name", enLabel)
                                    putExtra("zh", zhPhrase)
                                    putExtra("pt", "")
                                    putExtra("taxi", "All Taxis")
                                    putExtra("note", noteEn)
                                    putExtra("isPhrase", true)
                                }
                                context.startActivity(intent)
                            },
                            label = { Text(enLabel, fontSize = 12.sp, color = Color(0xFF34D399)) }
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        val columnCount = if (isUnfoldedLargeScreen) 2 else 1

        LazyVerticalGrid(
            columns = GridCells.Fixed(columnCount),
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B1114))
                .padding(paddingValues)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 8.dp,
                bottom = 16.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredLocations) { loc ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val intent = Intent(context, DriverCardActivity::class.java).apply {
                                putExtra("name", loc.name)
                                putExtra("zh", loc.zh)
                                putExtra("pt", loc.pt)
                                putExtra("taxi", loc.taxi)
                                putExtra("note", loc.note)
                                putExtra("isPhrase", false)
                            }
                            context.startActivity(intent)
                        },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF151E24))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (isCompactCoverScreen) 11.dp else 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = loc.name,
                                fontSize = if (isCompactCoverScreen) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${loc.cat} · ${loc.sub}",
                                fontSize = if (isCompactCoverScreen) 11.sp else 12.sp,
                                color = Color(0xFF94A3B8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = when {
                                loc.taxi.contains("Surcharge") -> Color(0x33F59E0B)
                                loc.taxi.contains("Lobby") -> Color(0x3334D399)
                                else -> Color(0x3338BDF8)
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = loc.taxi,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    loc.taxi.contains("Surcharge") -> Color(0xFFFCD34D)
                                    loc.taxi.contains("Lobby") -> Color(0xFF6EE7B7)
                                    else -> Color(0xFF7DD3FC)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var newEn by remember { mutableStateOf("") }
        var newZh by remember { mutableStateOf("") }
        var newNote by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Save Custom Macau Location Offline", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newEn,
                        onValueChange = { newEn = it },
                        label = { Text("English Name (e.g., My Hotel / Restaurant)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newZh,
                        onValueChange = { newZh = it },
                        label = { Text("Traditional Chinese Name (繁體中文)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newNote,
                        onValueChange = { newNote = it },
                        label = { Text("Drop-off Note (Optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newEn.isNotBlank() && newZh.isNotBlank()) {
                            val updated = listOf(
                                MacauLocation(
                                    name = newEn.trim(),
                                    zh = newZh.trim(),
                                    pt = "",
                                    sub = "Saved Offline",
                                    cat = "My Saved",
                                    taxi = "All Taxis",
                                    note = newNote.trim().ifEmpty { "唔該去呢度" }
                                )
                            ) + savedLocations
                            savedLocations = updated
                            prefs.edit().putString("places", serializeSavedPlaces(updated)).apply()
                            selectedCategory = "My Saved"
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34D399), contentColor = Color.Black)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun loadSavedPlaces(jsonStr: String): List<MacauLocation> {
    val arr = JSONArray(jsonStr)
    val list = ArrayList<MacauLocation>()
    for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        list.add(
            MacauLocation(
                name = o.getString("name"),
                zh = o.getString("zh"),
                pt = o.optString("pt", ""),
                sub = o.optString("sub", "Saved Offline"),
                cat = "My Saved",
                taxi = o.optString("taxi", "All Taxis"),
                note = o.optString("note", "唔該去呢度")
            )
        )
    }
    return list
}

private fun serializeSavedPlaces(list: List<MacauLocation>): String {
    val arr = JSONArray()
    list.forEach {
        val o = JSONObject()
        o.put("name", it.name)
        o.put("zh", it.zh)
        o.put("pt", it.pt)
        o.put("sub", it.sub)
        o.put("taxi", it.taxi)
        o.put("note", it.note)
        arr.put(o)
    }
    return arr.toString()
}
