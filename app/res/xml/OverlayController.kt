package com.example.emochiaimaker // <-- match your package name

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

class OverlayController(private val service: OverlayService) {

    private val wm = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var pillView: View? = null
    private var takeoverView: View? = null

    private val overlayType: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    fun showFloatingPill() {
        if (pillView != null || takeoverView != null) return

        val container = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(14, 8, 14, 8)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E61E1B2E"))
                cornerRadius = 50f
                setStroke(3, Color.parseColor("#8B5CF6"))
            }
        }

        val openBtn = Button(service).apply {
            text = "✨ AI Maker"
            setTextColor(Color.WHITE)
            textSize = 12f
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(10, 4, 10, 4)
        }
        container.addView(openBtn)

        val closeBtn = Button(service).apply {
            text = "✕"
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 12f
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(10, 4, 10, 4)
            setOnClickListener { service.stopSelf() }
        }
        container.addView(closeBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 240
        }

        openBtn.setOnTouchListener(object : View.OnTouchListener {
            var initX = 0; var initY = 0
            var touchX = 0f; var touchY = 0f
            var moved = false

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initX = params.x; initY = params.y
                        touchX = event.rawX; touchY = event.rawY
                        moved = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (touchX - event.rawX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) moved = true
                        params.x = initX + dx
                        params.y = initY + dy
                        wm.updateViewLayout(container, params)
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) openTakeoverScreen()
                    }
                }
                return true
            }
        })

        pillView = container
        wm.addView(container, params)
    }

    private fun hideFloatingPill() {
        pillView?.let {
            runCatching { wm.removeView(it) }
            pillView = null
        }
    }

    fun openTakeoverScreen() {
        hideFloatingPill()
        if (takeoverView != null) return

        val prefs = service.getSharedPreferences("emochi_ai_prefs", Context.MODE_PRIVATE)
        val apiKey = prefs.getString("gemini_api_key", "") ?: ""

        val root = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#E00F0D1A"))
            setPadding(40, 60, 40, 60)
        }

        val card = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 36, 36, 36)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E1B2E"))
                cornerRadius = 32f
                setStroke(3, Color.parseColor("#7C3AED"))
            }
        }

        card.addView(TextView(service).apply {
            text = "✨ Emochi AI Character Maker"
            setTextColor(Color.WHITE)
            textSize = 18f
            setPadding(0, 0, 0, 12)
        })

        card.addView(TextView(service).apply {
            text = "Describe your character specifications (personality, world, look, speech style, greeting):"
            setTextColor(Color.parseColor("#C4B5FD"))
            textSize = 13f
            setPadding(0, 0, 0, 20)
        })

        val specInput = EditText(service).apply {
            hint = "e.g., Cold-hearted yet secretly caring cyber-samurai named Ren who speaks in short clipped sentences..."
            setHintTextColor(Color.parseColor("#6B7280"))
            setTextColor(Color.WHITE)
            textSize = 14f
            minLines = 4
            maxLines = 7
            gravity = Gravity.TOP or Gravity.START
            setPadding(24, 24, 24, 24)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#13111C"))
                cornerRadius = 18f
                setStroke(2, Color.parseColor("#3B3355"))
            }
        }
        card.addView(specInput)

        val spinner = ProgressBar(service).apply {
            visibility = View.GONE
            setPadding(0, 16, 0, 8)
        }
        card.addView(spinner)

        val statusText = TextView(service).apply {
            setTextColor(Color.parseColor("#FBBF24"))
            textSize = 12f
            visibility = View.GONE
            setPadding(0, 8, 0, 8)
        }
        card.addView(statusText)

        val btnRow = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 24, 0, 0)
        }

        val generateBtn = Button(service).apply {
            text = "Generate & Send to Keyboard"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#7C3AED"))
                cornerRadius = 20f
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 12
            }
        }

        val closeBtn = Button(service).apply {
            text = "Cancel"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#374151"))
                cornerRadius = 20f
            }
            setOnClickListener {
                closeTakeoverScreen()
                showFloatingPill()
            }
        }

        btnRow.addView(generateBtn)
        btnRow.addView(closeBtn)
        card.addView(btnRow)

        generateBtn.setOnClickListener {
            val specs = specInput.text.toString().trim()
            if (apiKey.isBlank()) {
                Toast.makeText(service, "Save your Gemini API key in the main app first!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (specs.isBlank()) {
                Toast.makeText(service, "Enter your character specifications first.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            generateBtn.isEnabled = false
            spinner.visibility = View.VISIBLE
            statusText.text = "Generating character with AI..."
            statusText.visibility = View.VISIBLE

            AiCharacterGenerator.generate(
                apiKey = apiKey,
                userSpecs = specs,
                onSuccess = { character ->
                    CharacterStore.save(service, character)
                    // Also copy Name as backup
                    val clipboard = service.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("emochi_name", character.name))

                    closeTakeoverScreen()
                    showFloatingPill()
                    Toast.makeText(
                        service,
                        "✨ ${character.name} ready! Tap any box in Emochi & tap buttons on your AI Keyboard.",
                        Toast.LENGTH_LONG
                    ).show()
                },
                onError = { err ->
                    generateBtn.isEnabled = true
                    spinner.visibility = View.GONE
                    statusText.text = err
                }
            )
        }

        root.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            0,
            PixelFormat.TRANSLUCENT
        ).apply {
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        takeoverView = root
        wm.addView(root, params)
    }

    private fun closeTakeoverScreen() {
        takeoverView?.let {
            runCatching { wm.removeView(it) }
            takeoverView = null
        }
    }

    fun hideAll() {
        closeTakeoverScreen()
        hideFloatingPill()
    }
}
