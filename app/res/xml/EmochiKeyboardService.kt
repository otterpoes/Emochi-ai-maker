package com.example.emochiaimaker // <-- match your package name

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat

class EmochiKeyboardService : InputMethodService() {

    private var isUpper = false
    private var nextFieldIndex = 0
    private var statusLabel: TextView? = null
    private var aiButtonsContainer: LinearLayout? = null
    private val letterButtons = mutableListOf<Button>()
    private var currentEditorInfo: EditorInfo? = null

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var repeatRunnable: Runnable? = null

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#13111C"))
            setPadding(8, 10, 8, 16)
        }

        // 1. TOP STATUS BAR + AI CHARACTER FIELDS
        val topHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(10, 0, 10, 6)
        }

        statusLabel = TextView(this).apply {
            text = "✨ Emochi AI Keyboard"
            setTextColor(Color.parseColor("#C4B5FD"))
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        topHeader.addView(statusLabel)

        val switchKbBtn = makePillButton("🌐 Switch", "#2D2844", Color.WHITE) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }
        topHeader.addView(switchKbBtn)
        root.addView(topHeader)

        val aiScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(4, 0, 4, 10)
        }
        aiButtonsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        aiScroll.addView(aiButtonsContainer)
        root.addView(aiScroll)

        // 2. QWERTY + NUMBER ROWS
        letterButtons.clear()
        val rows = listOf(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
            listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
            listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
            listOf("⇧", "z", "x", "c", "v", "b", "n", "m", "⌫"),
            listOf(",", "SPACE", ".", "'", "↵")
        )

        rows.forEachIndexed { rowIdx, keys ->
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                if (rowIdx == 2) setPadding(28, 4, 28, 4) else setPadding(0, 4, 0, 4)
            }

            keys.forEach { key ->
                val weight = when (key) {
                    "SPACE" -> 4.2f
                    "⇧", "⌫", "↵" -> 1.5f
                    else -> 1f
                }

                val isSpecial = key in listOf("⇧", "⌫", "↵", "SPACE")
                val bg = when (key) {
                    "↵" -> "#7C3AED"
                    "⇧", "⌫" -> "#312C4A"
                    else -> "#231F36"
                }

                val btn = Button(this).apply {
                    text = if (key == "SPACE") "space" else key
                    setTextColor(Color.WHITE)
                    textSize = if (isSpecial) 14f else 16f
                    isAllCaps = false
                    setPadding(0, 0, 0, 0)
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor(bg))
                        cornerRadius = 14f
                    }
                    layoutParams = LinearLayout.LayoutParams(0, 118, weight).apply {
                        setMargins(5, 3, 5, 3)
                    }
                }

                if (key.length == 1 && key[0].isLetter()) {
                    letterButtons.add(btn)
                }

                when (key) {
                    "⌫" -> setupBackspaceHold(btn)
                    "⇧" -> btn.setOnClickListener { toggleShift() }
                    "SPACE" -> btn.setOnClickListener { commitString(" ") }
                    "↵" -> btn.setOnClickListener { handleEnter() }
                    else -> btn.setOnClickListener {
                        val out = if (isUpper && key.length == 1 && key[0].isLetter()) key.uppercase() else key
                        commitString(out)
                        if (isUpper) toggleShift()
                    }
                }

                rowLayout.addView(btn)
            }
            root.addView(rowLayout)
        }

        CharacterStore.onCharacterUpdated = {
            repeatHandler.post { refreshAiBar() }
        }
        refreshAiBar()

        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        currentEditorInfo = info
        refreshAiBar()
    }

    override fun onDestroy() {
        CharacterStore.onCharacterUpdated = null
        super.onDestroy()
    }

    private fun refreshAiBar() {
        val container = aiButtonsContainer ?: return
        container.removeAllViews()

        // Always offer the AI Maker takeover trigger right on the keyboard
        container.addView(makePillButton("✨ AI Maker", "#7C3AED", Color.WHITE) {
            openAiMakerOverlay()
        })

        val char = CharacterStore.load(this)
        if (char == null) {
            statusLabel?.text = "Tap ✨ AI Maker to generate a character"
            return
        }

        statusLabel?.text = "✨ ${char.name}"

        val fields = listOf(
            "Name" to char.name,
            "Intro" to char.intro,
            "Personality" to char.personality,
            "Greeting" to char.greeting,
            "Look" to char.appearancePrompt
        )

        container.addView(makePillButton("▶ Next", "#5B21B6", Color.WHITE) {
            val (label, value) = fields[nextFieldIndex % fields.size]
            commitString(value)
            nextFieldIndex = (nextFieldIndex + 1) % fields.size
            statusLabel?.text = "Typed $label → Next: ${fields[nextFieldIndex].first}"
        })

        fields.forEachIndexed { idx, (label, value) ->
            container.addView(makePillButton(label, "#2D2844", Color.WHITE) {
                commitString(value)
                nextFieldIndex = (idx + 1) % fields.size
                statusLabel?.text = "Typed $label!"
            })
        }

        container.addView(makePillButton("⌫ Clear Box", "#4B1D28", Color.parseColor("#FCA5A5")) {
            clearCurrentField()
        })
    }

    private fun makePillButton(label: String, bgHex: String, textColor: Int, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(textColor)
            textSize = 12f
            isAllCaps = false
            setPadding(22, 6, 22, 6)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = 24f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                84
            ).apply { marginEnd = 10 }
            setOnClickListener { onClick() }
        }
    }

    private fun openAiMakerOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Grant 'Appear on top' in Emochi AI Maker first!", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val intent = Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_OPEN_MAKER
            }
            ContextCompat.startForegroundService(this, intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Open Emochi AI Maker and tap Start AI Overlay first.", Toast.LENGTH_LONG).show()
        }
    }

    private fun commitString(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    private fun clearCurrentField() {
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(5000, 5000)
        ic.endBatchEdit()
        statusLabel?.text = "Cleared box"
    }

    private fun toggleShift() {
        isUpper = !isUpper
        letterButtons.forEach { btn ->
            val t = btn.text.toString()
            btn.text = if (isUpper) t.uppercase() else t.lowercase()
        }
    }

    private fun handleEnter() {
        val info = currentEditorInfo
        val ic = currentInputConnection ?: return
        val isMultiline = info != null &&
            (info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE

        if (!isMultiline && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    private fun setupBackspaceHold(btn: Button) {
        btn.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                    repeatRunnable = object : Runnable {
                        override fun run() {
                            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                            repeatHandler.postDelayed(this, 65)
                        }
                    }
                    repeatHandler.postDelayed(repeatRunnable!!, 400)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    repeatRunnable?.let { repeatHandler.removeCallbacks(it) }
                    repeatRunnable = null
                    true
                }
                else -> false
            }
        }
    }
}
