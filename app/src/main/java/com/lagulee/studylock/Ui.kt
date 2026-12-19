package com.lagulee.studylock

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.Switch
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 레이아웃 XML 없이 화면을 코드로 간단히 만드는 도우미. */
fun Context.dp(v: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

fun Activity.page(build: LinearLayout.() -> Unit): LinearLayout {
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        build()
    }
    // 다시 그릴 때(키 저장 등) 보던 자리를 유지한다
    val oldY = window.decorView.findViewWithTag<ScrollView>(PAGE_TAG)?.scrollY ?: 0
    val scroll = PageScroll(this).apply {
        tag = PAGE_TAG
        addView(col)
        isFillViewport = true
    }
    scroll.background = GridPaper(ink(), dp(24).toFloat())
    fitSystemBars(scroll)
    setContentView(scroll)
    if (oldY > 0) scroll.post { scroll.scrollTo(0, oldY) }
    return col
}

private const val PAGE_TAG = "page"

/**
 * 탭처럼 넓은 화면에서는 글이 너무 퍼지지 않게 가운데 640dp 만 쓰고, 양옆 여백은 스크롤 영역으로 남긴다.
 * (여백까지 스크롤 영역이라 화면 가장자리를 쓸어도 스크롤된다)
 */
private class PageScroll(context: Context) : ScrollView(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val child = getChildAt(0)
        if (child != null) {
            val inner = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
            val side = maxOf(context.dp(20), (inner - context.dp(MAX_PAGE_DP)) / 2 + context.dp(20))
            if (child.paddingLeft != side || child.paddingTop != context.dp(20)) {
                child.setPadding(side, context.dp(20), side, context.dp(28))
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}

private const val MAX_PAGE_DP = 640

/**
 * 안드로이드 15(타깃 SDK 35)부터 앱 화면이 상태 표시줄·내비게이션 바 밑까지 그려진다(edge-to-edge 강제).
 * 그래서 위 글자가 상태 표시줄에, 맨 아래 버튼이 내비게이션 바에, 입력칸이 키보드에 가려졌다.
 * 모든 안드로이드 11 이상에서 똑같이 화면 끝까지 그리고, 막대·노치·키보드만큼 안쪽으로 비켜 준다.
 */
private fun Activity.fitSystemBars(root: View) {
    if (Build.VERSION.SDK_INT < 30) return // 안드로이드 10 은 시스템이 알아서 비켜 준다
    window.setDecorFitsSystemWindows(false)
    @Suppress("DEPRECATION")
    run {
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
    }
    if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
    // 밝은 화면이면 상태 표시줄 아이콘을 어둡게(안 그러면 흰 바탕에 흰 아이콘이라 안 보임)
    val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
    window.insetsController?.setSystemBarsAppearance(if (night) 0 else light, light)
    window.decorView.setBackgroundColor(ink().paper)
    root.setOnApplyWindowInsetsListener { v, insets ->
        val bars = insets.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime()
        )
        v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
        insets
    }
    root.requestApplyInsets()
}

// ---- 디자인: 모눈 노트 위에 연필로 쓰고, 채점하는 곳만 빨간 펜 ----

/** 화면 색. 밝을 때는 모눈 노트, 어두울 때는 칠판. */
class Ink(
    val paper: Int, val grid: Int, val pencil: Int, val faint: Int, val pen: Int, val onPen: Int, val line: Int,
)

private val NOTE = Ink(
    paper = 0xFFF6F8FB.toInt(), grid = 0xFFE2E9F1.toInt(), pencil = 0xFF2A2F37.toInt(),
    faint = 0xFF66707D.toInt(), pen = 0xFFD62839.toInt(), onPen = Color.WHITE, line = 0xFFC9D3DE.toInt(),
)
private val BOARD = Ink(
    paper = 0xFF1C2B27.toInt(), grid = 0xFF24362F.toInt(), pencil = 0xFFEDF0E8.toInt(),
    faint = 0xFFA6B2AB.toInt(), pen = 0xFFFF7A7A.toInt(), onPen = 0xFF1C2B27.toInt(), line = 0xFF3C5149.toInt(),
)

fun Context.ink(): Ink =
    if ((resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES) BOARD else NOTE

/** 빨간 펜 손글씨(나눔손글씨 펜). 채점 표시·숫자에만 쓴다. */
fun Context.penFont(): Typeface = try {
    resources.getFont(R.font.pen_script)
} catch (e: Exception) {
    Typeface.DEFAULT
}

/** 모눈 노트 바탕. */
private class GridPaper(private val ink: Ink, private val step: Float) : Drawable() {
    private val p = Paint().apply { color = ink.grid; strokeWidth = 1f }
    override fun draw(c: Canvas) {
        c.drawColor(ink.paper)
        val b = bounds
        var x = b.left + step
        while (x < b.right) { c.drawLine(x, b.top.toFloat(), x, b.bottom.toFloat(), p); x += step }
        var y = b.top + step
        while (y < b.bottom) { c.drawLine(b.left.toFloat(), y, b.right.toFloat(), y, p); y += step }
    }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    @Deprecated("Drawable 규약")
    override fun getOpacity() = PixelFormat.OPAQUE
}

/** 한국어를 낱말(어절) 단위로 줄바꿈한다. 폰 폭에서 한두 글자만 다음 줄로 떨어지지 않게. */
fun TextView.wordWrap() {
    // 한국어 어절 단위 줄바꿈은 글의 언어가 한국어일 때만 작동한다(기기 언어가 영어여도 맞게).
    textLocale = java.util.Locale.KOREA
    if (Build.VERSION.SDK_INT >= 33) lineBreakWordStyle = android.graphics.text.LineBreakConfig.LINE_BREAK_WORD_STYLE_PHRASE
}

/**
 * 글. 15sp 보다 작은 보통 글씨는 흐린 연필색(설명), 나머지는 진한 연필색.
 * pen = true 면 빨간 펜 손글씨.
 */
fun LinearLayout.text(
    s: CharSequence, sizeSp: Float = 16f, bold: Boolean = false, center: Boolean = false, topDp: Int = 8,
    pen: Boolean = false,
): TextView =
    TextView(context).also {
        val ink = context.ink()
        it.text = s
        it.wordWrap()
        if (pen) {
            it.typeface = context.penFont()
            it.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp * 1.35f) // 손글씨는 작게 보여서 키운다
            it.setTextColor(ink.pen)
        } else {
            it.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            if (bold) it.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false))
            it.setTextColor(if (!bold && sizeSp < 15f) ink.faint else ink.pencil)
            it.setLineSpacing(0f, if (sizeSp < 15f) 1.3f else 1.2f)
        }
        if (center) it.gravity = Gravity.CENTER_HORIZONTAL
        addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(topDp) })
    }

/** 화면 맨 위 제목. */
fun LinearLayout.title(s: CharSequence, topDp: Int = 4): TextView =
    text(s, 27f, bold = true, topDp = topDp).also { it.letterSpacing = -0.02f }

/** 묶음 제목. 위에 넉넉한 빈칸을 둬서 구분한다(줄·상자 대신). */
fun LinearLayout.heading(s: CharSequence, topDp: Int = 32): TextView =
    text(s, 18f, bold = true, topDp = topDp)

/** 차례가 있는 단계 제목: 빨간 펜 숫자 + 제목. */
fun LinearLayout.step(n: Int, s: CharSequence, topDp: Int = 28) {
    val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    row.addView(PenCircle(context, n.toString(), 24f, loose = false), LinearLayout.LayoutParams(context.dp(40), context.dp(40)))
    row.addView(TextView(context).apply {
        text = s
        wordWrap()
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTypeface(Typeface.create(Typeface.DEFAULT, 700, false))
        setTextColor(context.ink().pencil)
    }, LinearLayout.LayoutParams(-1, -2).apply { marginStart = context.dp(10) })
    addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(topDp) })
}

/**
 * 빨간 펜으로 동그라미 친 손글씨. 채점할 때처럼 시작과 끝이 살짝 겹치는 고리를 그린다.
 * 집중 중·통과처럼 "지금 이 상태"를 알리는 곳에만 쓴다.
 */
class PenCircle(context: Context, private val label: String, sizeSp: Float, private val loose: Boolean = true) : View(context) {
    private val ink = context.ink()
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink.pen
        typeface = context.penFont()
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp, resources.displayMetrics)
        textAlign = Paint.Align.CENTER
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink.pen
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = context.dp(if (loose) 3 else 2).toFloat()
    }

    init { contentDescription = label }

    override fun onMeasure(w: Int, h: Int) {
        if (MeasureSpec.getMode(w) == MeasureSpec.EXACTLY) return super.onMeasure(w, h)
        val tw = textPaint.measureText(label)
        val fm = textPaint.fontMetrics
        val th = fm.descent - fm.ascent
        setMeasuredDimension((tw * 1.5f + context.dp(24)).toInt(), (th * 1.55f).toInt())
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val m = ring.strokeWidth * 2
        val oval = RectF(m, m, w - m, h - m)
        // 한 바퀴보다 조금 더(약 380°), 살짝 기울여 손으로 그린 느낌
        c.save()
        c.rotate(if (loose) -4f else 0f, w / 2, h / 2)
        c.drawArc(oval, 200f, if (loose) 375f else 345f, false, ring)
        c.restore()
        val fm = textPaint.fontMetrics
        c.drawText(label, w / 2, h / 2 - (fm.ascent + fm.descent) / 2, textPaint)
    }
}

/** 동그라미 친 손글씨를 가운데 또는 왼쪽에 놓는다. */
fun LinearLayout.penCircle(label: String, sizeSp: Float, center: Boolean = false, topDp: Int = 8): PenCircle =
    PenCircle(context, label, sizeSp).also {
        addView(it, LinearLayout.LayoutParams(-2, -2).apply {
            topMargin = context.dp(topDp)
            gravity = if (center) Gravity.CENTER_HORIZONTAL else Gravity.START
        })
    }

enum class Look { MAIN, PLAIN, QUIET }

/**
 * 버튼. MAIN = 빨간 펜으로 칠한 버튼(화면에서 가장 중요한 동작 하나), PLAIN = 연필 테두리, QUIET = 글자만.
 */
fun LinearLayout.button(label: CharSequence, topDp: Int = 12, look: Look = Look.PLAIN, onClick: (View) -> Unit): Button =
    Button(context, null, 0, android.R.style.Widget_DeviceDefault_Button_Borderless).also {
        val ink = context.ink()
        it.text = label
        it.isAllCaps = false
        it.wordWrap()
        it.stateListAnimator = null
        it.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (look == Look.QUIET) 16f else 17f)
        it.setTypeface(Typeface.create(Typeface.DEFAULT, if (look == Look.QUIET) 500 else 700, false))
        it.minHeight = context.dp(if (look == Look.QUIET) 44 else 54)
        val r = context.dp(12).toFloat()
        val shape = GradientDrawable().apply {
            cornerRadius = r
            when (look) {
                Look.MAIN -> setColor(ink.pen)
                Look.PLAIN -> { setColor(Color.TRANSPARENT); setStroke(context.dp(2), ink.pencil) }
                Look.QUIET -> setColor(Color.TRANSPARENT)
            }
        }
        val pressed = if (look == Look.MAIN) 0x33000000 else (ink.pencil and 0x00FFFFFF) or 0x1F000000
        it.background = RippleDrawable(ColorStateList.valueOf(pressed), shape, GradientDrawable().apply {
            cornerRadius = r; setColor(Color.WHITE)
        })
        it.setTextColor(
            ColorStateList(
                arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
                intArrayOf(ink.faint, when (look) { Look.MAIN -> ink.onPen; Look.PLAIN -> ink.pencil; Look.QUIET -> ink.pen })
            )
        )
        if (look == Look.QUIET) it.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        it.setPadding(context.dp(if (look == Look.QUIET) 2 else 16), 0, context.dp(16), 0)
        it.setOnClickListener(onClick)
        addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(topDp) })
    }

/** 입력칸을 노트 색에 맞춘다(밑줄: 평소 연필, 쓰는 중 빨간 펜). */
fun EditText.noteStyle(): EditText = apply {
    val ink = context.ink()
    setTextColor(ink.pencil)
    setHintTextColor(ink.faint)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
    backgroundTintList = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
        intArrayOf(ink.pen, ink.line)
    )
    if (Build.VERSION.SDK_INT >= 29) textCursorDrawable?.setTint(ink.pen)
    highlightColor = (ink.pen and 0x00FFFFFF) or 0x40000000
}

/** 체크 상자·라디오·스위치를 빨간 펜 색으로. */
fun CompoundButton.noteStyle(): CompoundButton = apply {
    val ink = context.ink()
    setTextColor(ink.pencil)
    wordWrap()
    buttonTintList = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(ink.pen, ink.faint)
    )
    if (this is Switch) {
        thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(ink.pen, ink.paper))
        trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(ink.pen, ink.faint))
    }
}

fun LinearLayout.divider() {
    addView(View(context).apply { setBackgroundColor(context.ink().line) },
        LinearLayout.LayoutParams(-1, context.dp(1)).apply { topMargin = context.dp(28) })
}

fun clock(ms: Long): String = SimpleDateFormat("M/d HH:mm", Locale.KOREA).format(Date(ms))

fun minutesText(ms: Long): String {
    val m = (ms / 60_000L).coerceAtLeast(0)
    return if (m >= 60) "${m / 60}시간 ${m % 60}분" else "${m}분"
}

/** 남은 시간을 "12분 30초"처럼. */
fun remainText(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0)
    return "${s / 60}분 ${s % 60}초"
}

fun Activity.goHome() {
    startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun Context.appLabel(pkg: String): String = try {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
} catch (e: Exception) {
    pkg
}

/** 라디오 버튼 묶음(고르면 onPick 호출). */
fun LinearLayout.choices(
    options: List<Int>, current: Int, label: (Int) -> String, locked: Boolean,
    vertical: Boolean = false, onPick: (Int) -> Unit,
) {
    val group = RadioGroup(context).apply { orientation = if (vertical) RadioGroup.VERTICAL else RadioGroup.HORIZONTAL }
    for (o in options) {
        group.addView(RadioButton(context).apply {
            id = View.generateViewId()
            text = label(o)
            textSize = 16f
            noteStyle()
            minHeight = context.dp(44)
            isEnabled = !locked
            isChecked = o == current
            setOnCheckedChangeListener { _, on -> if (on) onPick(o) }
        })
    }
    addView(group)
}
