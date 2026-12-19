package com.lagulee.studylock

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.Toast

/** 대기 시간·설정 앱 잠그기·AI 키. 집중 중에는 바꿀 수 없다. */
class SettingsActivity : Activity() {
    private lateinit var store: Store

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        render()
    }

    private fun render() {
        val locked = store.active
        page {
            title("설정")
            if (locked) text("집중하는 동안에는 바꿀 수 없어요.", 15f, topDp = 6, pen = true)

            heading("기다려서 풀 때 걸리는 시간")
            choices(Store.WAIT_CHOICES, store.waitMinutes, { "${it}분" }, locked) { store.waitMinutes = it }

            heading("설정 앱도 잠그기")
            text("권한을 끄거나 이 앱을 지워서 빠져나가지 못하게 집중하는 동안 설정 앱도 막아요. 급할 때는 기다려서 풀면 돼요.", 14f, topDp = 4)
            addView(Switch(context).apply {
                text = "집중할 때 설정 앱 막기"
                textSize = 16f
                noteStyle()
                minHeight = dp(48)
                isChecked = store.lockSettings
                isEnabled = !locked
                setOnCheckedChangeListener { _, on -> store.lockSettings = on }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

            divider()
            syncSection(locked)

            divider()
            heading("AI 사진 확인", topDp = 28)
            text("키를 넣으면 AI가 사진을 보고 할 일을 다 했는지 확인해요. 키가 없으면 사진만 찍어도 풀려요. 둘 다 넣으면 Claude를 먼저 써요.", 14f, topDp = 4)
            text("키는 이 기기 안에만 암호화해서 저장돼요.", 14f, topDp = 4)

            text("Claude 키", 16f, bold = true, topDp = 22)
            text("유료예요. 사진을 AI 학습에 쓰지 않아요.", 14f, topDp = 2)
            keySection(KeyBox.CLAUDE, "sk-ant-로 시작하는 키", locked) { k ->
                if (k.startsWith("sk-ant-")) null else "Claude 키는 sk-ant- 로 시작해요."
            }
            choices(listOf(0, 1), if (store.useLightModel) 1 else 0, {
                if (it == 0) "꼼꼼한 모델 (1장에 약 20원)" else "가벼운 모델 (1장에 약 1원)"
            }, locked, vertical = true) { store.useLightModel = it == 1 }

            text("Gemini 키", 16f, bold = true, topDp = 26)
            text("무료로 쓸 수 있어요. 다만 무료일 때는 사진이 구글 AI 학습과 사람 검토에 쓰일 수 있으니 이름과 얼굴이 나오지 않게 찍어 주세요.", 14f, topDp = 2)
            keySection(KeyBox.GEMINI, "Gemini 키 붙여넣기", locked) { k ->
                if (k.length >= 20 && !k.contains(' ')) null else "키가 너무 짧거나 띄어쓰기가 있어요. 다시 복사해 주세요."
            }
            choices(listOf(0, 1), if (store.geminiSmart) 1 else 0, {
                if (it == 0) "가벼운 모델 (하루에 많이 쓸 수 있음)" else "꼼꼼한 모델 (하루에 조금만 쓸 수 있음)"
            }, locked, vertical = true) { store.geminiSmart = it == 1 }

            button("완료", topDp = 32, look = Look.MAIN) { finish() }
        }
    }

    /** 다른 기기(폰·탭·컴퓨터)와 연동: 같은 연동 코드를 넣은 기기끼리 집중 시작·해제를 같이 한다. */
    private fun LinearLayout.syncSection(locked: Boolean) {
        heading("다른 기기와 함께 잠그기", topDp = 28)
        text("폰, 탭, 컴퓨터에 같은 연동 코드를 넣으면 한 곳에서 시작하거나 풀 때 모두 같이 따라가요. 막을 앱은 기기마다 따로 골라요.", 14f, topDp = 4)

        text("이 기기 이름", 15f, bold = true, topDp = 18)
        val nameInput = EditText(context).apply {
            setText(store.deviceName)
            hint = "예: 폰, 탭"
            isEnabled = !locked
            noteStyle()
        }
        addView(nameInput)

        text("연동 서버 주소", 15f, bold = true, topDp = 16)
        val serverInput = EditText(context).apply {
            setText(store.syncServer)
            hint = "예: study-lock-sync.이름.workers.dev"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            // 긴 주소가 잘리지 않게 줄바꿈
            isSingleLine = false
            maxLines = 3
            setHorizontallyScrolling(false)
            isEnabled = !locked && store.syncCode == null
            noteStyle()
        }
        addView(serverInput)

        val code = store.syncCode
        if (code != null) {
            text("연동 코드", 15f, bold = true, topDp = 16)
            text(SyncApi.prettyCode(code), 30f, topDp = 2, pen = true).setTextIsSelectable(true)
            text("다른 기기의 설정에 이 코드를 넣어 주세요.", 14f, topDp = 2)
            text(if (store.syncConnected) "연결된 기기: ${store.syncDevices.joinToString(", ")}" else "연결하는 중…", 14f, topDp = 4)
            if (!locked) {
                button("이름 저장", topDp = 14) {
                    store.deviceName = nameInput.text.toString()
                    toast("저장했어요. 다시 연결할 때 새 이름으로 보여요.")
                    restartService()
                }
                button("연동 끊기", topDp = 4, look = Look.QUIET) {
                    store.syncCode = null
                    restartService()
                    render()
                }
            }
            return
        }
        if (locked) return
        text("연동 코드", 15f, bold = true, topDp = 16)
        val codeInput = EditText(context).apply { hint = "예: ABCD-EFGH-JKMN"; noteStyle() }
        addView(codeInput)
        button("이 코드로 연결", topDp = 14) {
            val c = SyncApi.normalizeCode(codeInput.text.toString())
            val server = SyncApi.normalizeServer(serverInput.text.toString())
            when {
                server.isBlank() -> toast("연동 서버 주소를 넣어 주세요.")
                c == null -> toast("연동 코드는 12글자예요. 다시 확인해 주세요.")
                else -> joinGroup(server, nameInput.text.toString()) { SyncApi.state(server, c); c }
            }
        }
        text("처음 연동하는 기기라면 코드를 새로 만들어요.", 14f, topDp = 14)
        button("새 연동 코드 만들기", topDp = 4, look = Look.QUIET) {
            val server = SyncApi.normalizeServer(serverInput.text.toString())
            if (server.isBlank()) toast("연동 서버 주소를 넣어 주세요.")
            else joinGroup(server, nameInput.text.toString()) { SyncApi.createGroup(server) }
        }
    }

    /** 서버와 확인한 뒤 연동 코드를 저장한다(네트워크는 다른 스레드에서). */
    private fun joinGroup(server: String, name: String, get: () -> String) {
        toast("연동 서버에 연결하는 중…")
        Thread {
            val result = try { Result.success(get()) } catch (e: Exception) { Result.failure(e) }
            runOnUiThread {
                result.onSuccess { c ->
                    store.syncServer = server
                    if (name.isNotBlank()) store.deviceName = name
                    store.syncCode = c
                    store.syncConnected = false
                    WatchService.sync(this)
                    toast("연동했어요!")
                    render()
                }.onFailure { e -> toast(e.message ?: "연결하지 못했어요.") }
            }
        }.start()
    }

    private fun restartService() {
        stopService(android.content.Intent(this, WatchService::class.java))
        WatchService.sync(this)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    /** 키 하나의 저장·지우기 칸. check 가 글을 돌려주면 저장하지 않고 그 글을 보여 준다. */
    private fun LinearLayout.keySection(name: String, hint: String, locked: Boolean, check: (String) -> String?) {
        val key = KeyBox.load(store, name)
        if (key != null) {
            text("저장됨: ${KeyBox.masked(key)}", 15f, topDp = 8)
            if (!locked) button("키 지우기", topDp = 2, look = Look.QUIET) {
                KeyBox.clear(store, name)
                render()
            }
            return
        }
        if (locked) {
            text("넣은 키 없음", 15f, topDp = 8)
            return
        }
        val input = EditText(context).apply {
            this.hint = hint
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            // 비밀번호 칸은 기본이 고정폭 글꼴이라 안내 글자가 띄엄띄엄 보였다
            noteStyle()
            typeface = Typeface.DEFAULT
        }
        addView(input, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        button("키 저장", topDp = 8) {
            val k = input.text.toString().trim()
            val problem = check(k)
            if (problem != null) {
                Toast.makeText(this@SettingsActivity, problem, Toast.LENGTH_SHORT).show()
            } else {
                KeyBox.save(store, name, k)
                render()
            }
        }
    }
}
