package xcj.app.appsets.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object DataSyncScheduler {

    const val KEY_CONDITIONS = "conditions"

    const val CONDITIONS_FRIENDS = "friends"
    const val CONDITIONS_GROUPS = "groups"
    const val CONDITIONS_ALL = "$CONDITIONS_FRIENDS,$CONDITIONS_GROUPS"

    private const val UNIQUE_SERVER_SYNC = "user_data_sync_server"
    private const val UNIQUE_LOCAL_SYNC = "user_data_sync_local"

    fun startSyncAllFromServer(context: Context) {
        syncFromServer(context, CONDITIONS_ALL)
    }

    fun startSyncFriendsFromServer(context: Context) {
        syncFromServer(context, CONDITIONS_FRIENDS)
    }

    fun startSyncGroupsFromServer(context: Context) {
        syncFromServer(context, CONDITIONS_GROUPS)
    }

    fun startSyncAllFromLocal(context: Context) {
        syncFromLocal(context, CONDITIONS_ALL)
    }

    fun startSyncFriendsFromLocal(context: Context) {
        syncFromLocal(context, CONDITIONS_FRIENDS)
    }

    fun startSyncGroupsFromLocal(context: Context) {
        syncFromLocal(context, CONDITIONS_GROUPS)
    }

    private fun syncFromServer(context: Context, conditions: String) {
        // Do not require WorkManager's CONNECTIVITY constraint here. Some
        // networks (including common Chinese Wi-Fi / emulator networks) are
        // reported as partially connected, so JobScheduler keeps the work
        // unsatisfied forever even though normal HTTP requests work. The
        // worker itself retries with exponential backoff when the request fails.
        val syncRequest = OneTimeWorkRequestBuilder<ServerSyncWorker>()
            .setInputData(workDataOf(KEY_CONDITIONS to conditions))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        enqueue(context, uniqueName(UNIQUE_SERVER_SYNC, conditions), syncRequest)
    }

    private fun syncFromLocal(context: Context, conditions: String) {
        val syncRequest = OneTimeWorkRequestBuilder<LocalSyncWorker>()
            .setInputData(workDataOf(KEY_CONDITIONS to conditions))
            .build()
        enqueue(context, uniqueName(UNIQUE_LOCAL_SYNC, conditions), syncRequest)
    }

    private fun uniqueName(prefix: String, conditions: String): String {
        return prefix + "_" + conditions.replace(',', '_')
    }

    private fun enqueue(
        context: Context,
        uniqueName: String,
        syncRequest: OneTimeWorkRequest,
    ) {
        val lastSyncRequest = OneTimeWorkRequestBuilder<LastSyncWorker>().build()
        WorkManager.getInstance(context.applicationContext)
            .beginUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, syncRequest)
            .then(lastSyncRequest)
            .enqueue()
    }

}
