package xcj.app.starter.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

class PreferencesStore(val dataStore: DataStore<Preferences>) {

    val preferences: Flow<Preferences> = dataStore.data.catch { throwable ->
        if (throwable is IOException) {
            emit(emptyPreferences())
        } else {
            throw throwable
        }
    }

    fun <T> observe(key: Preferences.Key<T>, defaultValue: T): Flow<T> {
        return preferences.map { it[key] ?: defaultValue }
    }

    suspend fun <T> get(key: Preferences.Key<T>, defaultValue: T): T {
        return preferences.first()[key] ?: defaultValue
    }

    suspend fun <T> put(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    suspend fun <T> remove(key: Preferences.Key<T>) {
        dataStore.edit { it.remove(key) }
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    suspend fun edit(transform: suspend (MutablePreferences) -> Unit): Preferences {
        return dataStore.edit(transform)
    }
}

fun preferencesStore(
    name: String,
    migrateFromSharedPreferences: Boolean = true,
): PreferencesStore {
    return PreferencesStore(
        PurpleDataStore.get(
            name = name,
            migrateFromSharedPreferences = migrateFromSharedPreferences
        )
    )
}
