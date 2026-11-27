package xcj.app.appsets.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import xcj.app.appsets.db.room.repository.GroupInfoRepository
import xcj.app.appsets.db.room.repository.UserInfoRepository
import xcj.app.appsets.server.repository.UserRepository
import xcj.app.appsets.usecase.RelationsUseCase
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.appsets.server.request

class ServerSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    companion object {
        private const val TAG = "ServerSyncWorker"
        private const val MAX_RETRY_COUNT = 3
    }

    override suspend fun doWork(): Result {
        PurpleLogger.current.d(TAG, "doWork, thread:${Thread.currentThread()}")
        val conditions = inputData.getString(DataSyncScheduler.KEY_CONDITIONS)
        PurpleLogger.current.d(TAG, "doWork, conditions:${conditions}")

        if (conditions.isNullOrEmpty()) {
            return Result.failure()
        }
        val syncFriends = conditions.contains(DataSyncScheduler.CONDITIONS_FRIENDS)
        val syncGroups = conditions.contains(DataSyncScheduler.CONDITIONS_GROUPS)
        if (!syncFriends && !syncGroups) {
            return Result.failure()
        }

        if (syncFriends) {
            val friends = request {
                UserRepository.getInstance().getFriends()
            }.getOrNull()
            PurpleLogger.current.d(TAG, "doWork, friends:$friends")
            if (friends == null) {
                return retryOrFail()
            }
            if (friends.isNotEmpty()) {
                PurpleLogger.current.d(TAG, "doWork, add friends to local room db")
                UserInfoRepository.getInstance().addRelatedUserInfoList(friends)
                RelationsUseCase.getInstance()
                    .initRelatedUsersFromServer(friends.map { it.uid }.toSet())
            }
        }

        if (syncGroups) {
            val groups = request {
                UserRepository.getInstance().getChatGroups()
            }.getOrNull()
            PurpleLogger.current.d(TAG, "doWork, groups:$groups")
            if (groups == null) {
                return retryOrFail()
            }
            if (groups.isNotEmpty()) {
                val groupIdMap = mutableMapOf<String, Set<String>?>()
                groups.forEach {
                    groupIdMap[it.groupId] =
                        it.userInfoList?.map { userInfo -> userInfo.uid }?.toSet()
                }
                PurpleLogger.current.d(TAG, "doWork, add groups to local room db")
                GroupInfoRepository.getInstance().addRelatedGroupInfoList(groups)
                RelationsUseCase.getInstance().initRelatedGroupsFromServer(groupIdMap)
            }
        }
        return Result.success()
    }

    private fun retryOrFail(): Result {
        return if (runAttemptCount < MAX_RETRY_COUNT) {
            Result.retry()
        } else {
            Result.failure()
        }
    }
}
