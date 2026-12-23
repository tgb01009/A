package com.daesu.autoreply

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvLogs: TextView
    private lateinit var tvTestResult: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val logListener: () -> Unit = { runOnUiThread { tvLogs.text = AppState.dumpLogs() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        tvLogs = findViewById(R.id.tvLogs)
        tvTestResult = findViewById(R.id.tvTestResult)
        val etTest = findViewById<EditText>(R.id.etTestInput)

        findViewById<Button>(R.id.btnFloating).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "먼저 '다른 앱 위에 표시' 권한을 켜 주세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val i = Intent(this, FloatingBarService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        }

        findViewById<Button>(R.id.btnAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }

        findViewById<Button>(R.id.btnTestReply).setOnClickListener {
            val out = ReplyEngine.generate("test", etTest.text.toString())
            tvTestResult.text = if (out == ReplyEngine.PHOTO_TOKEN) "결과: [5단계 사진 자동 전송]" else "결과: \"$out\" (${out.length}자)"
        }

        findViewById<Button>(R.id.btnDump).setOnClickListener {
            if (AutoReplyAccessibilityService.instance == null) {
                Toast.makeText(this, "먼저 접근성 서비스를 켜 주세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            Toast.makeText(this, "5초 안에 대화 목록 화면으로 이동하세요!", Toast.LENGTH_SHORT).show()
            handler.postDelayed({
                AutoReplyAccessibilityService.instance?.dumpCurrentScreen()
                Toast.makeText(this, "화면 구조 기록 완료! 공유/복사를 눌러 주세요.", Toast.LENGTH_SHORT).show()
            }, 5000L)
        }

        findViewById<Button>(R.id.btnShareDump).setOnClickListener {
            val dump = AppState.lastScreenDump
            if (dump.isBlank()) {
                Toast.makeText(this, "먼저 '화면 구조 찍기(5초)'를 눌러 주세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "톡 자동답장 v2 화면 구조 로그")
                putExtra(Intent.EXTRA_TEXT, dump)
            }
            startActivity(Intent.createChooser(send, "화면 구조 로그 공유/복사"))
        }

        findViewById<Button>(R.id.btnClearLogs).setOnClickListener {
            AppState.clearLogs()
        }

        AppState.addListener(logListener)
        tvLogs.text = AppState.dumpLogs()
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onDestroy() {
        super.onDestroy()
        AppState.removeListener(logListener)
    }

    private fun refreshStatus() {
        val acc = AutoReplyAccessibilityService.instance != null
        val ov = Settings.canDrawOverlays(this)
        tvStatus.text = "접근성: ${if (acc) "켜짐" else "꺼짐"} · 플로팅 권한: ${if (ov) "허용" else "꺼짐"} · 대상 앱: ${TargetApps.PACKAGES.size}개"
    }
}
