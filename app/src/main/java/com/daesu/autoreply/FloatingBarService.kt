package com.daesu.autoreply

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class FloatingBarService : Service() {

    private lateinit var wm: WindowManager
    private var barView: View? = null
    private lateinit var tvDot: TextView
    private lateinit var btnPlay: Button

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundCompat()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showBar()
    }

    private fun startForegroundCompat() {
        val chId = "floating_bar"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(chId, "플로팅 바", NotificationManager.IMPORTANCE_LOW)
            )
            startForeground(
                1001,
                Notification.Builder(this, chId)
                    .setContentTitle("톡 자동답장 v2 실행 중")
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .build()
            )
        }
    }

    private fun showBar() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 12, 24, 12)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE1F2937"))
                cornerRadius = 60f
            }
        }

        tvDot = TextView(this).apply {
            textSize = 13f
            setPadding(0, 0, 16, 0)
        }
        btnPlay = Button(this).apply {
            textSize = 12f
            setOnClickListener {
                AppState.isRunning = !AppState.isRunning
                AppState.addLog("안내", if (AppState.isRunning) "자동답장 시작 (ON)" else "자동답장 일시정지 (OFF)")
                refreshUi()
            }
        }
        val btnClose = Button(this).apply {
            text = "닫기"
            textSize = 12f
            setOnClickListener {
                AppState.isRunning = false
                stopSelf()
            }
        }

        root.addView(tvDot)
        root.addView(btnPlay)
        root.addView(btnClose)
        barView = root
        refreshUi()

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 140
        }

        var startX = 0; var startY = 0; var touchX = 0f; var touchY = 0f
        root.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x; startY = lp.y; touchX = ev.rawX; touchY = ev.rawY; true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = startX + (ev.rawX - touchX).toInt()
                    lp.y = startY + (ev.rawY - touchY).toInt()
                    wm.updateViewLayout(root, lp); true
                }
                else -> false
            }
        }

        wm.addView(root, lp)
    }

    private fun refreshUi() {
        if (AppState.isRunning) {
            tvDot.text = "● ON"
            tvDot.setTextColor(Color.parseColor("#4ADE80"))
            btnPlay.text = "정지"
        } else {
            tvDot.text = "● OFF"
            tvDot.setTextColor(Color.parseColor("#D1D5DB"))
            btnPlay.text = "시작"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        barView?.let { wm.removeView(it) }
        barView = null
        AppState.isRunning = false
    }
}
