package xcj.app.launcher.ui.compose.standard_home

import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import kotlinx.coroutines.launch
import xcj.app.launcher.ui.model.AppStyle
import xcj.app.launcher.ui.model.StyledAppDefinition
import xcj.app.starter.android.datastore.PreferencesStore
import xcj.app.starter.android.datastore.preferencesStore
import xcj.app.starter.android.util.PackageUtil
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.LocalApplication

class StandardWindowHomeViewModel : ViewModel() {

    val apps: MutableList<StyledAppDefinition> = mutableStateListOf()

    val settings: MutableState<AppsPageSettings> = mutableStateOf(AppsPageSettings())
    private val store: PreferencesStore by lazy {
        preferencesStore(AppsPageSettings.SHARE_PREFERENCES_NAME)
    }
    private val gson = Gson()

    private var isPrepared = false

    init {
        viewModelScope.launch {
            restoreSettings()
        }
    }

    private suspend fun restoreSettings() {
        AppsPageSettings.restore(
            store,
            gson
        )?.let {
            settings.value = it
        }
    }

    private fun saveSettings(settings: AppsPageSettings) {
        viewModelScope.launch {
            AppsPageSettings.save(store, gson, settings)
        }
    }

    fun prepare(context: Context) {
        if (isPrepared) {
            return
        }
        isPrepared = true
        val launcherIntentAppDefinitionListFlow =
            PackageUtil.getLauncherIntentAppDefinitionListFlow(context)
        viewModelScope.launch {
            launcherIntentAppDefinitionListFlow.collect { appDefinitionList ->
                val styledAppDefinitions = appDefinitionList.map { appDefinition ->
                    StyledAppDefinition(appDefinition = appDefinition, style = AppStyle())
                }
                apps.clear()
                apps.addAll(styledAppDefinitions)
            }
        }
    }

    fun updateSettingsColor(color: Color?, whatColorToChange: Int) {
        val appsPageSettings = settings.value
        when (whatColorToChange) {
            AppsPageSettings.PAGE_BACKGROUND -> {
                settings.value =
                    appsPageSettings.copy(
                        pageBackgroundState = WindowHomeBackgroundState.Color(color = color?.toArgb())
                    )
            }

            AppsPageSettings.SEARCH_PAGE_APP_NAME_COLOR -> {
                if (color == null) {
                    return
                }
                settings.value =
                    appsPageSettings.copy(
                        searchPageAppNameColor = color.toArgb()
                    )
            }

            AppsPageSettings.APP_CARD_BACKGROUND -> {
                settings.value =
                    appsPageSettings.copy(
                        appCardBackgroundState = WindowHomeBackgroundState.Color(color = color?.toArgb())
                    )
            }

            AppsPageSettings.APP_CARD_APP_NAME_COLOR -> {
                if (color == null) {
                    return
                }
                settings.value =
                    appsPageSettings.copy(
                        appCardAppNameColor = color.toArgb()
                    )
            }
        }
        saveSettings(settings.value)
    }

    fun updateSettingsAppCountOnLine(count: Int) {
        settings.value = settings.value.copy(appCountOnLine = count)
        saveSettings(settings.value)
    }

    fun updateSettingsAppIconSize(size: Int) {
        settings.value = settings.value.copy(appIconSize = size)
        saveSettings(settings.value)
    }

    fun updateSettingsAppNameFontSize(size: Int) {
        settings.value = settings.value.copy(appNameFontSize = size)
        saveSettings(settings.value)
    }

    fun updateSettingsAppCardSpace(size: Int) {
        settings.value = settings.value.copy(appCardSpace = size)
        saveSettings(settings.value)
    }

    fun updateExistApp(styledApp: StyledAppDefinition) {
        val indexOfFirst = apps.indexOfFirst { it.appDefinition.id == styledApp.appDefinition.id }
        if (indexOfFirst == -1) {
            return
        }
        PurpleLogger.current.d("blue", "updateExistApp")
        apps.removeAt(indexOfFirst)
        apps.add(indexOfFirst, styledApp)
    }
}