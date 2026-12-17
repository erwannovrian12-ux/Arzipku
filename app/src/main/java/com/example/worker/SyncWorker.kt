package com.example.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.repository.SyncResult
import com.example.data.repository.VaultRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val vaultRepository: VaultRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return when (vaultRepository.syncWithDrive()) {
            is SyncResult.Success -> Result.success()
            is SyncResult.Offline -> Result.retry()
            is SyncResult.NeedsAuth -> Result.failure()
            is SyncResult.Error -> Result.retry()
        }
    }
}
