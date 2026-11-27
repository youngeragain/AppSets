package xcj.app.appsets.db.room

import android.app.Application
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import xcj.app.appsets.db.room.dao.DaoDefinitions
import xcj.app.appsets.db.room.entity.AgentProfileEntity
import xcj.app.appsets.db.room.entity.BitmapDefinition
import xcj.app.appsets.db.room.entity.FlatImMessage
import xcj.app.appsets.db.room.entity.PinnedApp
import xcj.app.appsets.db.room.entity.UserRelation
import xcj.app.appsets.db.room.util.TimeStampDateConverter
import xcj.app.appsets.im.GenerativeAISessions
import xcj.app.appsets.im.IMMessageGenerator
import xcj.app.appsets.server.model.GroupInfo
import xcj.app.appsets.server.model.UserInfo
import xcj.app.starter.android.util.PurpleLogger


@TypeConverters(TimeStampDateConverter::class)
@Database(
    entities = [BitmapDefinition::class, PinnedApp::class,
        UserInfo::class, GroupInfo::class,
        FlatImMessage::class, UserRelation::class,
        AgentProfileEntity::class],
    version = 20250119,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase(), DaoDefinitions {

    companion object {
        private const val TAG = "AppDatabase"

        /**
         * Adds the IM outbox columns. Existing rows were already delivered or
         * received, so they default to [xcj.app.appsets.im.MessageStatus.SENT].
         */
        private val MIGRATION_20250116_20250117 = object : Migration(20250116, 20250117) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE flatimmessage ADD COLUMN status TEXT NOT NULL DEFAULT 'sent'"
                )
                db.execSQL(
                    "ALTER TABLE flatimmessage ADD COLUMN attempts INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE flatimmessage ADD COLUMN failureReason TEXT"
                )
            }
        }

        /**
         * Adds the persisted agent configuration. Purely additive: existing
         * conversations and messages are untouched.
         */
        private val MIGRATION_20250117_20250118 = object : Migration(20250117, 20250118) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `agent_profile` (" +
                            "`id` TEXT NOT NULL, " +
                            "`name` TEXT NOT NULL, " +
                            "`description` TEXT, " +
                            "`avatarRes` INTEGER, " +
                            "`type` INTEGER NOT NULL, " +
                            "`modelsJson` TEXT NOT NULL, " +
                            "`systemPrompt` TEXT NOT NULL, " +
                            "`selectedModelName` TEXT, " +
                            "`updatedAt` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`id`))"
                )
            }
        }

        /**
         * Moves the agent configuration from columns to a single JSON document.
         * Existing agents are converted in place.
         */
        private val MIGRATION_20250118_20250119 = object : Migration(20250118, 20250119) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `agent_profile_new` (" +
                            "`id` TEXT NOT NULL, " +
                            "`configJson` TEXT NOT NULL, " +
                            "`updatedAt` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`id`))"
                )
                val cursor = db.query(
                    "SELECT id, name, description, avatarRes, type, modelsJson, " +
                            "systemPrompt, selectedModelName, updatedAt FROM agent_profile"
                )
                cursor.use {
                    while (it.moveToNext()) {
                        val id = it.getString(0)
                        val name = it.getString(1)
                        val description = if (it.isNull(2)) null else it.getString(2)
                        val avatarRes = if (it.isNull(3)) null else it.getInt(3)
                        val type = it.getInt(4)
                        val modelsJson = it.getString(5)
                        val systemPrompt = it.getString(6)
                        val selectedModel = if (it.isNull(7)) null else it.getString(7)
                        val updatedAt = it.getLong(8)
                        val models = runCatching {
                            IMMessageGenerator.gson.fromJson<List<GenerativeAISessions.AIModel>>(
                                modelsJson,
                                object : TypeToken<List<GenerativeAISessions.AIModel>>() {}.type
                            )
                        }.getOrNull() ?: emptyList()
                        val configJson = IMMessageGenerator.gson.toJson(
                            GenerativeAISessions.AIModelInfo(
                                description = description,
                                models = models,
                                type = type,
                                bioId = id,
                                bioName = name,
                                bioUrl = avatarRes,
                                systemPrompt = systemPrompt,
                                selectedModelName = selectedModel
                            )
                        )
                        db.execSQL(
                            "INSERT OR REPLACE INTO agent_profile_new (id, configJson, updatedAt) " +
                                    "VALUES (?, ?, ?)",
                            arrayOf<Any>(id, configJson, updatedAt)
                        )
                    }
                }
                db.execSQL("DROP TABLE agent_profile")
                db.execSQL("ALTER TABLE agent_profile_new RENAME TO agent_profile")
            }
        }

        @Volatile
        private var db: AppDatabase? = null

        fun getRoomDatabase(
            databaseName: String,
            application: Application,
            coroutineScope: CoroutineScope
        ): AppDatabase {
            PurpleLogger.current.d(
                TAG,
                "getRoomDatabase, dataBaseName:$databaseName"
            )
            return db ?: synchronized(this) {
                val temp =
                    Room.databaseBuilder(
                        application,
                        AppDatabase::class.java,
                        databaseName
                    )
                        .fallbackToDestructiveMigration(false)
                        .addMigrations(
                            MIGRATION_20250116_20250117,
                            MIGRATION_20250117_20250118,
                            MIGRATION_20250118_20250119
                        )
                        .addCallback(
                            DatabaseCallback(
                                coroutineScope
                            )
                        )
                        .build()
                db = temp
                temp
            }
        }
    }

    private class DatabaseCallback(
        private val scope: CoroutineScope
    ) : Callback() {
        /**
         * Override the onCreate method to populate the database.
         */
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            // If you want to keep the data through app restarts,
            // comment out the following line.
            //db.let {
            //    scope.launch(Dispatchers.IO) {
            //
            //    }
            //}
        }
    }
}