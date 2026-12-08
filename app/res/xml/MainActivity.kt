package com.example.emochiaimaker // <-- match your package name

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("emochi_ai_prefs", Context.MODE_PRIVATE)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 72, 48, 48)
            setBackgroundColor(Color.parseColor("#13111C"))
        }

        layout.addView(TextView(this).apply {
            text = "Emochi AI Maker + Keyboard"
            setTextColor(Color.WHITE)
            textSize = 22f
            setPadding(0, 0, 0, 16)
        })

        statusView = TextView(this).apply {
            textSize = 14f
            setPadding(0, 0, 0, 24)
        }
        layout.addView(statusView)

        val apiInput = EditText(this).apply {
            hint = "Paste Gemini API Key (Google AI Studio)"
            setText(prefs.getString("gemini_api_key", ""))
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.parseColor("#1E1B2E"))
        }
        layout.addView(apiInput)

        layout.addView(Button(this).apply {
            text = "Save API Key"
            setOnClickListener {
                prefs.edit().putString("gemini_api_key", apiInput.text.toString().trim()).apply()
                Toast.makeText(this@MainActivity, "API Key Saved!", Toast.LENGTH_SHORT).show()
            }
        })

        layout.addView(Button(this).apply {
            text = "1. Grant 'Appear on top' Permission"
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        })

        layout.addView(Button(this).apply {
            text = "2. Enable 'Emochi AI Keyboard'"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        })

        layout.addView(Button(this).apply {
            text = "3. Select 'Emochi AI Keyboard'"
            setOnClickListener {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            }
        })

        layout.addView(Button(this).apply {
            text = "4. Start Overlay & Open Emochi"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Grant 'Appear on top' first!", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                ContextCompat.startForegroundService(
                    this@MainActivity,
                    Intent(this@MainActivity, OverlayService::class.java)
                )
                val launch = packageManager.getLaunchIntentForPackage("com.flow.mobile")
                if (launch != null) {
                    startActivity(launch)
                } else {
                    Toast.makeText(this@MainActivity, "Overlay started! Open Emochi manually.", Toast.LENGTH_SHORT).show()
                }
                updateStatus()
            }
        })

        layout.addView(Button(this).apply {
            text = "Stop AI Overlay"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
                updateStatus()
            }
        })

        setContentView(layout)
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val overlayOk = Settings.canDrawOverlays(this)
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val kbEnabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val running = OverlayService.isRunning

        statusView.text = buildString {
            append("Appear on top: ${if (overlayOk) "✅ Granted" else "❌ Needed"}\n")
            append("Emochi AI Keyboard: ${if (kbEnabled) "✅ Enabled" else "❌ Enable in Step 2"}\n")
            append("Floating Overlay: ${if (running) "✅ Running" else "⏸ Stopped"}")
        }
        statusView.setTextColor(
            if (overlayOk && kbEnabled) Color.parseColor("#34D399") else Color.parseColor("#FBBF24")
        )
    }
}
