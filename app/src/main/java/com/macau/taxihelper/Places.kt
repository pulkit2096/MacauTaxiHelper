package com.macau.taxihelper

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

const val MY_SAVED = "My Saved"
const val DEFAULT_NOTE = "唔該去呢度"

data class TaxiLocation(
    val name: String,
    val zh: String,
    val pt: String,
    val sub: String,
    val cat: String,
    val taxi: String,
    val note: String,
    val outlets: List<TaxiLocation> = emptyList()
)

/** What favourites, recents and "my hotel" remember about a place. */
data class PlaceRef(val name: String, val mine: Boolean)

fun TaxiLocation.ref(): PlaceRef = PlaceRef(name, cat == MY_SAVED)

// ---------- built-in list ----------

private fun JSONObject.toLocation(cat: String, outlets: List<TaxiLocation>): TaxiLocation = TaxiLocation(
    name = getString("name"),
    zh = getString("zh"),
    pt = optString("pt", ""),
    sub = optString("sub", ""),
    cat = cat,
    taxi = optString("taxi", "All Taxis"),
    note = optString("note", ""),
    outlets = outlets
)

fun loadLocationsFromAssets(context: Context): List<TaxiLocation> {
    val text = context.assets.open("macau_locations.json").bufferedReader().use { it.readText() }
    val arr = JSONArray(text)
    val list = ArrayList<TaxiLocation>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        val cat = obj.getString("cat")
        val branches = ArrayList<TaxiLocation>()
        val branchArr = obj.optJSONArray("outlets")
        if (branchArr != null) {
            for (j in 0 until branchArr.length()) {
                branches.add(branchArr.getJSONObject(j).toLocation(cat, emptyList()))
            }
        }
        list.add(obj.toLocation(cat, branches))
    }
    return list
}

// ---------- search ----------

private val ACCENTS = Regex("\\p{Mn}+")
private val QUOTES_AND_DOTS = Regex("['’‘`´.]")
private val NOT_A_WORD = Regex("[^\\p{L}\\p{N}]+")

private val ALIASES: Map<String, List<String>> = mapOf(
    "tst" to listOf("tsim sha tsui"),
    "cwb" to listOf("causeway bay"),
    "mk" to listOf("mong kok"),
    "ssp" to listOf("sham shui po"),
    "tko" to listOf("tseung kwan o"),
    "syp" to listOf("sai ying pun"),
    "lkf" to listOf("lan kwai fong"),
    "hkia" to listOf("international airport"),
    "hkg" to listOf("international airport"),
    "mfm" to listOf("international airport"),
    "hzmb" to listOf("zhuhai macau bridge"),
    "t1" to listOf("terminal 1"),
    "t2" to listOf("terminal 2"),
    "cod" to listOf("city of dreams"),
    "road" to listOf("rd"),
    "rd" to listOf("road"),
    "street" to listOf(" st "),
    "avenue" to listOf("ave"),
    "square" to listOf("sq")
)

fun normalise(text: String): String {
    val plain = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(ACCENTS, "")
        .lowercase(Locale.ROOT)
        .replace(QUOTES_AND_DOTS, "")
        .replace(NOT_A_WORD, " ")
        .trim()
    return " $plain "
        .replace(" center ", " centre ")
        .replace(" harbor ", " harbour ")
        .replace(" macao ", " macau ")
        .replace(" saint ", " st ")
        .trim()
}

private fun haystack(vararg parts: String): String {
    val joined = parts.joinToString(" ")
    return " " + normalise(joined) + " " + normalise(joined.replace("-", "")) + " "
}

private fun matches(words: List<String>, hay: String): Boolean = words.all { word ->
    hay.contains(word) || ALIASES[word].orEmpty().any { hay.contains(it) }
}

/** 0 = the words as typed start a word in the name, 3 = only found in the address or category. */
private fun rankOf(words: List<String>, nameHay: String): Int = when {
    nameHay.contains(" " + words.joinToString(" ")) -> 0
    words.all { word ->
        nameHay.contains(" $word") || ALIASES[word].orEmpty().any { nameHay.contains(" " + it.trim()) }
    } -> 1
    matches(words, nameHay) -> 2
    else -> 3
}

class IndexedPlace(val loc: TaxiLocation) {
    val nameHay: String = haystack(loc.name, loc.zh)
    val hay: String =
        if (loc.outlets.isNotEmpty()) haystack(loc.name, loc.zh, loc.pt, loc.cat)
        else haystack(loc.name, loc.zh, loc.pt, loc.cat, loc.sub, loc.note)
    val branchHays: List<String> = loc.outlets.map { o ->
        haystack(loc.name, loc.zh, loc.cat, o.name, o.zh, o.pt, o.sub, o.note)
    }
    val branchNameHays: List<String> = loc.outlets.map { o -> haystack(o.name, o.zh) }
}

/** A chain is listed once; when only some branches match, those branches are listed directly. */
fun findPlaces(index: List<IndexedPlace>, query: String, category: String): List<TaxiLocation> {
    val words = normalise(query).split(" ").filter { it.isNotEmpty() }
    if (words.isEmpty()) return index.map { it.loc }.filter { category == "All" || it.cat == category }
    val hits = ArrayList<Pair<Int, TaxiLocation>>()
    for (x in index) {
        if (category != "All" && x.loc.cat != category) continue
        if (matches(words, x.hay)) {
            hits.add(Pair(rankOf(words, x.nameHay) * 2, x.loc))
        } else {
            for (i in x.loc.outlets.indices) {
                if (matches(words, x.branchHays[i])) {
                    hits.add(Pair(rankOf(words, x.branchNameHays[i]) * 2 + 1, x.loc.outlets[i]))
                }
            }
        }
    }
    return hits.sortedBy { it.first }.map { it.second }
}

// ---------- saved on this phone ----------

/** Uses the same store as the previous version, so places already saved carry over. */
class PlaceStore(context: Context) {
    private val prefs = context.getSharedPreferences("macau_taxi_saved", Context.MODE_PRIVATE)

    fun savedPlaces(): List<TaxiLocation> {
        val list = ArrayList<TaxiLocation>()
        try {
            val arr = JSONArray(prefs.getString("places", "[]") ?: "[]")
            for (i in 0 until arr.length()) list.add(arr.getJSONObject(i).toLocation(MY_SAVED, emptyList()))
        } catch (e: Exception) {
            // Unreadable data must not stop the app from opening.
        }
        return list
    }

    fun setSavedPlaces(list: List<TaxiLocation>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(
                JSONObject()
                    .put("name", p.name).put("zh", p.zh).put("pt", p.pt)
                    .put("sub", p.sub).put("taxi", p.taxi).put("note", p.note)
            )
        }
        prefs.edit().putString("places", arr.toString()).apply()
    }

    fun refs(key: String): List<PlaceRef> {
        val list = ArrayList<PlaceRef>()
        try {
            val arr = JSONArray(prefs.getString(key, "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(PlaceRef(o.getString("name"), o.getBoolean("mine")))
            }
        } catch (e: Exception) {
            // Same as above.
        }
        return list
    }

    fun setRefs(key: String, list: List<PlaceRef>) {
        val arr = JSONArray()
        for (r in list) arr.put(JSONObject().put("name", r.name).put("mine", r.mine))
        prefs.edit().putString(key, arr.toString()).apply()
    }

    companion object {
        const val FAVOURITES = "favourites"
        const val RECENT = "recent"
        const val HOTEL = "hotel"
    }
}

/** "名稱（地址）" becomes name and address, shown on separate lines. */
fun splitZh(zh: String): Pair<String, String> {
    val open = zh.indexOf('（')
    return if (open > 0 && zh.endsWith("）")) {
        Pair(zh.substring(0, open), zh.substring(open + 1, zh.length - 1))
    } else {
        Pair(zh, "")
    }
}

fun hasChinese(text: String): Boolean = text.any { it in '\u3400'..'\u9FFF' }
