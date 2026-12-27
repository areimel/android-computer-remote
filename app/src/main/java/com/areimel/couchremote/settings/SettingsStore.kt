package com.areimel.couchremote.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.areimel.couchremote.connection.Computer
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// Top level so there is only ever one DataStore per process for this file.
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

private val COMPUTERS = stringPreferencesKey("computers")
private val LAST_COMPUTER_ID = stringPreferencesKey("last_computer_id")
private val SKIN_ID = stringPreferencesKey("skin_id")

/** Saved computers, the last one used and the chosen skin. */
class SettingsStore(context: Context) {
    private val store = context.applicationContext.settingsDataStore

    private val preferences: Flow<Preferences> = store.data.catch {
        if (it is IOException) emit(emptyPreferences()) else throw it
    }

    val computers: Flow<List<Computer>> =
        preferences.map { ComputerJson.decode(it[COMPUTERS]) }.distinctUntilChanged()

    val lastComputerId: Flow<String?> = preferences.map { it[LAST_COMPUTER_ID] }.distinctUntilChanged()

    val skinId: Flow<String?> = preferences.map { it[SKIN_ID] }.distinctUntilChanged()

    /** Inserts, or replaces the computer with the same id in place. */
    suspend fun saveComputer(c: Computer) {
        store.edit { prefs -> prefs.updateComputers { ComputerJson.upsert(it, c) } }
    }

    suspend fun deleteComputer(id: String) {
        store.edit { prefs ->
            prefs.updateComputers { list -> list.filterNot { it.id == id } }
            if (prefs[LAST_COMPUTER_ID] == id) prefs.remove(LAST_COMPUTER_ID)
        }
    }

    suspend fun setLastComputer(id: String?) {
        store.edit { prefs ->
            if (id == null) prefs.remove(LAST_COMPUTER_ID) else prefs[LAST_COMPUTER_ID] = id
        }
    }

    suspend fun setSkin(id: String) {
        store.edit { it[SKIN_ID] = id }
    }

    private fun MutablePreferences.updateComputers(change: (List<Computer>) -> List<Computer>) {
        this[COMPUTERS] = ComputerJson.encode(change(ComputerJson.decode(this[COMPUTERS])))
    }
}
