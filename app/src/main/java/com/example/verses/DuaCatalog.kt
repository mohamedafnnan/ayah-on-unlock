package com.example.verses

import android.content.res.AssetManager
import org.json.JSONArray

data class DuaEntry(
    val id: String,
    val category: String,
    val occasion: String,
    val arabic: String,
    val transliteration: String,
    val meaning: String,
    val sourceReference: String,
    val sourceUrl: String,
    val status: String,
    val notes: String
)

object DuaCatalog {
    fun load(assets: AssetManager): List<DuaEntry> {
        val items = JSONArray(assets.open("dua_catalog.json").bufferedReader().use { it.readText() })
        return (0 until items.length()).map { index ->
            val item = items.getJSONObject(index)
            DuaEntry(
                id = item.getString("id"),
                category = item.getString("category"),
                occasion = item.getString("occasion"),
                arabic = item.getString("arabic"),
                transliteration = item.optString("transliteration"),
                meaning = item.getString("meaning"),
                sourceReference = item.getString("source_ref"),
                sourceUrl = item.getString("source_url"),
                status = item.optString("status"),
                notes = item.optString("notes")
            )
        }
    }
}
