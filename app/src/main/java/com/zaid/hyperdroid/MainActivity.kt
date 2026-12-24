package com.zaid.hyperdroid

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Canvas
import android.graphics.RectF
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.graphics.drawable.GradientDrawable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * HyperDroid desktop shell — complete MainActivity replacement.
 * This is a Windows-inspired Android desktop environment, not a Windows OS/VM.
 */
class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("hyperdroid_settings", MODE_PRIVATE) }
    private val bg = Color.rgb(246, 248, 252)
    private val ink = Color.rgb(28, 32, 40)
    private val muted = Color.rgb(102, 111, 124)
    private val blue = Color.rgb(0, 103, 192)
    private val line = Color.rgb(225, 230, 238)
    private var desktop: FrameLayout? = null
    private var layer: FrameLayout? = null
    private var startView: View? = null
    private var quickView: View? = null
    private var clockView: TextView? = null
    private var dateView: TextView? = null
    private var state = "boot"
    private var immersiveApplied = false
    private var explorerUri: Uri? = null
    private var windowCount = 0

    private val clockTick = object : Runnable {
        override fun run() {
            val now = Date()
            clockView?.text = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
            dateView?.text = SimpleDateFormat("M/d/yyyy", Locale.getDefault()).format(now)
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        explorerUri = prefs.getString("explorer_tree_uri", null)?.let { Uri.parse(it) }
        showBoot()
        handler.postDelayed({ if (!isFinishing && state == "boot") showLock() }, 3000)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun shape(color: Int, radius: Int = 14, stroke: Int = Color.TRANSPARENT): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }

    private fun label(value: String, size: Float = 14f, color: Int = ink, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            includeFontPadding = true
        }

    private fun action(value: String, onTap: () -> Unit, primary: Boolean = false): TextView =
        label(value, 13f, if (primary) Color.WHITE else ink, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(15), dp(9), dp(15), dp(9))
            background = shape(if (primary) blue else Color.WHITE, 9, if (primary) blue else line)
            isClickable = true
            setOnClickListener { onTap() }
        }

    private fun column(pad: Int = 0) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        if (pad > 0) setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
    }

    private fun row() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun gap(parent: LinearLayout, h: Int = 10) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(h)))
    }

    private fun icon(glyph: String, tint: Int = blue, size: Int = 42): View {
        val tile = FrameLayout(this).apply {
            background = shape(Color.WHITE, 11, Color.rgb(232, 236, 243))
        }
        tile.addView(label(glyph, 23f, tint, true).apply { gravity = Gravity.CENTER },
            FrameLayout.LayoutParams(-1, -1))
        tile.layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
        return tile
    }

    private fun appIcon(name: String, size: Int = 40): View {
        val spec = when (name) {
            "Microsoft Edge" -> Triple("e", Color.rgb(0, 145, 190), Color.TRANSPARENT)
            "Word" -> Triple("W", Color.WHITE, Color.rgb(35, 104, 190))
            "Excel" -> Triple("X", Color.WHITE, Color.rgb(24, 132, 83))
            "PowerPoint" -> Triple("P", Color.WHITE, Color.rgb(204, 77, 38))
            "Mail" -> Triple("✉", Color.rgb(0, 110, 190), Color.TRANSPARENT)
            "Calendar" -> Triple("▦", Color.rgb(0, 125, 190), Color.TRANSPARENT)
            "Microsoft Store" -> Triple("▦", Color.WHITE, Color.rgb(30, 89, 155))
            "Photos" -> Triple("◉", Color.rgb(35, 140, 205), Color.TRANSPARENT)
            "Settings" -> Triple("⚙", Color.rgb(105, 115, 125), Color.TRANSPARENT)
            "OneNote 2016" -> Triple("N", Color.WHITE, Color.rgb(122, 65, 142))
            "Calculator" -> Triple("▦", Color.rgb(88, 105, 118), Color.TRANSPARENT)
            "Alarms & Clock" -> Triple("◷", Color.rgb(92, 107, 120), Color.TRANSPARENT)
            "Notepad" -> Triple("▤", Color.rgb(0, 133, 165), Color.TRANSPARENT)
            "Paint" -> Triple("🎨", Color.rgb(40, 125, 190), Color.TRANSPARENT)
            "File Explorer" -> Triple("📁", Color.rgb(218, 160, 28), Color.TRANSPARENT)
            "Movies & TV" -> Triple("▶", Color.WHITE, Color.rgb(35, 126, 193))
            "Tips" -> Triple("●", Color.rgb(0, 151, 190), Color.TRANSPARENT)
            "PC Health Check" -> Triple("♥", Color.rgb(0, 155, 190), Color.TRANSPARENT)
            "Recycle Bin" -> Triple("♻", Color.rgb(0, 130, 190), Color.TRANSPARENT)
            "User" -> Triple("👤", Color.WHITE, Color.rgb(123, 139, 158))
            else -> Triple("▦", blue, Color.TRANSPARENT)
        }
        val box = FrameLayout(this).apply {
            if (spec.third != Color.TRANSPARENT) background = shape(spec.third, if (name == "User") size / 2 else 5)
            layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
        }
        box.addView(label(spec.first, when (name) { "Paint", "File Explorer" -> 24f; "User" -> 20f; else -> 27f }, spec.second, true).apply {
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(-1, -1))
        return box
    }

    private fun showBoot() {
        state = "boot"
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        val frame = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        frame.addView(WinLogo(this), FrameLayout.LayoutParams(dp(74), dp(74), Gravity.CENTER).apply { topMargin = -dp(70) })
        frame.addView(label("•••", 18f, Color.WHITE).apply { gravity = Gravity.CENTER },
            FrameLayout.LayoutParams(dp(60), dp(35), Gravity.CENTER).apply { topMargin = dp(112) })
        setContentView(frame)
    }

    private fun immersive() {
        if (immersiveApplied) return
        immersiveApplied = true
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
    }

    private fun showLock() {
        state = "lock"
        immersive()
        val frame = FrameLayout(this)
        frame.addView(Bloom(this, vivid = true))
        frame.addView(View(this).apply { setBackgroundColor(Color.argb(45, 3, 12, 32)) })
        val info = column().apply { setPadding(dp(58), dp(68), 0, 0) }
        val time = label("", 68f, Color.WHITE)
        val day = label("", 20f, Color.WHITE)
        info.addView(time)
        info.addView(day)
        frame.addView(info, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        val unlock = column().apply { gravity = Gravity.CENTER }
        unlock.addView(label("⌃", 34f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = shape(Color.argb(65, 255, 255, 255), 40)
        }, LinearLayout.LayoutParams(dp(58), dp(58)).apply { gravity = Gravity.CENTER })
        unlock.addView(label("Swipe up to sign in", 14f, Color.WHITE).apply { gravity = Gravity.CENTER })
        frame.addView(unlock, FrameLayout.LayoutParams(-1, dp(105), Gravity.BOTTOM).apply { bottomMargin = dp(22) })
        var down = 0f
        frame.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { down = e.y; true }
                MotionEvent.ACTION_UP -> { if (down - e.y > dp(30)) showSignIn(); true }
                else -> true
            }
        }
        setContentView(frame)
        val tick = object : Runnable {
            override fun run() {
                if (state != "lock") return
                val now = Date()
                time.text = SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
                day.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
                handler.postDelayed(this, 1000)
            }
        }
        handler.post(tick)
    }

    private fun showSignIn() {
        state = "signin"
        immersive()
        val frame = FrameLayout(this)
        frame.addView(Bloom(this, vivid = true))
        frame.addView(View(this).apply { setBackgroundColor(Color.argb(34, 3, 12, 32)) })

        val center = column().apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(16), dp(12), dp(16))
        }
        val avatar = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(70, 232, 245, 255))
                setStroke(dp(2), Color.argb(235, 255, 255, 255))
            }
            elevation = dp(10).toFloat()
            contentDescription = "Sign in"
            isClickable = true
            setOnClickListener { showDesktop() }
        }
        avatar.addView(label("👤", 54f, Color.WHITE).apply { gravity = Gravity.CENTER },
            FrameLayout.LayoutParams(-1, -1))
        center.addView(avatar, LinearLayout.LayoutParams(dp(126), dp(126)).apply {
            gravity = Gravity.CENTER
            bottomMargin = dp(16)
        })
        center.addView(label(prefs.getString("user_name", "Amanda Brady") ?: "Amanda Brady", 21f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setShadowLayer(3f, 0f, dp(1).toFloat(), Color.argb(120, 0, 0, 0))
        })
        center.addView(label("●", 17f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(9), 0, dp(4))
        })
        center.addView(label("Looking for you", 13f, Color.WHITE).apply { gravity = Gravity.CENTER })
        center.addView(label("Sign-in options", 12f, Color.rgb(238, 244, 252)).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(15), 0, dp(8))
        })
        val options = row().apply { gravity = Gravity.CENTER }
        listOf("▦", "☺", "◉").forEachIndexed { index, symbol ->
            val option = label(symbol, 24f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                background = shape(Color.argb(72, 255, 255, 255), 7, Color.argb(120, 255, 255, 255))
                contentDescription = when (index) { 0 -> "PIN sign in"; 1 -> "Face sign in"; else -> "Fingerprint sign in" }
                setOnClickListener { showDesktop() }
            }
            options.addView(option, LinearLayout.LayoutParams(dp(42), dp(42)).apply {
                marginStart = dp(5); marginEnd = dp(5)
            })
        }
        center.addView(options)
        frame.addView(center, FrameLayout.LayoutParams(-1, -1))

        val footer = row().apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, 0, dp(22), dp(8))
            addView(label("◉", 17f, Color.WHITE).apply {
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(10), dp(12), dp(10))
                contentDescription = "Network"
                setOnClickListener { androidSettings(Settings.ACTION_WIFI_SETTINGS) }
            })
            addView(label("♿", 17f, Color.WHITE).apply {
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setOnClickListener { androidSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
            })
            addView(label("⏻", 17f, Color.WHITE).apply {
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setOnClickListener { powerMenu() }
            })
        }
        frame.addView(footer, FrameLayout.LayoutParams(-1, dp(58), Gravity.BOTTOM))
        frame.setOnClickListener { showDesktop() }
        setContentView(frame)
    }

        private fun showDesktop() {
        state = "desktop"
        immersive()
        startView = null
        quickView = null
        val frame = FrameLayout(this)
        desktop = frame
        frame.addView(Bloom(this, vivid = false))

        val recycle = column(3).apply {
            gravity = Gravity.CENTER
            isClickable = true
            contentDescription = "Recycle Bin"
            setOnClickListener { recycleBin() }
        }
        recycle.addView(appIcon("Recycle Bin", 44), LinearLayout.LayoutParams(dp(44), dp(44)).apply {
            gravity = Gravity.CENTER
        })
        recycle.addView(label("Recycle Bin", 10f, Color.WHITE).apply {
            gravity = Gravity.CENTER
            setShadowLayer(3f, 1f, 1f, Color.BLACK)
        })
        frame.addView(recycle, FrameLayout.LayoutParams(dp(92), dp(78), Gravity.TOP or Gravity.START).apply {
            topMargin = dp(8); marginStart = dp(7)
        })

        val taskbar = FrameLayout(this).apply {
            background = shape(Color.argb(238, 242, 246, 252), 0, Color.argb(220, 255, 255, 255))
            elevation = dp(22).toFloat()
        }
        val centered = row().apply { gravity = Gravity.CENTER }
        val start = WinLogo(this).apply {
            contentDescription = "Start"
            isClickable = true
            setOnClickListener { toggleStart() }
        }
        centered.addView(start, LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(5) })
        centered.addView(label("⌕", 22f, Color.rgb(38, 47, 59)).apply {
            gravity = Gravity.CENTER
            contentDescription = "Search"
            setOnClickListener { searchDialog() }
        }, LinearLayout.LayoutParams(dp(30), dp(32)).apply { marginEnd = dp(4) })
        centered.addView(label("▣", 19f, Color.rgb(67, 88, 109)).apply {
            gravity = Gravity.CENTER
            contentDescription = "Task view"
        }, LinearLayout.LayoutParams(dp(30), dp(32)).apply { marginEnd = dp(3) })

        val taskPins = listOf(
            Triple("e", Color.rgb(0, 143, 189), { openBrowser() }),
            Triple("📁", Color.rgb(218, 160, 28), { openExplorer() }),
            Triple("▦", Color.rgb(35, 102, 175), { appsWindow() }),
            Triple("✉", Color.rgb(0, 110, 190), { launchAndroidApp("Calendar") }),
            Triple("⚙", Color.rgb(105, 115, 125), { settingsWindow() })
        )
        taskPins.forEach { pin ->
            centered.addView(label(pin.first, 20f, pin.second, true).apply {
                gravity = Gravity.CENTER
                setOnClickListener { pin.third() }
            }, LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                marginStart = dp(2); marginEnd = dp(2)
            })
        }
        taskbar.addView(centered, FrameLayout.LayoutParams(-2, -1, Gravity.CENTER))

        val tray = row().apply { gravity = Gravity.CENTER; setPadding(dp(8), 0, dp(8), 0) }
        tray.addView(label("⌃  ◉  ◖", 13f, ink).apply {
            gravity = Gravity.CENTER
            contentDescription = "Quick settings"
            setOnClickListener { toggleQuick() }
        }, LinearLayout.LayoutParams(dp(62), dp(44)))
        val timeBox = column().apply { gravity = Gravity.CENTER }
        clockView = label("", 11f, ink).apply { gravity = Gravity.CENTER }
        dateView = label("", 9f, muted).apply { gravity = Gravity.CENTER }
        timeBox.addView(clockView)
        timeBox.addView(dateView)
        tray.addView(timeBox, LinearLayout.LayoutParams(dp(76), dp(44)))
        taskbar.addView(tray, FrameLayout.LayoutParams(-2, -1, Gravity.END))

        frame.addView(taskbar, FrameLayout.LayoutParams(-1, dp(36), Gravity.BOTTOM))
        layer = FrameLayout(this)
        frame.addView(layer, FrameLayout.LayoutParams(-1, -1))
        setContentView(frame)
        handler.removeCallbacks(clockTick)
        handler.post(clockTick)
    }

        private fun toggleStart() {
        startView?.let { layer?.removeView(it); startView = null; return }
        closeQuick()

        val content = column().apply {
            background = shape(Color.argb(248, 246, 248, 253), 9, Color.argb(225, 255, 255, 255))
            setPadding(dp(48), dp(24), dp(48), dp(14))
        }

        val heading = row().apply { gravity = Gravity.CENTER_VERTICAL }
        heading.addView(label("Pinned", 15f, ink, true), LinearLayout.LayoutParams(0, dp(34), 1f))
        heading.addView(action("All apps  ›", { appsWindow(); toggleStart() }))
        content.addView(heading)

        val pinned = listOf(
            "Microsoft Edge", "Word", "Excel", "PowerPoint", "Mail", "Calendar",
            "Microsoft Store", "Photos", "Settings", "OneNote 2016", "Calculator", "Alarms & Clock",
            "Notepad", "Paint", "File Explorer", "Movies & TV", "Tips", "PC Health Check"
        )
        val grid = GridLayout(this).apply {
            columnCount = 6
            useDefaultMargins = false
            setPadding(0, dp(4), 0, dp(9))
        }
        pinned.forEach { name ->
            val tile = column(2).apply {
                gravity = Gravity.CENTER
                tag = name
                isClickable = true
                setOnClickListener {
                    when (name) {
                        "Microsoft Edge" -> openBrowser()
                        "Settings" -> settingsWindow()
                        "File Explorer" -> openExplorer()
                        "Notepad" -> notesWindow()
                        "Calendar" -> launchAndroidApp("Calendar")
                        "Alarms & Clock" -> launchAndroidApp("Clock")
                        "Calculator" -> launchAndroidApp("Calculator")
                        else -> Toast.makeText(this@MainActivity, name, Toast.LENGTH_SHORT).show()
                    }
                    toggleStart()
                }
            }
            tile.addView(appIcon(name, 30), LinearLayout.LayoutParams(dp(30), dp(30)).apply {
                gravity = Gravity.CENTER
                bottomMargin = dp(3)
            })
            tile.addView(label(name, 9.5f, ink).apply { gravity = Gravity.CENTER })
            grid.addView(tile, GridLayout.LayoutParams().apply {
                width = 0
                height = dp(62)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            })
        }
        content.addView(grid)

        val recommendedTitle = row().apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label("Recommended", 15f, ink, true), LinearLayout.LayoutParams(0, dp(36), 1f))
        }
        content.addView(recommendedTitle)

        val recommended = listOf(
            Triple("Journal", "Recently added", "▤"),
            Triple("Netflix", "Recently added", "N"),
            Triple("Spotify", "Recently added", "●"),
            Triple("Pinterest", "Recently added", "P"),
            Triple("My Finances", "54m ago", "X"),
            Triple("First Windows 11 Flight Blog Post", "55m ago", "W")
        )
        val recGrid = GridLayout(this).apply { columnCount = 2; useDefaultMargins = false }
        recommended.forEachIndexed { index, item ->
            val cell = row().apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(5), dp(3), dp(5), dp(3))
                isClickable = true
                setOnClickListener {
                    Toast.makeText(this@MainActivity, item.first, Toast.LENGTH_SHORT).show()
                }
            }
            val mark = label(item.third, 20f, when (item.third) {
                "N" -> Color.RED
                "●" -> Color.rgb(22, 185, 90)
                "P" -> Color.rgb(205, 32, 78)
                "X" -> Color.rgb(28, 135, 80)
                "W" -> Color.rgb(30, 100, 190)
                else -> blue
            }, true).apply { gravity = Gravity.CENTER }
            cell.addView(mark, LinearLayout.LayoutParams(dp(34), dp(38)).apply { marginEnd = dp(8) })
            val texts = column()
            texts.addView(label(item.first, 10f, ink, true).apply { maxLines = 1 })
            texts.addView(label(item.second, 9f, muted))
            cell.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            recGrid.addView(cell, GridLayout.LayoutParams().apply {
                width = 0
                height = dp(44)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(2), 0, dp(4), 0)
            })
        }
        content.addView(recGrid)

        val divider = View(this).apply { setBackgroundColor(Color.rgb(226, 231, 239)) }
        content.addView(divider, LinearLayout.LayoutParams(-1, dp(1)).apply {
            topMargin = dp(8); bottomMargin = dp(6)
        })
        val footer = row().apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(3), dp(4), 0)
            addView(appIcon("User", 34), LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) })
            addView(label(prefs.getString("user_name", "Amanda Brady") ?: "Amanda Brady", 11f, ink).apply {
                contentDescription = "User account"
            }, LinearLayout.LayoutParams(0, dp(40), 1f))
            addView(label("⏻", 21f, Color.rgb(70, 80, 92)).apply {
                gravity = Gravity.CENTER
                contentDescription = "Power"
                setOnClickListener { powerMenu() }
            }, LinearLayout.LayoutParams(dp(42), dp(40)))
        }
        content.addView(footer)

        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val density = resources.displayMetrics.density
        val widthDp = screenW / density
        val requestedWidth = if (widthDp >= 600) (screenW * .47f).toInt() else (screenW * .92f).toInt()
        val panelWidth = min(dp(720), requestedWidth)
        val panelHeight = min((screenH * .73f).toInt(), dp(740))
        val scroller = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            background = shape(Color.argb(248, 246, 248, 253), 9, Color.argb(225, 255, 255, 255))
            elevation = dp(30).toFloat()
            addView(content)
        }
        layer?.addView(scroller, FrameLayout.LayoutParams(panelWidth, panelHeight,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(45) })
        startView = scroller
    }

        private fun closeQuick() {
        quickView?.let { layer?.removeView(it) }
        quickView = null
    }

    private fun toggleQuick() {
        quickView?.let { closeQuick(); return }
        startView?.let { layer?.removeView(it); startView = null }
        val panel = column(16).apply {
            background = shape(Color.argb(250, 247, 249, 253), 18, Color.WHITE)
            elevation = dp(28).toFloat()
        }
        val toggles = listOf("Wi-Fi", "Bluetooth", "Airplane mode", "Battery saver", "Night light", "Accessibility")
        val grid = GridLayout(this).apply { columnCount = 2 }
        toggles.forEach { name ->
            val tile = action("◉   $name", {
                when (name) {
                    "Wi-Fi" -> androidSettings(Settings.ACTION_WIFI_SETTINGS)
                    "Bluetooth" -> androidSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
                    "Accessibility" -> androidSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    else -> Toast.makeText(this@MainActivity, "$name is controlled by Android", Toast.LENGTH_SHORT).show()
                }
            })
            grid.addView(tile, GridLayout.LayoutParams().apply {
                width = 0; height = dp(48); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            })
        }
        panel.addView(grid)
        panel.addView(action("Open Settings", { settingsWindow(); closeQuick() }))
        layer?.addView(panel, FrameLayout.LayoutParams(dp(310), -2, Gravity.BOTTOM or Gravity.END).apply {
            bottomMargin = dp(60); marginEnd = dp(10)
        })
        quickView = panel
    }

    private fun addWindow(title: String, body: View, widthRatio: Float = .78f) {
        if (state != "desktop") showDesktop()
        windowCount++
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val w = min((screenW * widthRatio).toInt(), dp(980))
        val h = min((screenH * .76f).toInt(), dp(700))
        val shell = column().apply {
            background = shape(Color.rgb(250, 251, 253), 12, Color.rgb(220, 225, 233))
            elevation = dp(32).toFloat()
            clipToOutline = true
        }
        val titlebar = row().apply {
            background = shape(Color.rgb(250, 251, 253), 0)
            setPadding(dp(12), 0, dp(8), 0)
        }
        titlebar.addView(label("▦   $title", 12f, ink, true), LinearLayout.LayoutParams(0, dp(42), 1f))
        titlebar.addView(label("—", 17f, muted).apply { gravity = Gravity.CENTER; setOnClickListener { shell.visibility = View.GONE } },
            LinearLayout.LayoutParams(dp(38), dp(42)))
        titlebar.addView(label("□", 15f, muted).apply { gravity = Gravity.CENTER; setOnClickListener {
            val lp = shell.layoutParams as? FrameLayout.LayoutParams
            if (lp != null) {
                lp.width = if (lp.width == -1) w else -1
                lp.height = if (lp.height == -1) h else -1
                lp.gravity = if (lp.width == -1) Gravity.CENTER else Gravity.CENTER
                shell.layoutParams = lp
            }
        } }, LinearLayout.LayoutParams(dp(38), dp(42)))
        titlebar.addView(label("✕", 15f, ink).apply { gravity = Gravity.CENTER; setOnClickListener { layer?.removeView(shell) } },
            LinearLayout.LayoutParams(dp(38), dp(42)))
        shell.addView(titlebar)
        shell.addView(View(this).apply { setBackgroundColor(line) }, LinearLayout.LayoutParams(-1, dp(1)))
        shell.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        var sx = 0f; var sy = 0f; var startX = 0; var startY = 0
        titlebar.setOnTouchListener { _, e ->
            val lp = shell.layoutParams as? FrameLayout.LayoutParams
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX; sy = e.rawY
                    startX = lp?.leftMargin ?: 0; startY = lp?.topMargin ?: 0
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (lp != null) {
                        lp.gravity = Gravity.TOP or Gravity.START
                        lp.leftMargin = startX + (e.rawX - sx).toInt()
                        lp.topMargin = startY + (e.rawY - sy).toInt()
                        shell.layoutParams = lp
                    }
                    true
                }
                else -> false
            }
        }
        layer?.addView(shell, FrameLayout.LayoutParams(w, h, Gravity.CENTER))
        shell.bringToFront()
    }

    private fun appsWindow() {
        val body = column(18)
        body.addView(label("All apps", 24f, ink, true))
        body.addView(label("Your apps and shortcuts", 12f, muted))
        gap(body, 14)
        val grid = GridLayout(this).apply { columnCount = 4 }
        val names = listOf("Microsoft Edge", "File Explorer", "Settings", "Notepad", "Calendar", "Clock", "Camera", "Calculator")
        names.forEach { name ->
            val cell = column(8).apply {
                gravity = Gravity.CENTER
                setOnClickListener {
                    when (name) {
                        "Microsoft Edge" -> openBrowser()
                        "File Explorer" -> openExplorer()
                        "Settings" -> settingsWindow()
                        "Notepad" -> notesWindow()
                        else -> launchAndroidApp(name)
                    }
                }
            }
            cell.addView(icon("▦", blue, 42), LinearLayout.LayoutParams(dp(42), dp(42)).apply { gravity = Gravity.CENTER })
            cell.addView(label(name, 10f, ink).apply { gravity = Gravity.CENTER })
            grid.addView(cell, GridLayout.LayoutParams().apply { width = 0; height = dp(86); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) })
        }
        body.addView(grid)
        addWindow("All apps", body, .72f)
    }

    private fun settingsWindow() {
        val body = row().apply { gravity = Gravity.TOP }
        val side = column(12).apply { background = shape(Color.rgb(242, 245, 250), 0) }
        side.addView(label("Settings", 22f, ink, true))
        side.addView(label("Local user", 11f, muted))
        val content = column(16)
        val scroll = ScrollView(this)
        val page = column()
        page.addView(label("System", 24f, ink, true))
        page.addView(label("Manage your device and desktop experience", 12f, muted))
        val categories = listOf(
            Triple("Display", "Brightness, scale and display settings", Settings.ACTION_DISPLAY_SETTINGS),
            Triple("Sound", "Volume and audio devices", Settings.ACTION_SOUND_SETTINGS),
            Triple("Bluetooth & devices", "Connected devices and keyboard", Settings.ACTION_BLUETOOTH_SETTINGS),
            Triple("Network & internet", "Wi-Fi and connectivity", Settings.ACTION_WIFI_SETTINGS),
            Triple("Apps", "Installed apps and defaults", Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS),
            Triple("Accessibility", "Accessibility features", Settings.ACTION_ACCESSIBILITY_SETTINGS),
            Triple("Privacy & security", "Android security settings", Settings.ACTION_SECURITY_SETTINGS),
            Triple("Date & time", "Time, date and timezone", Settings.ACTION_DATE_SETTINGS)
        )
        categories.forEach { item ->
            val card = row().apply {
                background = shape(Color.WHITE, 10, line)
                setPadding(dp(10), dp(8), dp(8), dp(8))
                setOnClickListener { androidSettings(item.third) }
            }
            card.addView(icon("⚙", blue, 36), LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) })
            val labels = column()
            labels.addView(label(item.first, 12f, ink, true))
            labels.addView(label(item.second, 10f, muted))
            card.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(label("›", 22f, muted))
            page.addView(card, LinearLayout.LayoutParams(-1, dp(58)).apply { bottomMargin = dp(7) })
        }
        val mode = row().apply {
            background = shape(Color.WHITE, 10, line); setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnClickListener { modeDialog() }
        }
        mode.addView(label("Desktop mode     Normal app / Default launcher", 12f, ink, true), LinearLayout.LayoutParams(0, dp(42), 1f))
        mode.addView(label("›", 22f, muted))
        page.addView(mode)
        page.addView(action("Personalization", { personalizationWindow() }))
        page.addView(action("About HyperDroid", {
            AlertDialog.Builder(this@MainActivity).setTitle("About HyperDroid")
                .setMessage("HyperDroid is a Windows-inspired Android desktop shell. It does not replace Android or install Windows.")
                .setPositiveButton("OK", null).show()
        }))
        scroll.addView(page)
        content.addView(scroll)
        side.addView(label("Home", 12f, blue, true).apply { setPadding(0, dp(18), 0, dp(12)) })
        side.addView(label("System", 12f, ink).apply { setPadding(0, dp(10), 0, dp(10)) })
        body.addView(side, LinearLayout.LayoutParams(dp(160), -1))
        body.addView(content, LinearLayout.LayoutParams(0, -1, 1f))
        addWindow("Settings", body, .94f)
    }

    private fun personalizationWindow() {
        val body = column(20)
        body.addView(label("Personalization", 24f, ink, true))
        body.addView(label("Choose your desktop background", 13f, muted))
        body.addView(action("Windows 11 Bloom", {
            prefs.edit().putString("wallpaper", "bloom").apply()
            Toast.makeText(this, "Bloom wallpaper selected", Toast.LENGTH_SHORT).show()
            showDesktop()
        }))
        body.addView(action("Deep blue", {
            prefs.edit().putString("wallpaper", "dark").apply()
            Toast.makeText(this, "Blue wallpaper selected", Toast.LENGTH_SHORT).show()
            showDesktop()
        }))
        addWindow("Personalization", body, .58f)
    }

    private fun notesWindow() {
        val body = column(12)
        val editor = EditText(this).apply {
            hint = "Start typing..."
            gravity = Gravity.TOP or Gravity.START
            textSize = 15f
            setTextColor(ink)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = shape(Color.WHITE, 8, line)
            setText(prefs.getString("last_note", ""))
        }
        body.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))
        body.addView(action("Save", {
            prefs.edit().putString("last_note", editor.text.toString()).apply()
            Toast.makeText(this, "Note saved", Toast.LENGTH_SHORT).show()
        }, true))
        addWindow("Notepad", body, .68f)
    }

    private fun openExplorer() {
        val body = column(14)
        val toolbar = row()
        toolbar.addView(action("Choose folder", {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            startActivityForResult(intent, 72)
        }))
        toolbar.addView(action("Home", { explorerContent(body) }))
        body.addView(toolbar)
        val listing = column()
        body.addView(listing, LinearLayout.LayoutParams(-1, 0, 1f))
        explorerContent(listing)
        addWindow("File Explorer", body, .9f)
    }

    private fun explorerContent(target: LinearLayout) {
        target.removeAllViews()
        target.addView(label("Home", 23f, ink, true))
        target.addView(label("Quick access", 12f, muted))
        listOf("Desktop", "Documents", "Downloads", "Pictures", "Music", "Videos").forEach { name ->
            val item = row().apply {
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = shape(Color.WHITE, 9, line)
                addView(icon("▰", blue, 34), LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) })
                addView(label(name, 13f, ink, true))
                setOnClickListener {
                    if (explorerUri == null) {
                        Toast.makeText(this@MainActivity, "Choose a folder to browse Android files", Toast.LENGTH_SHORT).show()
                    } else browseTree(explorerUri!!)
                }
            }
            target.addView(item, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(6) })
        }
        if (explorerUri != null) target.addView(action("Browse selected folder", { browseTree(explorerUri!!) }))
    }

    private fun browseTree(uri: Uri) {
        val rootId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        val childrenUri = rootId?.let { DocumentsContract.buildChildDocumentsUriUsingTree(uri, it) }
        val names = mutableListOf<String>()
        if (childrenUri != null) runCatching {
            contentResolver.query(childrenUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                while (c.moveToNext()) names.add(c.getString(0))
            }
        }
        AlertDialog.Builder(this).setTitle("Selected folder")
            .setItems(names.toTypedArray()) { _, _ -> }.setPositiveButton("OK", null).show()
    }

    private fun recycleBin() {
        AlertDialog.Builder(this).setTitle("Recycle Bin")
            .setMessage("Android does not provide a Windows recycle bin.")
            .setPositiveButton("OK", null).show()
    }

    private fun searchDialog() {
        val input = EditText(this).apply { hint = "Search the web"; setSingleLine(true) }
        AlertDialog.Builder(this).setTitle("Search").setView(input)
            .setPositiveButton("Search") { _, _ ->
                val q = Uri.encode(input.text.toString())
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$q"))) }
            }.setNegativeButton("Cancel", null).show()
    }

    private fun openBrowser() {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.microsoft.com/edge"))) }
            .onFailure { searchDialog() }
    }

    private fun launchAndroidApp(name: String) {
        val intent = when (name) {
            "Calendar" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
            "Clock" -> Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)
            "Camera" -> Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
            "Calculator" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
            else -> null
        }
        val ok = runCatching {
            if (intent != null && intent.resolveActivity(packageManager) != null) startActivity(intent)
            else throw IllegalStateException()
        }.isSuccess
        if (!ok) Toast.makeText(this, "$name is not available", Toast.LENGTH_SHORT).show()
    }

    private fun androidSettings(action: String) {
        runCatching { startActivity(Intent(action)) }
            .onFailure { Toast.makeText(this, "Android settings unavailable", Toast.LENGTH_SHORT).show() }
    }

    private fun modeDialog() {
        val current = if (prefs.getString("mode", "normal") == "launcher") 1 else 0
        AlertDialog.Builder(this).setTitle("Desktop mode")
            .setSingleChoiceItems(arrayOf("Normal app", "Default launcher"), current) { dialog, which ->
                prefs.edit().putString("mode", if (which == 1) "launcher" else "normal").apply()
                dialog.dismiss()
                if (which == 1) {
                    androidSettings(Settings.ACTION_HOME_SETTINGS)
                    Toast.makeText(this, "Choose HyperDroid as Home app", Toast.LENGTH_LONG).show()
                }
            }.setNegativeButton("Cancel", null).show()
    }

    private fun powerMenu() {
        AlertDialog.Builder(this).setTitle("Power").setItems(arrayOf("Lock", "Android settings", "Close HyperDroid")) { _, which ->
            when (which) {
                0 -> showLock()
                1 -> androidSettings(Settings.ACTION_SETTINGS)
                2 -> finish()
            }
        }.show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 72 && resultCode == RESULT_OK) {
            data?.data?.let { uri ->
                val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                runCatching { contentResolver.takePersistableUriPermission(uri, flags) }
                explorerUri = uri
                prefs.edit().putString("explorer_tree_uri", uri.toString()).apply()
                Toast.makeText(this, "Folder selected", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onBackPressed() {
        when (state) {
            "desktop" -> {
                if (startView != null) toggleStart()
                else if (quickView != null) closeQuick()
                else if (prefs.getString("mode", "normal") == "normal") finish()
            }
            "signin" -> showLock()
            "lock" -> if (prefs.getString("mode", "normal") == "normal") finish() else showDesktop()
            else -> super.onBackPressed()
        }
    }

    override fun onResume() {
        super.onResume()
        if (state == "desktop") handler.post(clockTick)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private class WinLogo(context: android.content.Context) : View(context) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            val s = min(width, height).toFloat()
            if (s <= 0f) return
            val x = (width - s) / 2f; val y = (height - s) / 2f
            val gap = s * .055f; val half = (s - gap) / 2f
            p.color = Color.rgb(0, 158, 226)
            canvas.drawRect(x, y, x + half, y + half, p)
            canvas.drawRect(x + half + gap, y, x + s, y + half, p)
            canvas.drawRect(x, y + half + gap, x + half, y + s, p)
            canvas.drawRect(x + half + gap, y + half + gap, x + s, y + s, p)
        }
    }

    private class Bloom(context: android.content.Context, private val vivid: Boolean = false) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val wallpaper: android.graphics.Bitmap? = context.resources.run {
            val resourceName = if (vivid) "bloom_login" else "bloom_desktop"
            val resourceId = getIdentifier(resourceName, "drawable", context.packageName)
            if (resourceId != 0) BitmapFactory.decodeResource(this, resourceId) else null
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            wallpaper?.let { bitmap ->
                val scale = max(w / bitmap.width.toFloat(), h / bitmap.height.toFloat())
                val drawWidth = bitmap.width * scale
                val drawHeight = bitmap.height * scale
                val destination = RectF(
                    (w - drawWidth) / 2f,
                    (h - drawHeight) / 2f,
                    (w + drawWidth) / 2f,
                    (h + drawHeight) / 2f
                )
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.clearShadowLayer()
                canvas.drawBitmap(bitmap, null, destination, paint)
                return
            }

            val top = if (vivid) Color.rgb(153, 194, 218) else Color.rgb(166, 198, 224)
            val bottom = if (vivid) Color.rgb(180, 205, 224) else Color.rgb(213, 228, 242)
            paint.shader = android.graphics.LinearGradient(0f, 0f, w, h, top, bottom, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null

            val cx = w * .58f
            val cy = h * .55f
            val radius = min(w, h) * .76f
            paint.shader = RadialGradient(cx, cy, radius,
                intArrayOf(Color.argb(95, 255, 255, 255), Color.argb(0, 255, 255, 255)),
                null, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, radius, paint)
            paint.shader = null

            val colors = if (vivid) {
                intArrayOf(Color.rgb(0, 91, 209), Color.rgb(0, 142, 222), Color.rgb(0, 159, 149),
                    Color.rgb(83, 68, 191), Color.rgb(190, 47, 133), Color.rgb(232, 103, 63))
            } else {
                intArrayOf(Color.rgb(0, 87, 214), Color.rgb(0, 119, 237), Color.rgb(0, 73, 194),
                    Color.rgb(0, 145, 239), Color.rgb(0, 55, 161), Color.rgb(0, 105, 220))
            }

            val outer = android.graphics.Path().apply {
                moveTo(w * .10f, h * .78f)
                cubicTo(w * .06f, h * .57f, w * .22f, h * .26f, w * .48f, h * .15f)
                cubicTo(w * .69f, h * .06f, w * .91f, h * .18f, w * .92f, h * .39f)
                cubicTo(w * .94f, h * .57f, w * .76f, h * .69f, w * .60f, h * .77f)
                cubicTo(w * .47f, h * .84f, w * .39f, h * .99f, w * .23f, h * .94f)
                cubicTo(w * .15f, h * .91f, w * .11f, h * .85f, w * .10f, h * .78f)
                close()
            }
            paint.style = Paint.Style.FILL
            paint.shader = android.graphics.LinearGradient(w * .12f, h * .12f, w * .88f, h * .90f,
                colors[0], colors[1], Shader.TileMode.CLAMP)
            paint.setShadowLayer(25f, 0f, 17f, Color.argb(75, 0, 35, 110))
            canvas.drawPath(outer, paint)
            paint.clearShadowLayer()
            paint.shader = null

            val foldOne = android.graphics.Path().apply {
                moveTo(w * .10f, h * .78f)
                cubicTo(w * .30f, h * .71f, w * .42f, h * .44f, w * .57f, h * .29f)
                cubicTo(w * .73f, h * .13f, w * .89f, h * .25f, w * .91f, h * .43f)
                cubicTo(w * .93f, h * .59f, w * .73f, h * .69f, w * .58f, h * .76f)
                cubicTo(w * .43f, h * .84f, w * .29f, h * .92f, w * .10f, h * .78f)
                close()
            }
            paint.shader = android.graphics.LinearGradient(w * .20f, h * .25f, w * .82f, h * .72f,
                colors[2], colors[3], Shader.TileMode.CLAMP)
            canvas.drawPath(foldOne, paint)
            paint.shader = null

            val foldTwo = android.graphics.Path().apply {
                moveTo(w * .24f, h * .91f)
                cubicTo(w * .35f, h * .72f, w * .42f, h * .54f, w * .61f, h * .43f)
                cubicTo(w * .79f, h * .32f, w * .91f, h * .43f, w * .88f, h * .61f)
                cubicTo(w * .85f, h * .80f, w * .66f, h * .91f, w * .48f, h * .94f)
                cubicTo(w * .38f, h * .96f, w * .30f, h * .95f, w * .24f, h * .91f)
                close()
            }
            paint.shader = android.graphics.LinearGradient(w * .31f, h * .45f, w * .82f, h * .93f,
                colors[4], colors[5], Shader.TileMode.CLAMP)
            canvas.drawPath(foldTwo, paint)
            paint.shader = null

            val inner = android.graphics.Path().apply {
                moveTo(w * .17f, h * .72f)
                cubicTo(w * .34f, h * .62f, w * .45f, h * .39f, w * .62f, h * .28f)
                cubicTo(w * .75f, h * .20f, w * .84f, h * .28f, w * .86f, h * .39f)
                cubicTo(w * .73f, h * .35f, w * .61f, h * .48f, w * .52f, h * .61f)
                cubicTo(w * .40f, h * .76f, w * .29f, h * .81f, w * .17f, h * .72f)
                close()
            }
            paint.shader = android.graphics.LinearGradient(w * .20f, h * .25f, w * .78f, h * .70f,
                Color.argb(220, 0, 190, 255), colors[0], Shader.TileMode.CLAMP)
            canvas.drawPath(inner, paint)
            paint.shader = null

            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = min(w, h) * .008f
            paint.color = Color.argb(90, 255, 255, 255)
            val highlight = android.graphics.Path().apply {
                moveTo(w * .13f, h * .76f)
                cubicTo(w * .29f, h * .58f, w * .43f, h * .28f, w * .68f, h * .18f)
            }
            canvas.drawPath(highlight, paint)
            paint.strokeWidth = min(w, h) * .004f
            paint.color = Color.argb(55, 255, 255, 255)
            val highlightTwo = android.graphics.Path().apply {
                moveTo(w * .24f, h * .88f)
                cubicTo(w * .44f, h * .83f, w * .59f, h * .67f, w * .79f, h * .55f)
            }
            canvas.drawPath(highlightTwo, paint)
            paint.style = Paint.Style.FILL
        }
    }
}
