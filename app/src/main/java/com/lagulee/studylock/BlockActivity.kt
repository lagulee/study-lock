package com.lagulee.studylock

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView

/** 막힌 앱을 열었을 때 뜨는 화면. */
class BlockActivity : Activity() {
    private lateinit var store: Store
    private val tick = Handler(Looper.getMainLooper())
    private var waitText: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
    }

    override fun onResume() {
        super.onResume()
        if (!store.active || store.finishWaitIfDone()) {
            finish()
            return
        }
        render()
        tick.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        tick.removeCallbacks(ticker)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!store.active || store.finishWaitIfDone()) {
                finish() // 다른 기기에서 풀었거나 대기 시간이 끝남
                return
            }
            if (store.waitUntil != 0L && waitText == null) render() // 다른 기기에서 대기를 시작함
            if (store.waitUntil != 0L) waitText?.text = "${remainText(store.waitUntil - System.currentTimeMillis())} 뒤에 풀려요"
            tick.postDelayed(this, 1000)
        }
    }

    private fun render() {
        val pkg = intent.getStringExtra(EXTRA_PKG)
        waitText = null
        page {
            penCircle("집중 중", 40f, center = true, topDp = 40)
            text("지금은 공부할 시간이에요", 24f, bold = true, center = true, topDp = 20)
            if (pkg != null) text("${appLabel(pkg)}은(는) 할 일을 끝낸 뒤에 열 수 있어요.", 15f, center = true, topDp = 6)
                .setTextColor(ink().faint)
            text(store.sessionTask, 19f, center = true, topDp = 28)
            text("${minutesText(System.currentTimeMillis() - store.startedAt)}째 집중하는 중", 14f, center = true, topDp = 4)

            button("사진으로 인증하고 풀기", topDp = 32, look = Look.MAIN) {
                startActivity(Intent(this@BlockActivity, VerifyActivity::class.java))
            }
            if (store.waitUntil == 0L) {
                button("${store.sessionWaitMinutes}분 기다려서 풀기", topDp = 10) {
                    store.startWait()
                    WatchService.sync(this@BlockActivity)
                    render()
                }
            } else {
                waitText = text("${remainText(store.waitUntil - System.currentTimeMillis())} 뒤에 풀려요", 17f, center = true, topDp = 14, pen = true)
            }
            button("홈으로", topDp = 6, look = Look.QUIET) { leave() }.gravity = android.view.Gravity.CENTER
        }
    }

    private fun leave() {
        goHome()
        finish()
    }

    // 뒤로 가기도 막힌 앱이 아니라 홈으로 보낸다
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() = leave()

    companion object {
        const val EXTRA_PKG = "pkg"
    }
}
