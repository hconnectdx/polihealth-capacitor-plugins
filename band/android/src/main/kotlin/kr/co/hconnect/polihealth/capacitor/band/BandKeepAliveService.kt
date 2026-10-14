package kr.co.hconnect.polihealth.capacitor.band

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log

/**
 * 밴드 연결을 살려두는 포그라운드 서비스.
 *
 * 없으면: 앱이 백그라운드로 가면 프로세스가 정리되거나 절전에 걸려 수신이 멈출 수 있다.
 * 일상 P1·P2 는 마지막 패킷(0xFF)까지 모아야 서버로 전송되므로, 중간에 멈추면 그 회차 데이터는 완성되지 못한다.
 * 본앱·테스터도 같은 방식(포그라운드 서비스 + WakeLock)을 쓴다.
 * (측정 직후 ~34초 주기로 반복되는 status 8 끊김은 밴드 쪽 동작이라 이 서비스로 막을 수 없다 — 재연결로 대응)
 *
 * connect() 부터 disconnect()/disconnectAll() 까지 유지한다. 일시적인 끊김마다 껐다 켜면,
 * 앱이 백그라운드일 때(Android 12+) 포그라운드 서비스를 다시 시작할 수 없어 재연결 후 보호가 사라진다.
 */
class BandKeepAliveService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat(
            title = intent?.getStringExtra(EXTRA_TITLE) ?: DEFAULT_TITLE,
            text = intent?.getStringExtra(EXTRA_TEXT) ?: DEFAULT_TEXT,
        )
        // 포그라운드 서비스만으로는 CPU 절전까지 막지 못한다.
        if (wakeLock?.isHeld != true) {
            wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "polihealth:band")
                .apply { setReferenceCounted(false); acquire(MAX_HOLD_MS) }
        }
        return START_STICKY
    }

    private fun startForegroundCompat(title: String, text: String) {
        // 알림 채널은 Android 8(API 26)부터 있다. 그 아래는 채널 없이 만든다.
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "밴드 연결", NotificationManager.IMPORTANCE_LOW)
                )
            }
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val notification: Notification = builder
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PoliBandKeepAlive"
        private const val CHANNEL_ID = "polihealth_band_keep_alive"
        private const val NOTIFICATION_ID = 21001
        private const val MAX_HOLD_MS = 10 * 60 * 60 * 1000L // 수면 측정(최대 8시간)을 덮을 만큼
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_TEXT = "text"
        const val DEFAULT_TITLE = "밴드 연결 유지 중"
        const val DEFAULT_TEXT = "측정 데이터를 받는 동안 연결을 유지합니다"

        /** @return 시작에 성공했는지 (앱이 백그라운드면 Android 12+ 에서 실패할 수 있다) */
        fun start(context: Context, title: String?, text: String?): Boolean = try {
            val intent = Intent(context, BandKeepAliveService::class.java)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_TEXT, text)
            // startForegroundService 는 Android 8(API 26)부터 있다.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "연결 유지 서비스 시작 실패: ${e.message}")
            false
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BandKeepAliveService::class.java))
        }
    }
}
