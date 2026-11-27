package xcj.app.starter.android.datastore

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import xcj.app.starter.test.LocalApplication
import java.util.concurrent.ConcurrentHashMap

/**
 * Process wide DataStore registry.
 *
 * DataStore must only have one active instance for a given file. Keep every
 * instance here so that different modules sharing the same preferences name
 * also share the same DataStore.
 */
object PurpleDataStore {

    private val dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val dataStores = ConcurrentHashMap<String, DataStore<Preferences>>()

    @JvmOverloads
    fun get(
        name: String,
        context: Context = LocalApplication.current,
        migrateFromSharedPreferences: Boolean = true,
    ): DataStore<Preferences> {
        val applicationContext = context.applicationContext
        return dataStores.computeIfAbsent(name) {
            val migrations: List<DataMigration<Preferences>> =
                if (migrateFromSharedPreferences) {
                    listOf(
                        SharedPreferencesMigration(
                            applicationContext,
                            name
                        )
                    )
                } else {
                    emptyList()
                }
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                migrations = migrations,
                scope = dataStoreScope,
                produceFile = { applicationContext.preferencesDataStoreFile(name) }
            )
        }
    }
}
