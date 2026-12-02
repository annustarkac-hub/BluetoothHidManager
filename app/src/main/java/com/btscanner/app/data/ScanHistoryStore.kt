package com.btscanner.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Context.historyDataStore: DataStore<Preferences> by preferencesDataStore(name = "scan_history")

/** Persists the last [MAX_ITEMS] scans as a JSON array inside a Preferences DataStore. */
class ScanHistoryStore(context: Context) {

    private val dataStore = context.applicationContext.historyDataStore
    private val key = stringPreferencesKey("records")

    val records: Flow<List<ScanRecord>> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { decode(it[key]) }

    suspend fun add(record: ScanRecord) {
        dataStore.edit { prefs ->
            val updated = (listOf(record) + decode(prefs[key])).take(MAX_ITEMS)
            prefs[key] = encode(updated)
        }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(key) }
    }

    private fun encode(list: List<ScanRecord>): String = JSONArray().apply {
        list.forEach {
            put(
                JSONObject()
                    .put("v", it.value)
                    .put("f", it.format)
                    .put("t", it.timestampMs)
                    .put("s", it.sentToPc)
            )
        }
    }.toString()

    private fun decode(json: String?): List<ScanRecord> {
        if (json.isNullOrEmpty()) return emptyList()
        return try {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ScanRecord(
                    value = o.getString("v"),
                    format = o.optString("f", "UNKNOWN"),
                    timestampMs = o.optLong("t"),
                    sentToPc = o.optBoolean("s")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    companion object {
        const val MAX_ITEMS = 50
    }
}
