package com.example.roulettenotify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

const val CHANNEL_ID = "roulette"
const val NOTIFICATION_ID = 1001

/**
 * ルーレット表示を呼び出す。
 * 画面ロック中は、フルスクリーン通知の仕組みでロック画面の上にルーレット画面が開く。
 * ロック解除中は、画面上部に通知が出て、タップするとルーレットが開く。
 */
fun showRouletteNotification(context: Context, text: String) {
    val nm = context.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(
        NotificationChannel(CHANNEL_ID, "ルーレット表示", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)       // 音はルーレット画面側で鳴らす
            enableVibration(false)
        }
    )
    val intent = Intent(context, RouletteActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        putExtra(RouletteActivity.EXTRA_TEXT, text)
    }
    val pi = PendingIntent.getActivity(
        context,
        (System.currentTimeMillis() % 100000).toInt(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val notification = Notification.Builder(context, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_notify_chat)
        .setContentTitle(text)               // ルーレットを開けない場合の代わりに、変換後の名前を文字で出す
        .setContentText("タップでルーレット表示")
        .setCategory(Notification.CATEGORY_MESSAGE)
        .setContentIntent(pi)
        .setFullScreenIntent(pi, true)
        .setAutoCancel(true)
        .setTimeoutAfter(15000)
        .build()
    nm.notify(NOTIFICATION_ID, notification)
}

/** 他のアプリに届いた通知を見張って、対象アプリのものだけルーレット表示につなぐ */
class NotifyListener : NotificationListenerService() {

    private val lastSeen = HashMap<String, Long>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return           // 自分自身の通知は無視
        val prefs = Prefs(this)
        if (sbn.packageName !in prefs.packages) return       // 対象アプリ以外は無視

        val n = sbn.notification
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return   // 音楽再生など常駐の通知
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return   // まとめ通知

        // 同じアプリの通知が続けて来ても、8秒に1回だけ表示する
        val key = sbn.packageName
        val now = SystemClock.elapsedRealtime()
        val prev = lastSeen[key]
        if (prev != null && now - prev < 8000) return
        lastSeen[key] = now

        val appLabel = try {
            val pm = packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (e: Exception) {
            sbn.packageName
        }
        showRouletteNotification(this, NameResolver.resolve(appLabel, prefs.aliases))
    }
}
