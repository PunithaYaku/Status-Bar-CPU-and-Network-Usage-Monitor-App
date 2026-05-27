package com.punitha.status_bar_monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper

class StatusBarService : Service() {

    companion object {
        const val NOTIFICATION_ID = 1001
        const val CHANNEL_ID      = "status_stats_v6"
        var isRunning             = false
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var statsPlugin: StatsPlugin

    private val tick = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 1000) }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        statsPlugin = StatsPlugin(applicationContext)
        val nm = getSystemService(NotificationManager::class.java)
        listOf("status_stats","status_stats_v2","status_stats_v3","status_stats_v4","status_stats_v5")
            .forEach { nm.deleteNotificationChannel(it) }
        createChannel(nm)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = buildNotification("0%", "0.00M")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else
            startForeground(NOTIFICATION_ID, n)
        handler.post(tick)
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    private fun refresh() {
        val data  = statsPlugin.getStats()
        val cpu   = (data["cpu"]         as Double).toInt()
        val net   = data["networkSpeed"] as Double

        val cpuText = "%02d%%".format(minOf(cpu, 99))
        val netText = formatNet(net)

        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(cpuText, netText))
    }

    // Always returns exactly 5 chars (4-char number + 1-char unit) so the icon width never shifts.
    // %4.1f = field width 4, 1 decimal → " 0.0" to "99.9"; %4.0f = width 4, no decimal → " 100" to " 999"
    private fun formatNet(bps: Double): String {
        val kb = bps / 1024.0
        val mb = bps / (1024.0 * 1024.0)
        return when {
            kb < 100.0  -> "%4.1fK".format(kb)
            mb < 100.0  -> "%4.1fM".format(mb)
            else        -> "%4.0fM".format(mb)
        }
    }

    private fun buildNotification(line1: String, line2: String): Notification {
        val launch = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(Icon.createWithBitmap(buildIcon(line1, line2)))
            .setContentTitle("CPU $line1  ·  $line2/s")
            .setOngoing(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_STATUS)
            .setContentIntent(launch)
            .build()
    }

    // Two-line status bar icon. Line 1 (CPU%) gets 65% of height, line 2 (speed) gets 35%.
    // Short strings keep the bitmap narrow → Android scales it less → text renders larger.
    private fun buildIcon(line1: String, line2: String): Bitmap {
        val iconPx = iconSizePx()

        val paint1 = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.WHITE; typeface = Typeface.MONOSPACE; isFakeBoldText = true
            textSize = iconPx * 0.65f
        }
        val paint2 = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.WHITE; typeface = Typeface.MONOSPACE; isFakeBoldText = true
            textSize = iconPx * 0.35f
        }
        val fm1 = Paint.FontMetrics(); paint1.getFontMetrics(fm1)
        val fm2 = Paint.FontMetrics(); paint2.getFontMetrics(fm2)

        val combinedH = (-fm1.ascent + fm1.descent) + (-fm2.ascent + fm2.descent)
        if (combinedH > iconPx) {
            val scale = iconPx / combinedH
            paint1.textSize *= scale; paint1.getFontMetrics(fm1)
            paint2.textSize *= scale; paint2.getFontMetrics(fm2)
        }

        val y1 = -fm1.ascent
        val y2 = iconPx.toFloat() - fm2.descent

        // Bitmap sized to actual strings — narrower bitmap = less downscaling by Android = larger visible text.
        val r1 = Rect(); paint1.getTextBounds(line1, 0, line1.length, r1)
        val r2 = Rect(); paint2.getTextBounds(line2, 0, line2.length, r2)
        val bw = maxOf(r1.width(), r2.width()) + 2

        val bm = Bitmap.createBitmap(bw, iconPx, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bm)
        cv.drawText(line1, (-r1.left).toFloat(), y1, paint1)
        cv.drawText(line2, (-r2.left).toFloat(), y2, paint2)
        return bm
    }

    private fun iconSizePx(): Int {
        val barId = resources.getIdentifier("status_bar_height", "dimen", "android")
        if (barId != 0) return resources.getDimensionPixelSize(barId)
        val iconId = resources.getIdentifier("status_bar_icon_size", "dimen", "android")
        return if (iconId != 0) resources.getDimensionPixelSize(iconId)
               else (24f * resources.displayMetrics.density).toInt()
    }

    private fun createChannel(nm: NotificationManager) {
        val ch = NotificationChannel(CHANNEL_ID, "System Stats", NotificationManager.IMPORTANCE_LOW).apply {
            description = "CPU% and network speed as a two-line status bar icon"
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        nm.createNotificationChannel(ch)
    }
}
