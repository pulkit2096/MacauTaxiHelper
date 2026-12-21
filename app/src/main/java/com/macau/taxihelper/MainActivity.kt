package com.macau.taxihelper

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Accent = Color(0xFF34D399)
private val PageColor = Color(0xFF0B1114)
private val BarColor = Color(0xFF10191E)
private val CardColor = Color(0xFF151E24)
private val Muted = Color(0xFF94A3B8)

private val quickPhrases = listOf(
    Triple("Stop Here", "唔該，前面有落", "Please drop me off just ahead"),
    Triple("Use Meter", "唔該跟咪錶收費", "Please charge by the meter"),
    Triple("How Much?", "請問幾多錢？", "How much is it, please?"),
    Triple("Card / Alipay?", "可唔可以用支付寶、微信或者信用卡俾錢？", "Can I pay by Alipay, WeChat or credit card?"),
    Triple("Receipt", "唔該要機印收據", "Please print a taxi receipt"),
    Triple("Main Lobby", "唔該去正門大堂", "Please drop off at the Main Lobby"),
    Triple("Trunk / Luggage", "唔該開尾箱放行李", "Please open the trunk for luggage"),
    Triple("Wait a Moment", "唔該等一陣", "Please wait a moment"),
    Triple("Follow GPS", "唔該跟住導航行", "Please follow the GPS map"),
    Triple("Call Hotel", "唔該幫我打電話去酒店問路", "Please phone my hotel to ask the way"),
    Triple("Keep Change", "唔使找，唔該", "Keep the change, thank you"),
    Triple("Hospital Now", "唔該即刻去最近嘅醫院急症室", "Please go to the nearest hospital emergency room now")
)

private val infoSections = listOf(
    Pair("Fares (official, checked 21 Dec 2026)", "• First 1.6 km: MOP 21. Then MOP 2 per 220 m.\n• Bags in the boot: MOP 3 each. Waiting: MOP 2 per 55 seconds."),
    Pair("Extra charges", "• +MOP 8 when you board at the airport, Taipa Ferry, Hengqin Port or the Zhuhai-Macao bridge port.\n• +MOP 5 from Macau to Coloane. +MOP 2 from Taipa to Coloane.\n• No extra charge from Macau to Taipa."),
    Pair("Big resorts", "• Drivers stop at the lobby on your card. The walk inside can be 10 minutes, so ask for the nearest lobby.")
)

private val phoneNumbers = listOf(
    Pair("Emergency", "999"),
    Pair("Radio taxi", "+85388939999"),
    Pair("Radio taxi (2)", "+85328283283"),
    Pair("Tourism hotline", "+85328333000")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val embeddedLocations = loadLocationsFromAssets(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent,
                    onPrimary = Color(0xFF0A0A0A),
                    background = PageColor,
                    surface = BarColor,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                DirectoryScreen(embeddedLocations)
            }
        }
    }
}

private fun openDriverCard(context: Context, loc: TaxiLocation, isPhrase: Boolean) {
    val intent = Intent(context, DriverCardActivity::class.java)
    intent.putExtra("name", loc.name)
    intent.putExtra("zh", loc.zh)
    intent.putExtra("pt", loc.pt)
    intent.putExtra("taxi", loc.taxi)
    intent.putExtra("note", loc.note)
    intent.putExtra("isPhrase", isPhrase)
    intent.putExtra("isMine", loc.cat == MY_SAVED)
    context.startActivity(intent)
}

private fun dial(context: Context, number: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
    } catch (e: Exception) {
        Toast.makeText(context, "Call $number", Toast.LENGTH_LONG).show()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectoryScreen(embeddedLocations: List<TaxiLocation>) {
    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isCompact = screenWidthDp < 380
    val isWide = screenWidthDp >= 600

    val store = remember { PlaceStore(context) }
    var savedPlaces by remember { mutableStateOf(store.savedPlaces()) }
    var favourites by remember { mutableStateOf(store.refs(PlaceStore.FAVOURITES)) }
    var recents by remember { mutableStateOf(store.refs(PlaceStore.RECENT)) }
    var hotel by remember { mutableStateOf(store.refs(PlaceStore.HOTEL).firstOrNull()) }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var openChain by remember { mutableStateOf<TaxiLocation?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TaxiLocation?>(null) }
    var deleting by remember { mutableStateOf<TaxiLocation?>(null) }
    var showInfo by remember { mutableStateOf(false) }

    val categories = remember(embeddedLocations) {
        listOf("All") + embeddedLocations.map { it.cat }.distinct() + listOf(MY_SAVED)
    }
    val embeddedIndex = remember(embeddedLocations) { embeddedLocations.map { IndexedPlace(it) } }
    val byName = remember(embeddedLocations) {
        embeddedLocations.flatMap { if (it.outlets.isEmpty()) listOf(it) else it.outlets }.associateBy { it.name }
    }
    val index = remember(embeddedIndex, savedPlaces) { savedPlaces.map { IndexedPlace(it) } + embeddedIndex }
    val found = remember(index, searchQuery, selectedCategory) { findPlaces(index, searchQuery, selectedCategory) }

    val isTyping = searchQuery.isNotBlank()
    val foundElsewhere = remember(index, searchQuery, selectedCategory, found) {
        if (isTyping && found.isEmpty() && selectedCategory != "All") findPlaces(index, searchQuery, "All").size else 0
    }

    fun current(ref: PlaceRef): TaxiLocation? =
        if (ref.mine) savedPlaces.firstOrNull { it.name == ref.name } else byName[ref.name]

    fun updateFavourites(list: List<PlaceRef>) {
        favourites = list
        store.setRefs(PlaceStore.FAVOURITES, list)
    }

    fun updateRecents(list: List<PlaceRef>) {
        recents = list
        store.setRefs(PlaceStore.RECENT, list)
    }

    fun updateHotel(ref: PlaceRef?) {
        hotel = ref
        store.setRefs(PlaceStore.HOTEL, listOfNotNull(ref))
    }

    fun openPlace(loc: TaxiLocation) {
        if (loc.outlets.isNotEmpty()) {
            openChain = loc
        } else {
            openChain = null
            openDriverCard(context, loc, false)
            updateRecents((listOf(loc.ref()) + recents.filter { it != loc.ref() }).take(6))
        }
    }

    fun toggleFavourite(loc: TaxiLocation) {
        val ref = loc.ref()
        updateFavourites(if (ref in favourites) favourites.filter { it != ref } else listOf(ref) + favourites)
    }

    fun toggleHotel(loc: TaxiLocation) {
        updateHotel(if (hotel == loc.ref()) null else loc.ref())
    }

    val horizontalPadding = if (isWide) 20.dp else if (isCompact) 10.dp else 14.dp

    @Composable
    fun PlaceRow(loc: TaxiLocation, pinned: Boolean) {
        PlaceCard(
            loc = loc,
            isCompact = isCompact,
            isFavourite = loc.ref() in favourites,
            isHotel = hotel == loc.ref(),
            pinned = pinned,
            onOpen = { openPlace(loc) },
            onToggleFavourite = { toggleFavourite(loc) },
            onToggleHotel = { toggleHotel(loc) },
            onEdit = {
                editing = loc
                showSaveDialog = true
            },
            onDelete = { deleting = loc }
        )
    }

    fun LazyGridScope.section(title: String, places: List<TaxiLocation>, pinned: Boolean) {
        if (places.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(title) }
            items(places) { loc -> PlaceRow(loc, pinned) }
        }
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BarColor)
                    .statusBarsPadding()
                    .padding(horizontal = horizontalPadding, vertical = if (isCompact) 8.dp else 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Macau Taxi Helper",
                            fontSize = if (isCompact) 18.sp else 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${found.size} Places · Works offline",
                            fontSize = if (isCompact) 11.sp else 12.sp,
                            color = Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { showInfo = true }) {
                        Text(text = "Info", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                    }
                    Button(
                        onClick = {
                            editing = null
                            showSaveDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(text = "+ Save", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = "Search: venetian, lord stows, ferry...",
                            fontSize = if (isCompact) 13.sp else 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = {
                        if (isTyping) {
                            TextButton(onClick = { searchQuery = "" }) { Text(text = "✕", color = Color.White) }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Color(0xFF334155),
                        focusedContainerColor = CardColor,
                        unfocusedContainerColor = CardColor
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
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
                                    fontSize = if (isCompact) 12.sp else 13.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Accent,
                                selectedLabelColor = Color.Black,
                                containerColor = CardColor,
                                labelColor = Color(0xFFE2E8F0)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Phrases:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Muted)
                    quickPhrases.forEach { (label, zh, meaning) ->
                        AssistChip(
                            onClick = {
                                openDriverCard(
                                    context,
                                    TaxiLocation(name = label, zh = zh, pt = "", sub = "", cat = "", taxi = "", note = meaning),
                                    true
                                )
                            },
                            label = { Text(text = label, fontSize = 12.sp, color = Accent) }
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (isWide) 2 else 1),
            modifier = Modifier
                .fillMaxSize()
                .background(PageColor)
                .padding(paddingValues)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, top = 8.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (selectedCategory == "All" && !isTyping) {
                val hotelPlaces = listOfNotNull(hotel).mapNotNull { current(it) }
                val favouritePlaces = favourites.mapNotNull { current(it) }
                val recentPlaces = recents.mapNotNull { current(it) }
                section("My hotel", hotelPlaces, true)
                section("Favourites", favouritePlaces, false)
                section("Recent", recentPlaces, false)
                if (hotelPlaces.isNotEmpty() || favouritePlaces.isNotEmpty() || recentPlaces.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("All places") }
                }
            }
            items(found) { loc -> PlaceRow(loc, false) }
            if (found.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = when {
                                !isTyping -> "Nothing saved yet.\nSave your hotel first: copy its Chinese name from Google Maps."
                                foundElsewhere > 0 -> "No match in $selectedCategory."
                                else -> "No match for \"${searchQuery.trim()}\".\nTry fewer words, or save it yourself."
                            },
                            color = Muted,
                            textAlign = TextAlign.Center
                        )
                        if (foundElsewhere > 0) {
                            TextButton(onClick = { selectedCategory = "All" }) {
                                Text(text = "Show $foundElsewhere in all categories", color = Accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    openChain?.let { chain ->
        ModalBottomSheet(
            onDismissRequest = { openChain = null },
            containerColor = BarColor,
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(text = "Choose a branch", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Accent)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = chain.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(chain.outlets) { branch -> PlaceRow(branch, false) }
                }
            }
        }
    }

    if (showSaveDialog) {
        SavePlaceDialog(
            existing = editing,
            isHotelNow = editing?.let { hotel == it.ref() } ?: false,
            takenNames = savedPlaces.map { it.name }.filter { it != editing?.name },
            onDismiss = { showSaveDialog = false },
            onSave = { place, useAsHotel ->
                val old = editing
                val updated =
                    if (old != null) savedPlaces.map { if (it.name == old.name) place else it }
                    else listOf(place) + savedPlaces
                savedPlaces = updated
                store.setSavedPlaces(updated)
                val wasHotel = old != null && hotel == old.ref()
                if (old != null) {
                    updateFavourites(favourites.map { if (it == old.ref()) place.ref() else it })
                    updateRecents(recents.map { if (it == old.ref()) place.ref() else it })
                }
                if (useAsHotel) updateHotel(place.ref()) else if (wasHotel) updateHotel(null)
                searchQuery = ""
                selectedCategory = MY_SAVED
                showSaveDialog = false
            }
        )
    }

    deleting?.let { place ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(text = "Delete this place?", fontWeight = FontWeight.Bold) },
            text = { Text(text = place.name) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updated = savedPlaces.filter { it.name != place.name }
                        savedPlaces = updated
                        store.setSavedPlaces(updated)
                        updateFavourites(favourites.filter { it != place.ref() })
                        updateRecents(recents.filter { it != place.ref() })
                        if (hotel == place.ref()) updateHotel(null)
                        deleting = null
                    }
                ) { Text(text = "Delete", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(text = "Keep") } }
        )
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(text = "Good to know", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    infoSections.forEach { (heading, body) ->
                        Text(text = heading, color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(text = body, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    phoneNumbers.forEach { (label, number) ->
                        TextButton(onClick = { dial(context, number) }) { Text(text = "$label: $number") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(text = "Close") } }
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        color = Accent,
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun PlaceCard(
    loc: TaxiLocation,
    isCompact: Boolean,
    isFavourite: Boolean,
    isHotel: Boolean,
    pinned: Boolean,
    onOpen: () -> Unit,
    onToggleFavourite: () -> Unit,
    onToggleHotel: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isChain = loc.outlets.isNotEmpty()
    var menuOpen by remember { mutableStateOf(false) }

    val badgeText = when {
        isChain -> "${loc.outlets.size} Outlets ›"
        isCompact && loc.taxi == "Urban Red" -> "Red"
        else -> loc.taxi
    }
    val badgeColor = when {
        isChain -> Accent
        loc.taxi.contains("Red") -> Color(0xFFFCA5A5)
        loc.taxi.contains("Blue") -> Color(0xFF93C5FD)
        else -> Color(0xFF6EE7B7)
    }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onOpen() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardColor)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(if (isCompact) 11.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = (if (pinned) "🏨 " else "") + (if (isFavourite && !isChain) "★ " else "") + loc.name,
                    fontSize = if (isCompact) 14.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${loc.cat} · ${loc.sub}",
                    fontSize = if (isCompact) 11.sp else 12.sp,
                    color = Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(color = badgeColor.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                Text(
                    text = badgeText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor
                )
            }
            if (!isChain) {
                Box {
                    TextButton(
                        onClick = { menuOpen = true },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.width(40.dp)
                    ) {
                        Text(text = "⋮", color = Muted, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(text = if (isFavourite) "★ Remove from favourites" else "☆ Add to favourites") },
                            onClick = {
                                menuOpen = false
                                onToggleFavourite()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(text = if (isHotel) "Stop using as my hotel" else "🏨 Set as my hotel (pin to top)") },
                            onClick = {
                                menuOpen = false
                                onToggleHotel()
                            }
                        )
                        if (loc.cat == MY_SAVED) {
                            DropdownMenuItem(
                                text = { Text(text = "Edit") },
                                onClick = {
                                    menuOpen = false
                                    onEdit()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(text = "Delete", color = Color(0xFFFCA5A5)) },
                                onClick = {
                                    menuOpen = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavePlaceDialog(
    existing: TaxiLocation?,
    isHotelNow: Boolean,
    takenNames: List<String>,
    onDismiss: () -> Unit,
    onSave: (TaxiLocation, Boolean) -> Unit
) {
    var newEn by remember { mutableStateOf(existing?.name ?: "") }
    var newZh by remember { mutableStateOf(existing?.zh ?: "") }
    var newNote by remember { mutableStateOf(existing?.note?.takeIf { it != DEFAULT_NOTE } ?: "") }
    var useAsHotel by remember { mutableStateOf(isHotelNow) }
    var message by remember { mutableStateOf("") }
    var warnedNoChinese by remember { mutableStateOf(false) }

    fun trySave() {
        val en = newEn.trim()
        val zh = newZh.trim()
        if (en.isEmpty()) {
            message = "Type an English name."
        } else if (zh.isEmpty()) {
            message = "Add the Chinese name or address. The driver reads this."
        } else if (en in takenNames) {
            message = "You already saved a place with this name."
        } else if (!hasChinese(zh) && !warnedNoChinese) {
            warnedNoChinese = true
            message = "No Chinese characters found. Tap Save again to keep it anyway."
        } else {
            onSave(
                TaxiLocation(
                    name = en,
                    zh = zh,
                    pt = "",
                    sub = "Saved on this phone",
                    cat = MY_SAVED,
                    taxi = "All Taxis",
                    note = newNote.trim().ifEmpty { DEFAULT_NOTE }
                ),
                useAsHotel
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = if (existing == null) "Save a Place" else "Edit Saved Place", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newEn,
                    onValueChange = { newEn = it },
                    label = { Text(text = "English name (e.g. My Hotel)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = newZh,
                    onValueChange = { newZh = it },
                    label = { Text(text = "Chinese name or address") }
                )
                OutlinedTextField(
                    value = newNote,
                    onValueChange = { newNote = it },
                    label = { Text(text = "Drop-off note (optional)") },
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { useAsHotel = !useAsHotel },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = useAsHotel, onCheckedChange = { useAsHotel = it })
                    Text(text = "This is my hotel (pin to top)")
                }
                if (message.isNotEmpty()) {
                    Text(text = message, color = Color(0xFFFCD34D), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { trySave() },
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black)
            ) { Text(text = "Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(text = "Cancel") } }
    )
}
