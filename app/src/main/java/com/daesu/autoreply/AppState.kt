package com.daesu.autoreply

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TargetApps {
    val PACKAGES: Set<String> = setOf(
        "com.dkzkcmzl.bubbleTalk",   // 버블톡
        "com.dkzkcmzl.moneyTalk",    // 돈버는톡
        "com.dkzkcmzl.jogunTalk",    // 조건톡
        "com.dkzkcmzl.secretFriend", // 비밀친구
        "com.dkzkcmzl.joongMan",     // 중년만남
        "com.dkzkcmzl.joongDa",      // 중년다방
        "com.dkzkcmzl.dolsingTalk",  // 돌싱톡
        "com.dkzkcmzl.oneNight",     // 한밤톡
        "com.dkzkcmzl.thunderTalk",  // 벙개톡
        "com.brickred.tlvosTing",    // 티팬팅
        "com.dkzkcmzl.baroMan",      // 바로만남
        "com.moongchi.daManNam",     // 다만남
        "com.dkzkcmzl.ddokTalk",     // 떡톡
        "com.nerd.todayfriends"      // 오늘의친구
    )

    fun isTarget(pkg: String?): Boolean = pkg != null && pkg in PACKAGES
}

object AppState {
    @Volatile
    var isRunning: Boolean = false

    @Volatile
    var lastScreenDump: String = ""

    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.KOREA)
    private val logs = ArrayDeque<String>()
    private val listeners = mutableListOf<() -> Unit>()

    @Synchronized
    fun addLog(tag: String, msg: String) {
        val line = "${timeFmt.format(Date())} [$tag] $msg"
        logs.addLast(line)
        while (logs.size > 120) logs.removeFirst()
        listeners.forEach { it.invoke() }
    }

    @Synchronized
    fun clearLogs() {
        logs.clear()
        listeners.forEach { it.invoke() }
    }

    @Synchronized
    fun dumpLogs(): String = if (logs.isEmpty()) "아직 기록이 없어요." else logs.joinToString("\n")

    @Synchronized
    fun addListener(cb: () -> Unit) {
        listeners.add(cb)
    }

    @Synchronized
    fun removeListener(cb: () -> Unit) {
        listeners.remove(cb)
    }
}
