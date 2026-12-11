package com.amixer.app

import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class AmixerApp : Application()

class VolumeService : Service() {
    companion object {
        fun start(c: Context) {
            try { ContextCompat.startForegroundService(c, Intent(c, VolumeService::class.java)) } catch (_: Throwable) { }
        }
        fun stop(c: Context) {
            try { c.stopService(Intent(c, VolumeService::class.java)) } catch (_: Throwable) { }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val stream = i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
            if (KeyService.running && Prefs.bool(c, "replace", true)) {
                PanelHost.refresh()
            } else if (Prefs.bool(c, "auto", true)) {
                PanelHost.show(c, stream)
            }
        }
    }

    private val playback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            Bg.io.execute { try { PerApp.applySaved(applicationContext) } catch (_: Throwable) { } }
        }
    }

    // Headphones connected / disconnected: refresh the panel and re-apply the levels saved for that output.
    private val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) = changed()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) = changed()
        private fun changed() {
            PanelHost.reload()
            Handler(Looper.getMainLooper()).postDelayed({
                Bg.io.execute { try { PerApp.applySaved(applicationContext) } catch (_: Throwable) { } }
            }, 900)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Str.isAr = Prefs.arabic(this)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("amixer", "Amixer", NotificationManager.IMPORTANCE_MIN))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, "amixer")
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("Amixer")
            .setContentText(Str.t("notif_text"))
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        try {
            ServiceCompat.startForeground(
                this, 7, n,
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
        } catch (_: Throwable) { }
        ContextCompat.registerReceiver(
            this, receiver, IntentFilter("android.media.VOLUME_CHANGED_ACTION"), ContextCompat.RECEIVER_EXPORTED)
        try {
            Aud.am(this).registerAudioPlaybackCallback(playback, Handler(Looper.getMainLooper()))
        } catch (_: Throwable) { }
        try {
            Aud.am(this).registerAudioDeviceCallback(devices, Handler(Looper.getMainLooper()))
        } catch (_: Throwable) { }
        Bg.io.execute { try { Access.autoSetup(applicationContext) } catch (_: Throwable) { } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (_: Throwable) { }
        try { Aud.am(this).unregisterAudioPlaybackCallback(playback) } catch (_: Throwable) { }
        try { Aud.am(this).unregisterAudioDeviceCallback(devices) } catch (_: Throwable) { }
        super.onDestroy()
    }
}

class KeyService : AccessibilityService() {
    companion object {
        @Volatile var running = false
        @Volatile var foreground: String? = null
    }

    override fun onServiceConnected() {
        running = true
        super.onServiceConnected()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        running = false
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val p = e.packageName?.toString()
            if (p != null && p != packageName && p != "com.android.systemui") foreground = p
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!Prefs.bool(this, "replace", true)) return false
        val code = event.keyCode
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        if (event.action == KeyEvent.ACTION_DOWN) {
            val stream = Aud.primaryStream(this)
            Aud.adjust(this, stream, code == KeyEvent.KEYCODE_VOLUME_UP)
            PanelHost.show(this, stream)
        }
        return true
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Prefs.bool(c, "service", true)) VolumeService.start(c)
    }
}
