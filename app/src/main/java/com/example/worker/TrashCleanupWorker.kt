package com.example.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.LocalFileCacheManager
import com.example.data.local.dao.DocumentDao
import com.example.data.remote.AuthManager
import com.example.data.remote.DriveApiService
import com.example.util.NetworkMonitor
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class TrashCleanupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val documentDao: DocumentDao,
    private val localFileCache: LocalFileCacheManager,
    private val driveApi: DriveApiService,
    private val authManager: AuthManager,
    private val networkMonitor: NetworkMonitor
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!networkMonitor.checkCurrentConnectivity()) return Result.retry()
        val token = authManager.refreshDriveTokenSilently()
        if (token.isNullOrBlank()) return Result.success()

        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30)
        val expiredDocs = documentDao.getExpiredTrashedDocuments(cutoff)
        for (doc in expiredDocs) {
            if (doc.driveFileId != null) {
                val resp = runCatching { driveApi.deleteFile(doc.driveFileId) }.getOrNull()
                if (resp == null || (!resp.isSuccessful && resp.code() != 404)) {
                    continue
                }
            }
            localFileCache.deleteCachedFile(doc.localCachedPath)
            documentDao.deleteById(doc.id)
        }
        return Result.success()
    }
}
