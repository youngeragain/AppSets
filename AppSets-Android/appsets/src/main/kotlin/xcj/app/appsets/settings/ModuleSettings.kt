package xcj.app.appsets.settings

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import xcj.app.appsets.db.room.AppDatabase
import xcj.app.appsets.notification.NotificationChannels
import xcj.app.appsets.purple_module.ModuleConstant
import xcj.app.appsets.purple_module.configCoil
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.compose_share.modifier.HazeEffectSettings
import xcj.app.compose_share.modifier.HazeEffectType
import xcj.app.starter.android.ModuleHelper
import xcj.app.starter.android.datastore.PreferencesStore
import xcj.app.starter.android.datastore.preferencesStore
import xcj.app.starter.foundation.FinalKeyedProvider
import xcj.app.starter.foundation.Identifiable
import xcj.app.starter.foundation.KeyedProvider
import xcj.app.starter.test.LocalApplication
import xcj.app.starter.test.LocalPurpleCoroutineScope

interface ModuleSettings {

    suspend fun init()

}

class AppSetsModuleSettings : ModuleSettings {

    companion object {

        const val URI_SELF_DOWNLOAD_URL = "http://162.14.70.230/?route=download"
        const val KEY_IM_BUBBLE_ALIGNMENT = "im_bubble_alignment"
        const val IM_BUBBLE_ALIGNMENT_ALL_START = "all_start"
        const val IM_BUBBLE_ALIGNMENT_ALL_END = "all_end"
        const val IM_BUBBLE_ALIGNMENT_START_END = "start_end"
        const val KEY_IM_MESSAGE_DELIVERY_TYPE = "im_message_delivery_type"
        const val IM_MESSAGE_DELIVERY_TYPE_DI = "send_directly"
        const val IM_MESSAGE_DELIVERY_TYPE_RT = "relay_transmission"
        const val KEY_IS_IM_MESSAGE_SHOW_DATE = "is_im_message_show_date"
        const val KEY_IS_IM_MESSAGE_DATE_SHOW_SECONDS = "is_im_message_date_show_seconds"
        const val KEY_IS_IM_MESSAGE_RELIABILITY = "is_im_message_reliability"
        const val KEY_IS_APP_FIRST_LAUNCH = "is_app_first_launch"

        const val KEY_IS_ENABLE_APP_CENTRAL = "is_enable_app_central"
        const val KEY_IS_ENABLE_OUTSIDE = "is_enable_outside"
        const val KEY_IS_ENABLE_CONVERSATION = "is_enable_conversation"
        const val KEY_IS_ENABLE_MUSIC_LIBRARY = "is_enable_music_library"
        const val KEY_NAV_TAB_ORDER = "nav_tab_order"

        const val NAV_TAB_CONVERSATION = "conversation"
        const val NAV_TAB_OUTSIDE = "outside"
        const val NAV_TAB_APP_CENTER = "app_center"
        const val NAV_TAB_MUSIC = "music"

        // Conversation first, then the dynamic/outside feed and the app center.
        val DEFAULT_NAV_TAB_ORDER = listOf(
            NAV_TAB_CONVERSATION,
            NAV_TAB_OUTSIDE,
            NAV_TAB_APP_CENTER,
            NAV_TAB_MUSIC
        )

        val ALL_NAV_TABS = listOf(
            NAV_TAB_CONVERSATION,
            NAV_TAB_OUTSIDE,
            NAV_TAB_APP_CENTER,
            NAV_TAB_MUSIC
        )

        const val KEY_HAZE_EFFECT_TYPE = "haze_effect_type"
        const val KEY_HAZE_EFFECT_INTENSITY = "haze_effect_intensity"
        const val KEY_LOGGING_ENABLED = "logging_enabled"
        const val KEY_LOG_OVERLAY_ENABLED = "log_overlay_enabled"

        const val HAZE_EFFECT_TYPE_GLASS = "glass"
        const val HAZE_EFFECT_TYPE_BLUR = "blur"
        const val DEFAULT_HAZE_EFFECT_INTENSITY = 0.6f

        const val KEY_APP_FEATURES = "app_features"

        const val PREFERENCES_NAME = "app_settings"

        @Synchronized
        fun get(): AppSetsModuleSettings {
            val moduleSettings =
                ModuleHelper.get<AppSetsModuleSettings>(
                    Identifiable.fromString(ModuleConstant.MODULE_NAME + "/settings")
                )
            if (moduleSettings != null) {
                return moduleSettings
            }

            val databaseKeyedProvider = object : KeyedProvider<String, AppDatabase> {
                override fun key(): Identifiable<String> {
                    return Identifiable.fromString(ModuleConstant.MODULE_NAME + "/database")
                }

                override fun provide(): AppDatabase {
                    val moduleDatabase = AppDatabase.getRoomDatabase(
                        ModuleConstant.MODULE_DATABASE_NAME,
                        LocalApplication.current,
                        LocalPurpleCoroutineScope.current
                    )
                    return moduleDatabase
                }
            }

            ModuleHelper.addProvider(databaseKeyedProvider)

            val settingsProvider = FinalKeyedProvider(
                Identifiable.fromString(ModuleConstant.MODULE_NAME + "/settings"),
                AppSetsModuleSettings()
            )
            ModuleHelper.addProvider(settingsProvider)
            return settingsProvider.provide()
        }
    }

    private val appSettingsStore: PreferencesStore by lazy {
        preferencesStore(PREFERENCES_NAME)
    }

    private val imBubbleAlignmentKey = stringPreferencesKey(KEY_IM_BUBBLE_ALIGNMENT)
    private val imMessageDeliveryTypeKey = stringPreferencesKey(KEY_IM_MESSAGE_DELIVERY_TYPE)
    private val imMessageShowDateKey = booleanPreferencesKey(KEY_IS_IM_MESSAGE_SHOW_DATE)
    private val imMessageDateShowSecondsKey =
        booleanPreferencesKey(KEY_IS_IM_MESSAGE_DATE_SHOW_SECONDS)
    private val imMessageReliabilityKey = booleanPreferencesKey(KEY_IS_IM_MESSAGE_RELIABILITY)
    private val isAppFirstLaunchKey = booleanPreferencesKey(KEY_IS_APP_FIRST_LAUNCH)
    private val enableAppCentralKey = booleanPreferencesKey(KEY_IS_ENABLE_APP_CENTRAL)
    private val enableOutsideKey = booleanPreferencesKey(KEY_IS_ENABLE_OUTSIDE)
    private val enableConversationKey = booleanPreferencesKey(KEY_IS_ENABLE_CONVERSATION)
    private val enableMusicLibraryKey = booleanPreferencesKey(KEY_IS_ENABLE_MUSIC_LIBRARY)
    private val navTabOrderKey = stringPreferencesKey(KEY_NAV_TAB_ORDER)
    private val hazeEffectTypeKey = stringPreferencesKey(KEY_HAZE_EFFECT_TYPE)
    private val hazeEffectIntensityKey = floatPreferencesKey(KEY_HAZE_EFFECT_INTENSITY)
    private val loggingEnabledKey = booleanPreferencesKey(KEY_LOGGING_ENABLED)
    private val logOverlayEnabledKey = booleanPreferencesKey(KEY_LOG_OVERLAY_ENABLED)

    var hazeEffectType: String = HAZE_EFFECT_TYPE_GLASS
    var hazeEffectIntensity: Float = DEFAULT_HAZE_EFFECT_INTENSITY

    var isLoggingEnabled: Boolean = false
    var isLogOverlayEnabled: Boolean = false

    var imMessageDeliveryType: String = IM_MESSAGE_DELIVERY_TYPE_RT
    var imBubbleAlignment: String = IM_BUBBLE_ALIGNMENT_START_END

    var isImMessageShowDate: Boolean = true
    var isImMessageDateShowSeconds: Boolean = false

    var isBackgroundIMEnable: Boolean = true

    var appFeatures: AppFeatures = AppFeatures()

    /** Order of the bottom navigation tabs, using the NAV_TAB_* keys. */
    var navTabOrder: List<String> = DEFAULT_NAV_TAB_ORDER

    override suspend fun init() {
        ModuleConfig.reload()
        prepareCoilConfig()
        prepareSettingsConfig()
    }

    /**
     * Work that is not required for the first UI/ViewModel initialization can be
     * scheduled after Purple is ready. Notification channels are a typical case.
     */
    suspend fun initDeferredComponents() {
        prepareNotificationsChanelConfig()
    }

    private suspend fun prepareSettingsConfig() {
        val preferences = appSettingsStore.preferences.first()
        isBackgroundIMEnable = preferences[imMessageReliabilityKey] ?: false
        imMessageDeliveryType = preferences[imMessageDeliveryTypeKey]
            ?: IM_MESSAGE_DELIVERY_TYPE_RT
        imBubbleAlignment = preferences[imBubbleAlignmentKey]
            ?: IM_BUBBLE_ALIGNMENT_START_END
        isImMessageShowDate = preferences[imMessageShowDateKey] ?: true
        isImMessageDateShowSeconds = preferences[imMessageDateShowSecondsKey] ?: false
        appFeatures = AppFeatures(
            homePageFeatures = HomePageFeatures(
                isEnableAppCentral = preferences[enableAppCentralKey] ?: true,
                isEnableOutSide = preferences[enableOutsideKey] ?: true,
                isEnableConversation = preferences[enableConversationKey] ?: true,
                isEnableMusicLibrary = preferences[enableMusicLibraryKey] ?: true
            )
        )
        val storedTabOrder = preferences[navTabOrderKey]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        navTabOrder = normalizeNavTabOrder(storedTabOrder)
        hazeEffectType = preferences[hazeEffectTypeKey] ?: HAZE_EFFECT_TYPE_GLASS
        hazeEffectIntensity = (preferences[hazeEffectIntensityKey]
            ?: DEFAULT_HAZE_EFFECT_INTENSITY)
            .coerceIn(0f, 1f)
        applyHazeSettingsToRuntime()
        isLoggingEnabled = preferences[loggingEnabledKey] ?: false
        isLogOverlayEnabled = preferences[logOverlayEnabledKey] ?: false
        PurpleLogger.current.enable = isLoggingEnabled
        LogOverlaySettings.visible = isLogOverlayEnabled
    }

    private fun applyHazeSettingsToRuntime() {
        HazeEffectSettings.effectType = if (hazeEffectType == HAZE_EFFECT_TYPE_BLUR) {
            HazeEffectType.BLUR
        } else {
            HazeEffectType.GLASS
        }
        HazeEffectSettings.intensity = hazeEffectIntensity.coerceIn(0f, 1f)
    }

    private fun prepareNotificationsChanelConfig() {
        val context = LocalApplication.current
        NotificationChannels.prepareToSystem(context)
    }

    private fun prepareCoilConfig() {
        val context = LocalApplication.current
        configCoil(context)
    }

    suspend fun onIMBubbleAlignmentChanged(alignment: String) {
        imBubbleAlignment = alignment
        appSettingsStore.put(imBubbleAlignmentKey, alignment)
    }

    suspend fun onIMMessageDeliveryTypeChanged(deliveryType: String) {
        imMessageDeliveryType = deliveryType
        appSettingsStore.put(imMessageDeliveryTypeKey, deliveryType)
    }

    suspend fun onIsIMMessageShowDateChanged(show: Boolean) {
        isImMessageShowDate = show
        appSettingsStore.put(imMessageShowDateKey, show)
    }

    suspend fun onIsIMMessageDateShowSecondsChanged(show: Boolean) {
        isImMessageDateShowSeconds = show
        appSettingsStore.put(imMessageDateShowSecondsKey, show)
    }

    suspend fun onIsIMMessageReliabilityChanged(show: Boolean) {
        isBackgroundIMEnable = show
        appSettingsStore.put(imMessageReliabilityKey, show)
    }

    fun applyHazeEffectType(type: String) {
        hazeEffectType =
            if (type == HAZE_EFFECT_TYPE_BLUR) HAZE_EFFECT_TYPE_BLUR else HAZE_EFFECT_TYPE_GLASS
        applyHazeSettingsToRuntime()
    }

    fun applyHazeEffectIntensity(intensity: Float) {
        hazeEffectIntensity = intensity.coerceIn(0f, 1f)
        applyHazeSettingsToRuntime()
    }

    suspend fun onHazeEffectTypeChanged(type: String) {
        applyHazeEffectType(type)
        appSettingsStore.put(hazeEffectTypeKey, hazeEffectType)
    }

    suspend fun onHazeEffectIntensityChanged(intensity: Float) {
        applyHazeEffectIntensity(intensity)
        appSettingsStore.put(hazeEffectIntensityKey, hazeEffectIntensity)
    }

    suspend fun onLoggingEnabledChanged(enabled: Boolean) {
        isLoggingEnabled = enabled
        PurpleLogger.current.enable = enabled
        appSettingsStore.put(loggingEnabledKey, enabled)
    }

    suspend fun onLogOverlayEnabledChanged(enabled: Boolean) {
        isLogOverlayEnabled = enabled
        LogOverlaySettings.visible = enabled
        appSettingsStore.put(logOverlayEnabledKey, enabled)
    }

    suspend fun onIsEnableAppCentralChanged(enable: Boolean) {
        appFeatures.homePageFeatures.isEnableAppCentral = enable
        appSettingsStore.put(enableAppCentralKey, enable)
    }

    suspend fun onIsEnableOutsideChanged(enable: Boolean) {
        appFeatures.homePageFeatures.isEnableOutSide = enable
        appSettingsStore.put(enableOutsideKey, enable)
    }

    suspend fun onIsEnableConversationChanged(enable: Boolean) {
        appFeatures.homePageFeatures.isEnableConversation = enable
        appSettingsStore.put(enableConversationKey, enable)
    }

    suspend fun onIsEnableMusicLibraryChanged(enable: Boolean) {
        appFeatures.homePageFeatures.isEnableMusicLibrary = enable
        appSettingsStore.put(enableMusicLibraryKey, enable)
    }

    suspend fun onNavTabOrderChanged(order: List<String>) {
        navTabOrder = normalizeNavTabOrder(order)
        appSettingsStore.put(navTabOrderKey, navTabOrder.joinToString(","))
    }

    private fun normalizeNavTabOrder(order: List<String>): List<String> {
        val known = ALL_NAV_TABS.toSet()
        val selected = order.filter { it in known }.distinct()
        return selected + ALL_NAV_TABS.filterNot { it in selected }
    }

    fun isAppFirstLaunch(): Flow<Boolean> {
        return flow {
            var isFirst = true
            appSettingsStore.edit { preferences ->
                isFirst = preferences[isAppFirstLaunchKey] ?: true
                if (isFirst) {
                    preferences[isAppFirstLaunchKey] = false
                }
            }
            emit(isFirst)
        }
    }
}

data class HomePageFeatures(
    var isEnableAppCentral: Boolean = true,
    var isEnableOutSide: Boolean = true,
    var isEnableConversation: Boolean = true,
    var isEnableMusicLibrary: Boolean = true,
)

data class AppFeatures(val homePageFeatures: HomePageFeatures = HomePageFeatures())
