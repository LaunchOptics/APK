package com.launchoptics.osvirtualizer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.launchoptics.osvirtualizer.MainActivity
import com.launchoptics.osvirtualizer.OsVirtualizerApp
import com.launchoptics.osvirtualizer.R
import com.launchoptics.osvirtualizer.engine.AccelDecision
import com.launchoptics.osvirtualizer.engine.VmRuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Keeps the QEMU child process(es) alive while the app is backgrounded.
 * Android will kill background processes without a foreground service +
 * notification, and a booted guest OS is exactly the kind of long-running,
 * user-visible task that service type is for.
 */
class VmForegroundService : Service() {

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private val app get() = application as OsVirtualizerApp

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        scope.launch {
            app.qemuProcessManager.states.collect { states ->
                val runningCount = states.values.count { it is VmRuntimeState.Running }
                if (runningCount == 0 && states.values.none { it is VmRuntimeState.Starting || it is VmRuntimeState.Stopping }) {
                    stopSelf()
                } else {
                    startForeground(NOTIFICATION_ID, buildNotification(states))
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val vmId = intent.getLongExtra(EXTRA_VM_ID, -1L)
                if (vmId != -1L) {
                    startForeground(NOTIFICATION_ID, buildNotification(app.qemuProcessManager.states.value))
                    scope.launch {
                        val config = app.vmRepository.get(vmId) ?: return@launch
                        val vmDir = app.vmRepository.vmDirectory(vmId)
                        app.qemuProcessManager.start(config, vmDir)
                        app.vmRepository.touchLastBooted(vmId)
                    }
                }
            }
            ACTION_STOP -> {
                val vmId = intent.getLongExtra(EXTRA_VM_ID, -1L)
                if (vmId != -1L) {
                    scope.launch { app.qemuProcessManager.stop(vmId) }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(states: Map<Long, VmRuntimeState>): Notification {
        val running = states.entries.filter { it.value is VmRuntimeState.Running }
        val text = when {
            running.isEmpty() -> getString(R.string.notification_starting)
            else -> running.joinToString("; ") { (id, state) ->
                val accel = (state as VmRuntimeState.Running).accel
                val mode = if (accel.decision == AccelDecision.KVM) "KVM (near-native)" else "TCG (emulated)"
                "VM #$id: $mode"
            }
        }

        val contentIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "vm_runtime"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.launchoptics.osvirtualizer.action.START_VM"
        const val ACTION_STOP = "com.launchoptics.osvirtualizer.action.STOP_VM"
        const val EXTRA_VM_ID = "vm_id"

        fun start(context: Context, vmId: Long) {
            val intent = Intent(context, VmForegroundService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_VM_ID, vmId)
            context.startForegroundService(intent)
        }

        fun stop(context: Context, vmId: Long) {
            val intent = Intent(context, VmForegroundService::class.java)
                .setAction(ACTION_STOP)
                .putExtra(EXTRA_VM_ID, vmId)
            context.startService(intent)
        }
    }
}
