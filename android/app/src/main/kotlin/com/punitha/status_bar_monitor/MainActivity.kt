package com.punitha.status_bar_monitor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {

    private val channelName = "com.punitha.status_bar_monitor/stats"

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val statsPlugin = StatsPlugin(applicationContext)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, channelName)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "getStats" -> result.success(statsPlugin.getStats())

                    "startStatusBarNotification" -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                                != PackageManager.PERMISSION_GRANTED
                            ) {
                                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1002)
                                result.success(false)
                                return@setMethodCallHandler
                            }
                        }
                        startForegroundService(Intent(this, StatusBarService::class.java))
                        result.success(true)
                    }

                    "stopStatusBarNotification" -> {
                        stopService(Intent(this, StatusBarService::class.java))
                        result.success(true)
                    }

                    "isStatusBarNotificationActive" -> result.success(StatusBarService.isRunning)

                    else -> result.notImplemented()
                }
            }
    }
}
