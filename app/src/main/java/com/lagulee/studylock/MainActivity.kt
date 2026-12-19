package com.lagulee.studylock

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.view.View

class MainActivity : Activity() {
    private lateinit var store: Store
    private val tick = Handler(Looper.getMainLooper())
    private var liveText: TextView? = null
    private var syncText: TextView? = null
    /** 화면을 그릴 때의 상태. 다른 기기 때문에 바뀌면 다시 그린다. */
    private var drawn = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
    }

    override fun onResume() {
        super.onResume()
        store.finishWaitIfDone()
        WatchService.sync(this)
        render()
        tick.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        tick.removeCallbacks(ticker)
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (store.active && store.finishWaitIfDone()) {
                Toast.makeText(this@MainActivity, "기다린 시간이 끝나 잠금이 풀렸어요", Toast.LENGTH_LONG).show()
                render()
            }
            if (drawnKey() != drawn) render()
            liveText?.text = liveStatus()
            syncText?.text = syncStatus()
            tick.postDelayed(this, 1000)
        }
    }

    private fun liveStatus(): String {
        if (!store.active) return ""
        val now = System.currentTimeMillis()
        val sb = StringBuilder("${clock(store.startedAt)}에 시작, ${minutesText(now - store.startedAt)}째")
        if (store.waitUntil != 0L) sb.append("\n${remainText(store.waitUntil - now)} 뒤에 풀려요")
        return sb.toString()
    }

    private fun drawnKey() = "${store.active}|${store.waitUntil}|${store.sessionTask}"

    private fun syncStatus(): String = when {
        !store.syncEnabled -> ""
        store.syncConnected -> "${store.syncDevices.joinToString(", ")}와 함께 잠겨요"
        else -> "다른 기기와 연결하는 중…"
    }

    private fun render() {
        drawn = drawnKey()
        page {
            title("공부 잠금")
            text("할 일을 끝내야 고른 앱이 풀려요.", 15f, topDp = 4).setTextColor(ink().faint)

            val usage = usageAccessGranted()
            val overlay = overlayGranted()
            val ready = usage && overlay
            if (!ready) permissionSection(usage, overlay)
            if (store.active && !ready) {
                text("권한이 꺼져 있어서 지금은 앱이 막히지 않아요.", 15f, pen = true, topDp = 16)
            }
            syncText = if (store.syncEnabled) text(syncStatus(), 13f, topDp = 6) else null

            if (store.active) activeSection() else setupSection(ready)

            // 기록
            val records = store.records()
            if (records.isNotEmpty()) {
                heading("기록", topDp = 44)
                text("누르면 인증 사진을 다시 볼 수 있어요.", 13f, topDp = 2)
                records.take(15).forEachIndexed { i, r -> recordRow(i, r) }
            }
        }
    }

    /** 권한 2개는 차례대로 켜야 해서 번호를 붙인다. */
    private fun LinearLayout.permissionSection(usage: Boolean, overlay: Boolean) {
        heading("먼저 권한 2개를 켜 주세요", topDp = 28)
        step(1, if (usage) "사용 정보 접근 ✓" else "사용 정보 접근", topDp = 12)
        if (!usage) {
            text("어떤 앱이 켜졌는지만 알아요. 화면 내용은 못 봐요.", 14f, topDp = 4)
            button("켜러 가기", topDp = 10, look = Look.MAIN) { openSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS) }
        }
        step(2, if (overlay) "다른 앱 위에 표시 ✓" else "다른 앱 위에 표시", topDp = 20)
        if (!overlay) {
            text("막힌 앱 위에 잠금 화면을 띄워요.", 14f, topDp = 4)
            button("켜러 가기", topDp = 10, look = if (usage) Look.MAIN else Look.PLAIN) {
                openSettings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            }
        }
        text("'제한된 설정' 창이 뜨면 앱 정보 → 오른쪽 위 ⋮ → '제한된 설정 허용'을 누른 뒤 다시 켜 주세요.", 13f, topDp = 16)
        button("앱 정보 열기", topDp = 4, look = Look.QUIET) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun LinearLayout.recordRow(i: Int, r: Store.Record) {
        val ink = ink()
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(12))
            isClickable = true
            background = android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf((ink.pencil and 0x00FFFFFF) or 0x14000000), null,
                android.graphics.drawable.ColorDrawable(android.graphics.Color.WHITE)
            )
            setOnClickListener {
                startActivity(Intent(this@MainActivity, PhotoActivity::class.java).putExtra(PhotoActivity.EXTRA_INDEX, i))
            }
        }
        row.text(r.task, 16f, topDp = 0)
        val photo = if (r.photos().isNotEmpty()) ", 사진 ${r.photos().size}장" else ""
        row.text("${clock(r.start)}부터 ${minutesText(r.end - r.start)}, ${r.method}$photo", 13f, topDp = 2)
        addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        addView(View(context).apply { setBackgroundColor(ink.line) }, LinearLayout.LayoutParams(-1, 1))
    }

    private fun LinearLayout.activeSection() {
        // 이 화면에서 가장 눈에 띄는 것: 빨간 펜으로 동그라미 친 "집중 중"
        penCircle("집중 중", 34f, topDp = 28)
        text(store.sessionTask, 22f, bold = true, topDp = 12)
        if (store.sessionBy.isNotBlank()) text("${store.sessionBy}에서 시작했어요", 14f, topDp = 4)
        liveText = text(liveStatus(), 15f, topDp = 6)
        text("막은 앱 ${store.blocked.size}개" + if (store.sessionLockSettings) "와 설정 앱" else "", 14f, topDp = 2)
        button("사진으로 인증하고 풀기", topDp = 24, look = Look.MAIN) {
            startActivity(Intent(this@MainActivity, VerifyActivity::class.java))
        }
        if (store.waitUntil == 0L) {
            button("${store.sessionWaitMinutes}분 기다려서 풀기", topDp = 10) { confirmWait() }
        }
        button("막을 앱 더 넣기", topDp = 6, look = Look.QUIET) {
            startActivity(Intent(this@MainActivity, AppPickerActivity::class.java))
        }
    }

    private fun LinearLayout.setupSection(ready: Boolean) {
        liveText = null
        step(1, "할 일", topDp = 32)
        val input = EditText(context).apply {
            setText(store.task)
            hint = "예: 수학 문제집 24~27쪽 풀기"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            noteStyle()
        }
        addView(input, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

        step(2, "막을 앱")
        text(if (store.blocked.isEmpty()) "아직 고르지 않았어요" else "${store.blocked.size}개 골랐어요", 15f, topDp = 4)
        button(if (store.blocked.isEmpty()) "막을 앱 고르기" else "바꾸기", topDp = 10) {
            store.task = input.text.toString()
            startActivity(Intent(this@MainActivity, AppPickerActivity::class.java))
        }

        step(3, "시작")
        val how = VerifyActivity.aiName(KeyBox.provider(store))?.let { "${it}가 사진을 확인하면" } ?: "사진을 찍으면"
        text("$how 풀려요. 급하면 ${store.waitMinutes}분 기다려서 풀 수도 있어요.", 14f, topDp = 4)
        button("집중 시작", topDp = 14, look = Look.MAIN) {
            store.task = input.text.toString()
            when {
                !ready -> toast("먼저 위의 권한 2개를 켜 주세요.")
                store.task.isBlank() -> toast("할 일을 적어 주세요.")
                store.blocked.isEmpty() -> toast("막을 앱을 하나 이상 골라 주세요.")
                else -> confirmStart()
            }
        }
        button("설정", topDp = 6, look = Look.QUIET) {
            store.task = input.text.toString()
            startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
        }
    }

    private fun confirmStart() {
        AlertDialog.Builder(this)
            .setTitle("집중을 시작할까요?")
            .setMessage("할 일: ${store.task.trim()}\n\n고른 앱 ${store.blocked.size}개가 잠겨요. " +
                "할 일을 끝낸 뒤 사진으로 인증하거나, ${store.waitMinutes}분을 기다려야 풀려요.")
            .setPositiveButton("시작") { _, _ ->
                store.startSession()
                WatchService.sync(this)
                askNotificationPermission()
                render()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun confirmWait() {
        AlertDialog.Builder(this)
            .setTitle("기다려서 풀까요?")
            .setMessage("지금부터 ${store.sessionWaitMinutes}분이 지나면 잠금이 풀려요. 기록에는 '대기 해제'로 남아요. 기다리는 동안에도 사진 인증으로 바로 풀 수 있어요.")
            .setPositiveButton("기다리기 시작") { _, _ -> store.startWait(); WatchService.sync(this); render() }
            .setNegativeButton("취소", null)
            .show()
    }

    /** 설정 화면을 이 앱 항목으로 바로 연다(안 되는 폰이면 목록으로). */
    private fun openSettings(action: String) {
        try {
            startActivity(Intent(action, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            startActivity(Intent(action))
        }
    }

    /** 안드로이드 13 이상: "집중 중" 알림이 보이도록 알림 허용을 한 번 묻는다(거절해도 차단은 된다). */
    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
