package com.btscanner.app.bluetooth

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.btscanner.app.BtScannerApp
import com.btscanner.app.MainActivity
import com.btscanner.app.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Keeps the Bluetooth HID keyboard session alive while the app is in use and shows a
 * persistent status notification with a Disconnect action.
 */
class HidForegroundService : LifecycleService() {

    private val app get() = application as BtScannerApp
    private val manager get() = app.hidManager

    override fun onCreate() {
        super.onCreate()
        createChannel()
        if (!goForeground(manager.state.value)) {
            stopSelf()
            return
        }
        manager.start()

        lifecycleScope.launch {
            manager.state.collect { state ->
                getSystemService(NotificationManager::class.java)
                    .notify(NOTIFICATION_ID, buildNotification(state))
            }
        }
        lifecycleScope.launch {
            // Auto-reconnect: whenever the HID app becomes Ready (startup, Bluetooth toggled
            // back on, PC went to sleep), try the last PC once per Ready period.
            var attemptedThisReady = false
            manager.state.collect { state ->
                when (state) {
                    HidConnectionState.Ready -> if (!attemptedThisReady) {
                        attemptedThisReady = true
                        val s = app.settingsRepository.settings.first()
                        val address = s.lastConnectedDeviceAddress
                        if (s.autoReconnect && address != null && !manager.userDisconnected) {
                            delay(AUTO_RECONNECT_DELAY_MS)
                            if (manager.state.value == HidConnectionState.Ready && !manager.userDisconnected) {
                                manager.connect(address)
                            }
                        }
                    }
                    is HidConnectionState.Connected,
                    HidConnectionState.BluetoothOff,
                    HidConnectionState.Idle -> attemptedThisReady = false
                    else -> Unit
                }
            }
        }
        lifecycleScope.launch {
            manager.lastConnectedAddress.filterNotNull().collect { address ->
                app.settingsRepository.setLastConnectedDeviceAddress(address)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_DISCONNECT -> manager.disconnect()
            ACTION_STOP -> {
                manager.stop()
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            else -> manager.start()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        manager.stop()
        super.onDestroy()
    }

    private fun goForeground(state: HidConnectionState): Boolean = try {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(state),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            } else {
                0
            }
        )
        true
    } catch (e: Exception) {
        // Android 14+ throws if BLUETOOTH_CONNECT is not yet granted.
        Log.w(TAG, "Unable to enter foreground", e)
        false
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = getString(R.string.notification_channel_desc) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(state: HidConnectionState): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sym_barcode_scanner)
            .setColor(getColor(R.color.emerald))
            .setContentTitle(getString(R.string.app_name))
            .setContentText(state.label())
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (state.isConnected) {
            val disconnect = PendingIntent.getService(
                this, 1,
                Intent(this, HidForegroundService::class.java).setAction(ACTION_DISCONNECT),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, getString(R.string.action_disconnect), disconnect)
        }
        val stop = PendingIntent.getService(
            this, 2,
            Intent(this, HidForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        builder.addAction(0, getString(R.string.action_stop), stop)
        return builder.build()
    }

    companion object {
        private const val TAG = "HidForegroundService"
        private const val CHANNEL_ID = "hid_session"
        private const val NOTIFICATION_ID = 1001
        private const val AUTO_RECONNECT_DELAY_MS = 1_500L
        const val ACTION_DISCONNECT = "com.btscanner.app.action.DISCONNECT"
        const val ACTION_STOP = "com.btscanner.app.action.STOP"

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(
                    context, Intent(context, HidForegroundService::class.java)
                )
            } catch (e: Exception) {
                Log.w(TAG, "startForegroundService failed", e)
            }
        }
    }
}
