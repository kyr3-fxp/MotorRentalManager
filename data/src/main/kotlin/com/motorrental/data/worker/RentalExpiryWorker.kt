package com.motorrental.data.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.motorrental.core.common.TimeProvider
import com.motorrental.domain.repository.RentalAlertScheduler
import com.motorrental.domain.repository.RentalRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@HiltWorker
class RentalExpiryWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val rentalRepository: RentalRepository,
    private val timeProvider: TimeProvider,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val rentalId = inputData.getString(KEY_RENTAL_ID) ?: return Result.success()
        val reference = inputData.getString(KEY_MOTO_REFERENCE).orEmpty().ifBlank { "Motocicleta" }

        // Marks overdue ONLY — never releases the motorcycle!
        rentalRepository.markOverdueRentals(timeProvider.nowInstant())

        val rental = rentalRepository.getRentalById(rentalId) ?: return Result.success()
        if (rental.isFinished) return Result.success()

        ensureChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val launchIntent = applicationContext.packageManager
            .getLaunchIntentForPackage(applicationContext.packageName)
        val pendingIntent = launchIntent?.let {
            android.app.PendingIntent.getActivity(
                applicationContext,
                rentalId.hashCode(),
                it,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Tiempo vencido: $reference")
            .setContentText("El alquiler finalizó. La moto permanece ocupada hasta confirmar devolución.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .apply {
                if (pendingIntent != null) setContentIntent(pendingIntent)
            }
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(rentalId.hashCode(), notification)
        }
        return Result.success()
    }

    private fun ensureChannel() {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Alertas de alquiler vencido",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Notifica cuando el tiempo contratado de una motocicleta llega a cero."
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "rental_expiry_alerts"
        const val KEY_RENTAL_ID = "rental_id"
        const val KEY_MOTO_REFERENCE = "moto_reference"
        fun workName(rentalId: String): String = "rental_expiry_$rentalId"
    }
}

@Singleton
class WorkManagerRentalAlertScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val timeProvider: TimeProvider,
) : RentalAlertScheduler {
    override fun scheduleExpiryAlert(
        rentalId: String,
        motorcycleReference: String,
        plannedEndAt: Instant,
    ) {
        val delayMillis = (plannedEndAt.toEpochMilli() - timeProvider.nowMillis()).coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<RentalExpiryWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    RentalExpiryWorker.KEY_RENTAL_ID to rentalId,
                    RentalExpiryWorker.KEY_MOTO_REFERENCE to motorcycleReference,
                ),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            RentalExpiryWorker.workName(rentalId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    override fun cancelExpiryAlert(rentalId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(RentalExpiryWorker.workName(rentalId))
    }
}
