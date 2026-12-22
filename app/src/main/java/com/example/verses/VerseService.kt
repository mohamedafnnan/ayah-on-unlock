package com.example.verses

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray

class VerseService : Service() {

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var card: View? = null
    private var lastShown = 0L
    private val hideRunnable = Runnable { hide() }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_USER_PRESENT -> showVerse()
                Intent.ACTION_SCREEN_ON -> {
                    val km = getSystemService(KeyguardManager::class.java)
                    if (!km.isKeyguardLocked) showVerse()
                }
            }
        }
    }

    // TODO(Phase 2): Orphaned unregistered service (PERF-08); pending user approval for removal.
    @SuppressLint("ForegroundServiceType")
    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WindowManager::class.java)

        val channelId = "verse_service"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channelId, "Verse service", NotificationManager.IMPORTANCE_MIN)
        )
        val notification = Notification.Builder(this, channelId)
            .setContentTitle("Ayah on Unlock is running")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterReceiver(receiver)
        hide()
        super.onDestroy()
    }

    private fun loadVerses(): List<Triple<String, String, String>> {
        val text = assets.open("verses.json").bufferedReader().use { it.readText() }
        val arr = JSONArray(text)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Triple(o.getString("ar"), o.getString("en"), o.getString("ref"))
        }
    }

    private fun showVerse() {
        if (!Settings.canDrawOverlays(this)) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastShown < 2000) return
        lastShown = now
        hide()

        val (ar, en, ref) = loadVerses().random()
        val dp = resources.displayMetrics.density
        val pad = (20 * dp).toInt()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F2102A22"))
                cornerRadius = 20 * dp
            }
            setOnClickListener { hide() }
        }
        layout.addView(TextView(this).apply {
            text = ar
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
        })
        layout.addView(TextView(this).apply {
            text = en
            textSize = 15f
            setTextColor(Color.parseColor("#DDEEE6"))
            gravity = Gravity.CENTER
            setPadding(0, (12 * dp).toInt(), 0, 0)
        })
        layout.addView(TextView(this).apply {
            text = ref
            textSize = 12f
            setTextColor(Color.parseColor("#9BBFAE"))
            gravity = Gravity.CENTER
            setPadding(0, (8 * dp).toInt(), 0, 0)
        })

        val params = WindowManager.LayoutParams(
            resources.displayMetrics.widthPixels - (32 * dp).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (64 * dp).toInt()
        }

        wm.addView(layout, params)
        card = layout
        handler.postDelayed(hideRunnable, 10_000)
    }

    private fun hide() {
        handler.removeCallbacks(hideRunnable)
        card?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        card = null
    }
}
