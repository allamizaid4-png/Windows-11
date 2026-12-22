package com.zaid.hyperdroid

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val background = Color.rgb(22, 32, 48)
    private val taskbarColor = Color.rgb(35, 48, 68)
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showStartupScreen()
        handler.postDelayed({ showDesktop() }, 1800L)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun showStartupScreen() {
        window.statusBarColor = background
        window.navigationBarColor = background

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(24), dp(28), dp(24))
            setBackgroundColor(background)
            alpha = 0f
        }

        val logo = TextView(this).apply {
            text = "⊞"
            textSize = 82f
            setTextColor(Color.rgb(0, 120, 215))
            gravity = Gravity.CENTER
        }
        root.addView(logo, LinearLayout.LayoutParams(-1, dp(112)))

        root.addView(TextView(this).apply {
            text = "HyperDroid"
            textSize = 29f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(48)))

        root.addView(TextView(this).apply {
            text = "Starting your Windows experience"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(36)))

        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(
                Color.rgb(0, 120, 215)
            )
        }
        root.addView(progress, LinearLayout.LayoutParams(dp(176), dp(4)).apply {
            topMargin = dp(24)
        })

        setContentView(root)
        root.animate().alpha(1f).setDuration(450L).start()
    }

    private fun showDesktop() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(this@MainActivity.background)
            setPadding(24, 28, 24, 18)
        }
        root.addView(TextView(this).apply {
            text = "HyperDroid"
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, 0, 1f))

        root.addView(TextView(this).apply {
            text = "Your Android desktop"
            textSize = 15f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, 48))

        root.addView(Button(this).apply {
            text = "Open applications"
            setOnClickListener { showAppDrawer() }
        }, LinearLayout.LayoutParams(-1, 58).apply {
            setMargins(12, 12, 12, 8)
        })

        root.addView(Button(this).apply {
            text = "Desktop information"
            setOnClickListener {
                Toast.makeText(this@MainActivity,
                    "HyperDroid Desktop foundation • version 0.1.0",
                    Toast.LENGTH_LONG).show()
            }
        }, LinearLayout.LayoutParams(-1, 54).apply {
            setMargins(12, 8, 12, 8)
        })

        root.addView(TextView(this).apply {
            text = "●   Start                         HyperDroid"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundColor(taskbarColor)
        }, LinearLayout.LayoutParams(-1, 58).apply {
            setMargins(0, 20, 0, 0)
        })

        window.statusBarColor = background
        window.navigationBarColor = taskbarColor
        setContentView(root)
    }

    private fun showAppDrawer() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
        if (apps.isEmpty()) {
            Toast.makeText(this, "No launchable applications found", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = apps.map { it.loadLabel(pm).toString() }.toTypedArray()
        android.app.AlertDialog.Builder(this)
            .setTitle("Applications")
            .setItems(labels) { _, index ->
                pm.getLaunchIntentForPackage(apps[index].activityInfo.packageName)?.let {
                    startActivity(it)
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
