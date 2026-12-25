package com.daesu.autoreply

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.random.Random

class AutoReplyAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: AutoReplyAccessibilityService? = null
        private const val STEP_DELAY_MS = 1000L
        private const val IDLE_REFRESH_MS = 10_000L
        private const val BUSY_SAFETY_MS = 35_000L
    }

    private val handler = Handler(Looper.getMainLooper())
    private var busy = false
    private var busyStartedAt = 0L
    private var lastRefreshAt = 0L
    private var lastRepliedIncoming = ""
    private var lastRepliedAt = 0L
    private val repliedKeys = HashSet<String>()

    private val tickRunnable = object : Runnable {
        override fun run() {
            try {
                if (AppState.isRunning) tick()
            } catch (t: Throwable) {
                busy = false
                AppState.addLog("오류", "틱 오류: ${t.javaClass.simpleName} ${t.message}")
            }
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        AppState.addLog("안내", "접근성 서비스 연결됨 (v2.2.5 순차 실행 모드)")
        handler.postDelayed(tickRunnable, 1000L)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Sequential loop handles actions strictly one after another.
    }

    override fun onInterrupt() {
        busy = false
        AppState.addLog("안내", "접근성 서비스 일시 중단")
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(tickRunnable)
        instance = null
    }

    private fun startBusy() {
        busy = true
        busyStartedAt = System.currentTimeMillis()
    }

    private fun finishBusy() {
        handler.postDelayed({
            busy = false
        }, STEP_DELAY_MS)
    }

    private fun afterStep(block: () -> Unit) {
        handler.postDelayed({
            try {
                if (AppState.isRunning) block() else busy = false
            } catch (t: Throwable) {
                busy = false
                AppState.addLog("오류", "단계 오류: ${t.javaClass.simpleName} ${t.message}")
            }
        }, STEP_DELAY_MS)
    }

    private fun tapAndThen(x: Float, y: Float, onDone: () -> Unit) {
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x, y)
        }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 70L))
            .build()
        val dispatched = dispatchGesture(g, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                afterStep(onDone)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                afterStep(onDone)
            }
        }, handler)
        if (!dispatched) {
            afterStep(onDone)
        }
    }

    private fun swipeAndThen(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        durationMs: Long,
        onDone: () -> Unit
    ) {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()
        val dispatched = dispatchGesture(g, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                afterStep(onDone)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                afterStep(onDone)
            }
        }, handler)
        if (!dispatched) {
            afterStep(onDone)
        }
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        if (busy) {
            if (now - busyStartedAt > BUSY_SAFETY_MS) {
                busy = false
                AppState.addLog("안내", "대기 타임아웃으로 상태 초기화")
            }
            return
        }

        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString()
        if (!TargetApps.isTarget(pkg)) return

        // 1) Inside a chat room (EditText present)
        val edit = findEditable(root)
        if (edit != null) {
            val incoming = findLatestIncomingText(root, edit)
            if (!incoming.isNullOrBlank()) {
                if (incoming == lastRepliedIncoming && now - lastRepliedAt < 60_000L) {
                    // Already replied to this exact message: just exit back to chat list cleanly
                    startBusy()
                    backToListStep(1) { refreshAfterReturnThenRelease() }
                    return
                }
                val reply = ReplyEngine.generate(pkg ?: "room", incoming)
                lastRepliedIncoming = incoming
                lastRepliedAt = now
                startBusy()
                if (reply == ReplyEngine.PHOTO_TOKEN) {
                    AppState.addLog("사진", "인식 단어 없음 → 사진 5단계 순차 전송 시작")
                    runPhotoStep(1, Random.nextInt(6)) {
                        backToListStep(1) { refreshAfterReturnThenRelease() }
                    }
                } else {
                    AppState.addLog("답장", "상대: \"$incoming\" → 보내기: \"$reply\"")
                    runTextReplySequence(edit, reply) {
                        backToListStep(1) { refreshAfterReturnThenRelease() }
                    }
                }
            }
            return
        }

        // Back on chat list: clear room lock memory for the next message
        lastRepliedIncoming = ""

        // 2) Chat list: click right-side red unread badge
        val badge = findRightRedBadge(root)
        if (badge != null) {
            val r = Rect()
            badge.getBoundsInScreen(r)
            val txt = badge.text?.toString()?.trim() ?: badge.contentDescription?.toString()?.trim() ?: "배지"
            AppState.addLog("감지", "빨간 동그라미($txt) 클릭 (${r.centerX()}, ${r.centerY()})")
            startBusy()
            tapAndThen(r.centerX().toFloat(), r.centerY().toFloat()) {
                busy = false
            }
            return
        }

        // 3) Fallback: click right edge of "새 대화" row
        val newChatBadge = findNewChatRowRightEdge(root)
        if (newChatBadge != null) {
            val (x, y) = newChatBadge
            AppState.addLog("감지", "'새 대화' 행 오른쪽 클릭 (${x.toInt()}, ${y.toInt()})")
            startBusy()
            tapAndThen(x, y) {
                busy = false
            }
            return
        }

        // 4) Idle on chat list: pull-to-refresh every 10s
        if (now - lastRefreshAt >= IDLE_REFRESH_MS) {
            lastRefreshAt = now
            startBusy()
            AppState.addLog("새로고침", "대기 중 → 위에서 아래로 당겨서 새로고침")
            pullToRefreshAndThen {
                busy = false
            }
        }
    }

    private fun runTextReplySequence(edit: AccessibilityNodeInfo, reply: String, onDone: () -> Unit) {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, reply)
        }
        edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        afterStep {
            clickSendStep(1, onDone)
        }
    }

    private fun clickSendStep(attempt: Int, onDone: () -> Unit) {
        val fresh = rootInActiveWindow
        val sendBtn = fresh?.let { findSendButton(it) }
        val dm = resources.displayMetrics
        val tx: Float
        val ty: Float
        if (sendBtn != null) {
            val r = Rect()
            sendBtn.getBoundsInScreen(r)
            if (sendBtn.isClickable) {
                sendBtn.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            tx = if (!r.isEmpty) r.centerX().toFloat() else dm.widthPixels * 0.87f
            ty = if (!r.isEmpty) r.centerY().toFloat() else dm.heightPixels * 0.865f
            AppState.addLog("전송", "전송 버튼 클릭 ($attempt/3) (${tx.toInt()}, ${ty.toInt()})")
        } else {
            tx = dm.widthPixels * 0.87f
            ty = dm.heightPixels * 0.865f
            AppState.addLog("전송", "전송 좌표 클릭 ($attempt/3) (${tx.toInt()}, ${ty.toInt()})")
        }
        tapAndThen(tx, ty) {
            if (attempt < 3) {
                clickSendStep(attempt + 1, onDone)
            } else {
                onDone()
            }
        }
    }

    private fun findPhotoIconButton(root: AccessibilityNodeInfo, editRect: Rect): AccessibilityNodeInfo? {
        val dm = resources.displayMetrics
        val maxX = if (!editRect.isEmpty && editRect.left > dp(24)) editRect.left else (dm.widthPixels * 0.22f).toInt()
        val refY = if (!editRect.isEmpty) editRect.centerY() else (dm.heightPixels * 0.895f).toInt()
        val tolY = dp(48)
        var clickableBest: Pair<Int, AccessibilityNodeInfo>? = null
        var anyBest: Pair<Int, AccessibilityNodeInfo>? = null
        traverse(root) { n ->
            if (!n.isVisibleToUser || n.isEditable) return@traverse
            val r = Rect()
            n.getBoundsInScreen(r)
            if (r.isEmpty || r.width() > (dm.widthPixels * 0.22f).toInt() || r.height() > dp(90)) return@traverse
            if (r.centerX() in 1..maxX && kotlin.math.abs(r.centerY() - refY) <= tolY) {
                val dist = kotlin.math.abs(r.centerY() - refY)
                val isImageLike = n.className?.toString()?.contains("Image", ignoreCase = true) == true
                if (n.isClickable && (clickableBest == null || dist < clickableBest!!.first)) {
                    clickableBest = dist to n
                } else if (isImageLike && (anyBest == null || dist < anyBest!!.first)) {
                    anyBest = dist to n
                }
            }
        }
        return clickableBest?.second ?: anyBest?.second
    }

    private fun runPhotoStep(step: Int, photoIdx: Int, onDone: () -> Unit) {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat()
        val h = dm.heightPixels.toFloat()

        if (step == 1) {
            val fresh = rootInActiveWindow
            val edit = fresh?.let { findEditable(it) }
            val editRect = Rect()
            edit?.getBoundsInScreen(editRect)
            val photoBtn = if (fresh != null) findPhotoIconButton(fresh, editRect) else null
            val tx: Float
            val ty: Float
            if (photoBtn != null) {
                val r = Rect()
                photoBtn.getBoundsInScreen(r)
                if (photoBtn.isClickable) {
                    photoBtn.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                tx = if (!r.isEmpty) r.centerX().toFloat() else w * 0.100f
                ty = if (!r.isEmpty) r.centerY().toFloat() else h * 0.895f
                AppState.addLog("사진", "1/5 사진 아이콘 노드 클릭 (${tx.toInt()}, ${ty.toInt()})")
            } else if (!editRect.isEmpty && editRect.left > dp(24)) {
                tx = editRect.left / 2f
                ty = editRect.centerY().toFloat()
                AppState.addLog("사진", "1/5 사진 아이콘 입력창 기준 클릭 (${tx.toInt()}, ${ty.toInt()})")
            } else {
                tx = w * 0.100f
                ty = h * 0.895f
                AppState.addLog("사진", "1/5 사진 아이콘 좌표 클릭 (${tx.toInt()}, ${ty.toInt()})")
            }
            tapAndThen(tx, ty) {
                runPhotoStep(2, photoIdx, onDone)
            }
            return
        }

        val col = photoIdx % 3
        val row = photoIdx / 3

        val (pctX, pctY, label) = when (step) {
            2 -> Triple((167f + col * 333f) / 1000f, (485f + row * 155f) / 1000f, "사진 선택 #${photoIdx + 1}")
            3 -> Triple(0.805f, 0.880f, "완료")
            4 -> Triple(0.925f, 0.088f, "편집 체크")
            else -> Triple(0.500f, 0.880f, "사진전송")
        }
        val x = w * pctX
        val y = h * pctY
        AppState.addLog("사진", "$step/5 $label 클릭 (${x.toInt()}, ${y.toInt()})")
        tapAndThen(x, y) {
            if (step < 5) {
                runPhotoStep(step + 1, photoIdx, onDone)
            } else {
                onDone()
            }
        }
    }

    private fun backToListStep(attempt: Int, onDone: () -> Unit) {
        val fresh = rootInActiveWindow
        if (fresh != null && findEditable(fresh) == null) {
            AppState.addLog("뒤로가기", "대화목록 복귀 확인")
            lastRepliedIncoming = ""
            onDone()
            return
        }
        val dm = resources.displayMetrics
        val bx = dm.widthPixels * 0.105f
        val by = dm.heightPixels * 0.098f
        AppState.addLog("뒤로가기", "왼쪽 상단 ← 클릭 ($attempt/3) (${bx.toInt()}, ${by.toInt()})")
        tapAndThen(bx, by) {
            if (attempt < 3) {
                backToListStep(attempt + 1, onDone)
            } else {
                val after = rootInActiveWindow
                if (after != null && findEditable(after) != null) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    AppState.addLog("뒤로가기", "시스템 뒤로가기 보조 실행")
                    afterStep {
                        lastRepliedIncoming = ""
                        onDone()
                    }
                } else {
                    lastRepliedIncoming = ""
                    onDone()
                }
            }
        }
    }

    private fun refreshAfterReturnThenRelease() {
        val fresh = rootInActiveWindow
        if (fresh != null && findEditable(fresh) == null) {
            lastRefreshAt = System.currentTimeMillis()
            AppState.addLog("새로고침", "목록 복귀 직후 → 당겨서 새로고침")
            pullToRefreshAndThen {
                busy = false
            }
        } else {
            finishBusy()
        }
    }

    private fun pullToRefreshAndThen(onDone: () -> Unit) {
        val dm = resources.displayMetrics
        val x = dm.widthPixels * 0.50f
        val startY = dm.heightPixels * 0.30f
        val endY = dm.heightPixels * 0.72f
        swipeAndThen(x, startY, x, endY, 500L, onDone)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun findRightRedBadge(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val dm = resources.displayMetrics
        val minX = (dm.widthPixels * 0.72f).toInt()
        val minY = dp(80)
        val maxY = (dm.heightPixels * 0.88f).toInt()
        val maxSize = dp(76)
        val digitRegex = Regex("^([1-9][0-9]?|99\\+)$")

        val matches = mutableListOf<Pair<Int, AccessibilityNodeInfo>>()
        traverse(root) { n ->
            if (!n.isVisibleToUser) return@traverse
            val txt = n.text?.toString()?.trim().orEmpty()
            val desc = n.contentDescription?.toString()?.trim().orEmpty()
            val label = if (txt.isNotEmpty()) txt else desc
            if (!digitRegex.matches(label)) return@traverse

            val r = Rect()
            n.getBoundsInScreen(r)
            if (r.width() in 1..maxSize && r.height() in 1..maxSize &&
                r.centerX() >= minX && r.centerY() in minY..maxY
            ) {
                matches.add(r.centerY() to n)
            }
        }
        return matches.minByOrNull { it.first }?.second
    }

    private fun findNewChatRowRightEdge(root: AccessibilityNodeInfo): Pair<Float, Float>? {
        val dm = resources.displayMetrics
        val minY = dp(80)
        val maxY = (dm.heightPixels * 0.88f).toInt()
        var best: Pair<Int, Float>? = null
        traverse(root) { n ->
            if (!n.isVisibleToUser) return@traverse
            val txt = n.text?.toString()?.trim().orEmpty()
            if (txt == "새 대화") {
                val r = Rect()
                n.getBoundsInScreen(r)
                if (r.centerY() in minY..maxY) {
                    val key = "new_${r.centerY() / 120}"
                    if (key !in repliedKeys && (best == null || r.centerY() < best!!.first)) {
                        best = r.centerY() to (dm.widthPixels * 0.90f)
                    }
                }
            }
        }
        return best?.let { it.second to it.first.toFloat() }
    }

    private fun findEditable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var found: AccessibilityNodeInfo? = null
        traverse(root) { n ->
            if (found != null) return@traverse
            if (n.isVisibleToUser && n.isEditable) found = n
        }
        return found
    }

    private val noiseDateRegex = Regex("^\\d{4}년\\s*\\d{1,2}월\\s*\\d{1,2}일$|^\\d{4}[.-]\\d{1,2}[.-]\\d{1,2}$|^(오늘|어제|그제)$")
    private val noiseTimeRegex = Regex("^\\d{1,2}:\\d{2}(\\s*(AM|PM|am|pm))?$|^(오전|오후)\\s*\\d{1,2}:\\d{2}$")
    private val noisePointRegex = Regex("^[+-]?\\d+\\s*[Pp원]$")
    private val noiseDigitRegex = Regex("^\\d+$")
    private val noiseUiSet = setOf(
        "메세지를 입력해주세요", "메시지를 입력해주세요", "메시지를 입력하세요",
        "메세지를 입력하세요", "보내기", "전송", "사진전송", "완료", "취소", "비밀사진"
    )

    private fun isIncomingNoise(txt: String): Boolean {
        val t = txt.trim()
        if (t.isEmpty()) return true
        if (t in noiseUiSet) return true
        if (noiseDateRegex.matches(t)) return true
        if (noiseTimeRegex.matches(t)) return true
        if (noisePointRegex.matches(t)) return true
        if (noiseDigitRegex.matches(t)) return true
        return false
    }

    private fun findLatestIncomingText(root: AccessibilityNodeInfo, edit: AccessibilityNodeInfo): String? {
        val dm = resources.displayMetrics
        val minY = dp(85)
        val editRect = Rect()
        edit.getBoundsInScreen(editRect)
        // 입력창 바로 위까지를 전부 포함해서 가장 아래 최신 말풍선이 잘리지 않게 함
        val maxY = if (editRect.top > dp(200)) editRect.top - dp(4) else (dm.heightPixels * 0.90f).toInt()
        val maxLeft = (dm.widthPixels * 0.35f).toInt()
        val maxRight = (dm.widthPixels * 0.88f).toInt()
        // (bottom, centerY, text)
        val candidates = mutableListOf<Triple<Int, Int, String>>()
        traverse(root) { n ->
            if (!n.isVisibleToUser || n.isEditable) return@traverse
            val txt = n.text?.toString()?.trim().orEmpty()
            if (txt.isEmpty() || txt.length > 300 || isIncomingNoise(txt)) return@traverse
            val r = Rect()
            n.getBoundsInScreen(r)
            if (r.bottom in (minY + 1)..maxY &&
                r.top >= minY - dp(40) &&
                r.left in 0..maxLeft &&
                r.right <= maxRight
            ) {
                candidates.add(Triple(r.bottom, r.centerY(), txt))
            }
        }
        return candidates.maxWithOrNull(compareBy<Triple<Int, Int, String>> { it.first }.thenBy { it.second })?.third
    }

    private fun findSendButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val dm = resources.displayMetrics
        var clickableFound: AccessibilityNodeInfo? = null
        var anyFound: AccessibilityNodeInfo? = null
        traverse(root) { n ->
            if (!n.isVisibleToUser) return@traverse
            val label = (n.text?.toString().orEmpty() + " " + n.contentDescription?.toString().orEmpty()).trim()
            if (label.contains("전송") || label.contains("보내기") || label.equals("send", ignoreCase = true)) {
                val r = Rect()
                n.getBoundsInScreen(r)
                if (r.centerY() > dm.heightPixels * 0.55f) {
                    if (n.isClickable && clickableFound == null) {
                        clickableFound = n
                    } else if (anyFound == null) {
                        anyFound = n
                    }
                }
            }
        }
        return clickableFound ?: anyFound
    }

    private fun traverse(node: AccessibilityNodeInfo?, fn: (AccessibilityNodeInfo) -> Unit) {
        if (node == null) return
        fn(node)
        for (i in 0 until node.childCount) {
            traverse(node.getChild(i), fn)
        }
    }

    fun dumpCurrentScreen(): String {
        val root = rootInActiveWindow ?: return "활성 화면이 없어요."
        val dm = resources.displayMetrics
        val sb = StringBuilder()
        sb.appendLine("=== 화면 구조 덤프 (${root.packageName}) ===")
        sb.appendLine("화면 크기: ${dm.widthPixels}x${dm.heightPixels} density=${dm.density}")
        var count = 0
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || count > 260) return
            count++
            val r = Rect()
            n.getBoundsInScreen(r)
            val txt = n.text?.toString()?.replace("\n", " ")?.take(30).orEmpty()
            val desc = n.contentDescription?.toString()?.replace("\n", " ")?.take(30).orEmpty()
            val vid = n.viewIdResourceName.orEmpty()
            if (txt.isNotEmpty() || desc.isNotEmpty() || vid.isNotEmpty() || n.isClickable) {
                sb.appendLine("${"  ".repeat(depth.coerceAtMost(8))}${n.className?.toString()?.substringAfterLast('.')} id=$vid t=\"$txt\" d=\"$desc\" (${r.left},${r.top}-${r.right},${r.bottom}) c=${n.isClickable}")
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(root, 0)
        val out = sb.toString()
        AppState.lastScreenDump = out
        AppState.addLog("진단", "화면 구조 기록 완료 (${count}개 노드)")
        return out
    }
}
