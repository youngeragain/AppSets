package xcj.app.compose_addons.sage

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import xcj.app.compose_addons.purple_module.ModuleConstant
import xcj.app.compose_share.dynamic.AbstractStateHolder
import xcj.app.starter.android.datastore.PreferencesStore
import xcj.app.starter.android.datastore.preferencesStore
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.LocalPurpleCoroutineScope
import java.util.Calendar

class SageStatesHolder : AbstractStateHolder() {
    companion object {
        private const val TAG = "SageStatesHolder"
        private const val KEY_SAGE_TIMES = "Sage_Times"
        private val sageTimesKey = stringPreferencesKey(KEY_SAGE_TIMES)
    }

    private val store: PreferencesStore by lazy {
        preferencesStore(ModuleConstant.MODULE_SHARED_PREFERENCES_DEFAULT)
    }

    val isCheckToday: MutableState<Boolean> = mutableStateOf(false)
    val checkedDays: MutableState<Int> = mutableIntStateOf(0)
    val maxContinuousInterval: MutableState<Int> = mutableIntStateOf(0)

    override fun onUnLoad() {
        LocalPurpleCoroutineScope.current.launch {
            try {
                store.remove(sageTimesKey)
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (exception: Exception) {
                PurpleLogger.current.d(TAG, "onUnLoad fail:" + exception.message)
            }
        }
    }

    override fun onInit() {
        PurpleLogger.current.d(TAG, "onInit")
        LocalPurpleCoroutineScope.current.launch {
            try {
                val sageTimesJson = store.get(sageTimesKey, "")
                if (sageTimesJson.isEmpty())
                    return@launch
                val sageTimeWrapper = Gson().fromJson(sageTimesJson, SageTimeWrapper::class.java)
                val calendar = Calendar.getInstance()
                val todayHours = calendar.get(Calendar.HOUR_OF_DAY)
                val minutes = calendar.get(Calendar.MINUTE)
                val seconds = calendar.get(Calendar.SECOND)
                val todayMills = minutes * 60000 + seconds * 1000 + todayHours * 3600000
                val todayStartTimeMills = calendar.timeInMillis - todayMills
                val todayEndTimeMills = calendar.timeInMillis + 86_400_000
                var tempInterval = 1
                var max = tempInterval
                for ((index, dateTime) in sageTimeWrapper.dateTimes.withIndex()) {
                    if (index > 0) {
                        val difference = dateTime - sageTimeWrapper.dateTimes[index - 1]
                        if (difference > 86_400_000 && difference < 86_400_000 * 2) {
                            tempInterval += 1
                        } else {
                            tempInterval = 1
                        }
                        max = tempInterval.coerceAtLeast(max)
                    }
                    if (dateTime > todayStartTimeMills && dateTime < todayEndTimeMills) {
                        isCheckToday.value = true
                    }
                }
                maxContinuousInterval.value = max
                checkedDays.value = sageTimeWrapper.dateTimes.size
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (exception: Exception) {
                PurpleLogger.current.d(TAG, "onInit fail:" + exception.message)
            }
        }
    }

    fun setChecked() {
        LocalPurpleCoroutineScope.current.launch {
            try {
                val sageTimesJson = store.get(sageTimesKey, "")
                val gson = Gson()
                val sageTimeWrapper: SageTimeWrapper = if (sageTimesJson.isEmpty()) {
                    SageTimeWrapper(mutableListOf())
                } else {
                    gson.fromJson(sageTimesJson, SageTimeWrapper::class.java)
                }
                sageTimeWrapper.dateTimes.add(System.currentTimeMillis())
                store.put(sageTimesKey, gson.toJson(sageTimeWrapper))
                isCheckToday.value = true
                checkedDays.value = checkedDays.value + 1
                maxContinuousInterval.value = maxContinuousInterval.value + 1
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (exception: Exception) {
                PurpleLogger.current.d(TAG, "setChecked fail:" + exception.message)
            }
        }
    }
}
