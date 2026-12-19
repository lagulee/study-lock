package com.lagulee.studylock

import android.app.Activity
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.ImageView
import android.widget.LinearLayout

/** 기록 하나의 인증 사진과 요약을 다시 본다. */
class PhotoActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = intent.getIntExtra(EXTRA_INDEX, -1)
        val r = Store(this).records().getOrNull(i) ?: run { finish(); return }
        page {
            title(r.task)
            text("${clock(r.start)}부터 ${clock(r.end)}까지 ${minutesText(r.end - r.start)}, ${r.method}", 14f, topDp = 6)
            for (path in r.photos()) {
                BitmapFactory.decodeFile(path)?.let { bmp ->
                    addView(ImageView(context).apply {
                        setImageBitmap(bmp)
                        adjustViewBounds = true
                    }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
                }
            }
            if (r.summary.isNotBlank()) {
                heading("한 일", topDp = 24)
                text(r.summary, 15f)
            }
            if (r.note.isNotBlank()) {
                heading("AI가 본 것", topDp = 24)
                text(r.note, 15f, topDp = 6)
            }
            button("닫기", topDp = 24) { finish() }
        }
    }

    companion object {
        const val EXTRA_INDEX = "index"
    }
}
