package com.zaid.hyperdroid

import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val desktopColor = Color.rgb(22, 32, 48)
    private val taskbarColor = Color.rgb(35, 48, 68)
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("hyperdroid_settings", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showStartupScreen()
        handler.postDelayed({
            if (!isFinishing) showDesktop()
        }, 5000L)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
        }

    private fun showStartupScreen() {
        window.statusBarColor = desktopColor
        window.navigationBarColor = desktopColor
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(24), dp(28), dp(24))
            setBackgroundColor(desktopColor)
            alpha = 0f
        }
        root.addView(TextView(this).apply {
            text = "⊞"
            textSize = 82f
            setTextColor(Color.rgb(0, 120, 215))
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(112)))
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
        root.animate().alpha(1f).setDuration(500L).start()
    }

    private fun showDesktop() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(desktopColor)
            setPadding(dp(24), dp(28), dp(24), dp(18))
        }
        root.addView(TextView(this).apply {
            text = "HyperDroid"
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(TextView(this).apply {
            text = if (prefs.getString("mode", "normal") == "system")
                "Windows-style home screen" else "Windows-style app mode"
            textSize = 15f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(48)))
        root.addView(makeButton("Open applications") { showAppDrawer() },
            LinearLayout.LayoutParams(-1, dp(58)).apply {
                setMargins(dp(12), dp(12), dp(12), dp(8))
            })
        root.addView(makeButton("Lock HyperDroid") { showLockScreen() },
            LinearLayout.LayoutParams(-1, dp(54)).apply {
                setMargins(dp(12), dp(8), dp(12), dp(8))
            })
        root.addView(makeButton("Settings and mode") { showSettings() },
            LinearLayout.LayoutParams(-1, dp(54)).apply {
                setMargins(dp(12), dp(8), dp(12), dp(8))
            })
        root.addView(TextView(this).apply {
            text = "⊞   Start                         HyperDroid"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundColor(taskbarColor)
        }, LinearLayout.LayoutParams(-1, dp(58)).apply {
            topMargin = dp(20)
        })
        window.statusBarColor = desktopColor
        window.navigationBarColor = taskbarColor
        setContentView(root)
    }

    private fun showSettings() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            setBackgroundColor(desktopColor)
        }
        root.addView(TextView(this).apply {
            text = "HyperDroid Settings"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(76)))
        root.addView(TextView(this).apply {
            text = "Choose how HyperDroid works on your Android device."
            textSize = 15f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(70)))
        root.addView(makeButton("Mode 1 • Normal app") {
            prefs.edit().putString("mode", "normal").apply()
            Toast.makeText(this, "Normal app mode selected", Toast.LENGTH_SHORT).show()
            openHomeSettings()
        }, LinearLayout.LayoutParams(-1, dp(58)).apply {
            topMargin = dp(12)
        })
        root.addView(makeButton("Mode 2 • System-like launcher") {
            requestHomeRole()
        }, LinearLayout.LayoutParams(-1, dp(58)).apply {
            topMargin = dp(12)
        })
        root.addView(makeButton("Back to desktop") { showDesktop() },
            LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(20) })
        setContentView(root)
    }

    private fun requestHomeRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                if (roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
                    prefs.edit().putString("mode", "system").apply()
                    showDesktop()
                } else {
                    @Suppress("DEPRECATION")
                    startActivityForResult(
                        roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME), 41
                    )
                }
                return
            }
        }
        openHomeSettings()
    }

    @Deprecated("Required for compatibility with the Android Home role request")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41) {
            val roleManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                getSystemService(RoleManager::class.java) else null
            if (roleManager?.isRoleHeld(RoleManager.ROLE_HOME) == true) {
                prefs.edit().putString("mode", "system").apply()
                Toast.makeText(this, "HyperDroid is now your Home launcher", Toast.LENGTH_LONG).show()
                showDesktop()
            } else {
                Toast.makeText(this, "Home launcher was not changed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(this, "Choose your preferred Home app in Android settings", Toast.LENGTH_LONG).show()
        }
    }

    private fun showLockScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            setBackgroundColor(Color.rgb(20, 35, 55))
        }
        root.addView(TextView(this).apply {
            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            textSize = 58f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(100)))
        root.addView(TextView(this).apply {
            text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
            textSize = 18f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(48)))
        root.addView(makeButton("Unlock") { showDesktop() },
            LinearLayout.LayoutParams(dp(180), dp(56)).apply {
                gravity = Gravity.CENTER
                topMargin = dp(42)
            })
        setContentView(root)
        window.statusBarColor = Color.rgb(20, 35, 55)
        window.navigationBarColor = Color.rgb(20, 35, 55)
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
