package com.zaid.hyperdroid

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.SeekBar
import android.media.AudioManager
import org.json.JSONArray
import android.widget.Toast
import android.text.Editable
import android.text.TextWatcher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val navy = Color.rgb(8, 18, 38)
    private val panel = Color.rgb(24, 38, 62)
    private val panelLight = Color.rgb(36, 54, 82)
    private val accent = Color.rgb(0, 120, 215)
    private val textColor = Color.WHITE
    private val muted = Color.rgb(195, 210, 230)
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("hyperdroid_settings", MODE_PRIVATE) }

    private var desktopRoot: FrameLayout? = null
    private var windowLayer: FrameLayout? = null
    private var desktopIconColumn: LinearLayout? = null
    private var quickPanel: View? = null
    private var startPanel: View? = null
    private var clockView: TextView? = null
    private var dateView: TextView? = null
    private var taskbarClock: TextView? = null
    private var currentScreen = "boot"
    private var touchStartY = 0f
    private val explorerPath = mutableListOf<String>()

    private val clockTick = object : Runnable {
        override fun run() {
            updateClocks()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        showBootScreen()
        handler.postDelayed({
            if (!isFinishing) showLockScreen()
        }, 5000L)
        handler.post(clockTick)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int = 18, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun gradientBackground(top: Int, bottom: Int, radiusDp: Int = 22): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(top, bottom)).apply {
            cornerRadius = dp(radiusDp).toFloat()
        }

    private fun label(
        value: String,
        size: Float = 15f,
        color: Int = textColor,
        bold: Boolean = false,
        gravityValue: Int = Gravity.START
    ): TextView = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        gravity = gravityValue
        if (bold) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        setPadding(dp(2), dp(2), dp(2), dp(2))
    }

    private fun iconKind(value: String): String = when {
        value.contains("كمبيوتر") || value.contains("Computer") -> "pc"
        value == "▣" || value.contains("تطبيقات") -> "apps"
        value.contains("ملف") || value.contains("Folder") || value == "📁" -> "folder"
        value.contains("Chrome") || value.contains("Edge") || value.contains("متصفح") || value == "🌐" -> "globe"
        value.contains("تطبيق") || value == "▦" -> "apps"
        value.contains("إعداد") || value == "⚙" -> "settings"
        value.contains("ملاحظ") || value == "📝" -> "note"
        value.contains("متجر") || value.contains("تثبيت") || value == "🛍" -> "store"
        value.contains("تنزيل") || value == "⬇️" -> "download"
        value.contains("صور") || value == "🖼️" -> "image"
        value.contains("موسيقى") || value == "🎵" -> "music"
        value.contains("فيديو") || value == "🎬" -> "video"
        value.contains("مستند") || value == "📄" -> "document"
        value.contains("بلوتوث") || value.contains("Bluetooth") || value == "ᛒ" -> "bluetooth"
        value.contains("إنترنت") || value.contains("Wi-Fi") || value == "⇅" -> "wifi"
        value.contains("حساب") || value == "👤" -> "user"
        value.contains("خصوص") || value.contains("Accessibility") || value == "🛡" -> "shield"
        else -> "apps"
    }

    private fun actionTile(
        title: String,
        subtitle: String? = null,
        icon: String? = null,
        action: () -> Unit
    ): LinearLayout {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = rounded(panelLight, 16, Color.argb(45, 210, 230, 255))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        if (icon != null) {
            item.addView(FluentIconView(this, iconKind(title), textColor, panelLight),
                LinearLayout.LayoutParams(dp(42), dp(42)))
        }
        val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        words.addView(label(title, 15f, textColor, true))
        if (subtitle != null) {
            words.addView(label(subtitle, 12f, muted))
        }
        item.addView(words, LinearLayout.LayoutParams(0, -2, 1f))
        item.addView(label("›", 25f, muted, false, Gravity.CENTER))
        return item
    }

    private fun addGap(parent: LinearLayout, height: Int = 10) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun makePage(title: String, subtitle: String? = null): Pair<LinearLayout, LinearLayout> {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(20))
            background = gradientBackground(Color.rgb(12, 26, 49), Color.rgb(20, 37, 65), 0)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val back = label("‹", 34f, textColor, false, Gravity.CENTER)
        back.background = rounded(Color.argb(55, 255, 255, 255), 14)
        header.addView(back, LinearLayout.LayoutParams(dp(48), dp(46)))
        back.setOnClickListener { navigateBack() }
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        titles.addView(label(title, 22f, textColor, true))
        if (subtitle != null) titles.addView(label(subtitle, 12f, muted))
        header.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        outer.addView(header)
        addGap(outer, 18)
        val content = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(body)
        outer.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        return Pair(outer, body)
    }

    private fun showBootScreen() {
        currentScreen = "boot"
        // Windows-style startup: black screen, centered Windows logo and rotating white dots.
        showImmersive(false)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        window.setBackgroundDrawableResource(android.R.color.black)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val logo = WindowsLogoView(this)
        root.addView(logo, FrameLayout.LayoutParams(dp(52), dp(52), Gravity.CENTER).apply {
            topMargin = -dp(150)
        })
        val spinner = BootSpinnerView(this)
        root.addView(spinner, FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER).apply {
            topMargin = dp(185)
        })
        setContentView(root)
    }

    private fun showImmersive(enabled: Boolean) {
        window.decorView.systemUiVisibility = if (enabled) {
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        } else {
            View.SYSTEM_UI_FLAG_VISIBLE
        }
    }

    private fun showLockScreen() {
        currentScreen = "lock"
        startPanel = null
        showImmersive(true)
        window.statusBarColor = navy
        window.navigationBarColor = navy

        val root = FrameLayout(this)
        root.addView(WallpaperView(this))
        root.addView(View(this).apply {
            setBackgroundColor(Color.argb(55, 0, 8, 23))
        }, FrameLayout.LayoutParams(-1, -1))

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(42), dp(70), dp(26), dp(20))
        }
        clockView = label("", 68f, textColor, false)
        dateView = label("", 21f, textColor, false)
        info.addView(clockView)
        info.addView(dateView)
        root.addView(info, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(12), dp(20), dp(28))
        }
        val arrow = label("⌃", 34f, textColor, true, Gravity.CENTER)
        arrow.background = rounded(Color.argb(70, 255, 255, 255), 40)
        bottom.addView(arrow, LinearLayout.LayoutParams(dp(58), dp(58)))
        bottom.addView(label("Tap or swipe up to sign in", 14f, textColor, false, Gravity.CENTER),
            LinearLayout.LayoutParams(-1, dp(40)))
        arrow.setOnClickListener { showSignInScreen() }
        bottom.setOnClickListener { showSignInScreen() }
        root.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    touchStartY = event.y
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (touchStartY - event.y > dp(35)) showSignInScreen()
                    true
                }
                else -> true
            }
        }
        setContentView(root)
        updateClocks()
    }

    private fun showSignInScreen() {
        currentScreen = "signin"
        showImmersive(true)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        val root = FrameLayout(this)
        root.addView(WallpaperView(this), FrameLayout.LayoutParams(-1,-1))
        root.addView(View(this).apply { setBackgroundColor(Color.argb(70,0,8,24)) }, FrameLayout.LayoutParams(-1,-1))

        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24),dp(20),dp(24),dp(20))
        }
        val avatar = label("●",44f,Color.WHITE,true,Gravity.CENTER).apply {
            background = rounded(Color.argb(145,80,100,125),60,Color.argb(150,255,255,255))
        }
        center.addView(avatar,LinearLayout.LayoutParams(dp(92),dp(92)).apply {
            gravity=Gravity.CENTER; bottomMargin=dp(14)
        })
        center.addView(label("HyperDroid User",22f,Color.WHITE,true,Gravity.CENTER),
            LinearLayout.LayoutParams(-1,dp(38)))
        val password = EditText(this).apply {
            hint="Password"
            textSize=14f
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(Color.WHITE)
            setHintTextColor(Color.argb(210,255,255,255))
            gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(14),0,dp(14),0)
            background=rounded(Color.argb(105,20,32,50),5,Color.argb(210,255,255,255))
            isSingleLine=true
            setOnEditorActionListener { _,_,_ -> showDesktop(); true }
        }
        center.addView(password,LinearLayout.LayoutParams(dp(260),dp(42)).apply {
            gravity=Gravity.CENTER; topMargin=dp(14)
        })
        val signIn=label("Sign in  →",14f,Color.WHITE,true,Gravity.CENTER).apply {
            background=rounded(Color.rgb(0,103,192),5)
            isClickable=true
            setOnClickListener { showDesktop() }
        }
        center.addView(signIn,LinearLayout.LayoutParams(dp(120),dp(38)).apply {
            gravity=Gravity.CENTER; topMargin=dp(10)
        })
        root.addView(center,FrameLayout.LayoutParams(-1,-1,Gravity.CENTER))
        val back=label("‹",28f,Color.WHITE,false,Gravity.CENTER).apply {
            isClickable=true; setOnClickListener { showLockScreen() }
        }
        root.addView(back,FrameLayout.LayoutParams(dp(52),dp(52),Gravity.BOTTOM or Gravity.START).apply {
            bottomMargin=dp(18); marginStart=dp(18)
        })
        root.addView(label("Network     Accessibility     Power",11f,Color.WHITE,false,Gravity.END or Gravity.CENTER_VERTICAL).apply {
            setPadding(0,0,dp(20),0)
        },FrameLayout.LayoutParams(-1,dp(48),Gravity.BOTTOM))
        setContentView(root)
    }

    private fun showDesktop() {
        currentScreen = "desktop"
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.BLACK

        val root = FrameLayout(this)
        desktopRoot = root
        startPanel = null
        quickPanel = null
        root.addView(WallpaperView(this), FrameLayout.LayoutParams(-1, -1))

        val icons = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            setPadding(dp(10), dp(12), dp(10), dp(8))
        }
        desktopIconColumn = icons
        addDesktopShortcut(icons, "▣", "هذا الكمبيوتر") { showExplorer() }
        addDesktopShortcut(icons, "▤", "المتجر") { openBrowser() }
        addDesktopShortcut(icons, "🌐", "Chrome") { launchAppByName("Chrome") }
        addDesktopShortcut(icons, "✳", "ChatGPT") { openBrowserUrl("https://chatgpt.com") }
        addDesktopShortcut(icons, "▶", "YouTube") { openBrowserUrl("https://youtube.com") }
        addDesktopShortcut(icons, "▦", "تطبيقات") { showApps() }
        loadSavedWebShortcuts().forEach { item ->
            addDesktopShortcut(icons, "🌐", item.first) { openBrowserUrl(item.second) }
        }
        root.addView(icons, FrameLayout.LayoutParams(dp(100), -2, Gravity.TOP or Gravity.START).apply {
            topMargin = dp(10)
            marginStart = dp(8)
        })

        val taskbar = FrameLayout(this).apply {
            background = rounded(Color.argb(238, 246, 247, 250), 0, Color.argb(125, 255, 255, 255))
            elevation = dp(22).toFloat()
        }
        val center = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        fun dockButton(symbol: String, size: Float, action: () -> Unit): View =
            FluentIconView(this, iconKind(symbol), Color.rgb(35, 43, 56), Color.TRANSPARENT).apply {
                isClickable = true
                isFocusable = true
                contentDescription = symbol
                setOnClickListener { action() }
            }
        center.addView(WindowsLogoView(this).apply {
            isClickable = true
            isFocusable = true
            contentDescription = "Start"
            setOnClickListener { toggleStartMenu() }
        }, LinearLayout.LayoutParams(dp(42), dp(44)))
        val search = TextView(this).apply {
            text = "⌕  Search"
            textSize = 13f
            setTextColor(Color.rgb(48, 55, 67))
            gravity = Gravity.CENTER
            background = rounded(Color.WHITE, 9, Color.rgb(220, 224, 231))
            isClickable = true
            isFocusable = true
            setOnClickListener { showSearch() }
        }
        center.addView(search, LinearLayout.LayoutParams(dp(108), dp(34)).apply {
            leftMargin = dp(4); rightMargin = dp(5)
        })
        center.addView(dockButton("▣", 21f) { showApps() }, LinearLayout.LayoutParams(dp(42), dp(44)))
        center.addView(dockButton("📁", 22f) { showExplorer() }, LinearLayout.LayoutParams(dp(42), dp(44)))
        center.addView(dockButton("🌐", 20f) { openBrowser() }, LinearLayout.LayoutParams(dp(42), dp(44)))
        center.addView(dockButton("⚙", 21f) { showSettings() }, LinearLayout.LayoutParams(dp(42), dp(44)))
        center.addView(dockButton("📝", 20f) { showNotesWindow() }, LinearLayout.LayoutParams(dp(42), dp(44)))
        taskbar.addView(center, FrameLayout.LayoutParams(-2, -1, Gravity.CENTER))

        val right = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(10), 0)
        }
        right.addView(dockButton("⌃  ◖  ◉", 14f) { toggleQuickSettings() },
            LinearLayout.LayoutParams(dp(72), dp(44)))
        val timeBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        taskbarClock = label("", 12f, Color.rgb(35, 43, 56), false, Gravity.CENTER)
        dateView = label("", 9f, Color.rgb(65, 73, 86), false, Gravity.CENTER)
        timeBox.addView(taskbarClock)
        timeBox.addView(dateView)
        right.addView(timeBox, LinearLayout.LayoutParams(dp(66), dp(48)))
        taskbar.addView(right, FrameLayout.LayoutParams(-2, -1, Gravity.END or Gravity.CENTER_VERTICAL))

        root.addView(taskbar, FrameLayout.LayoutParams(-1, dp(54), Gravity.BOTTOM))
        windowLayer = FrameLayout(this)
        root.addView(windowLayer, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        updateClocks()
    }

    private fun addDesktopShortcut(parent: LinearLayout, icon: String, name: String, action: () -> Unit) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(3), dp(4), dp(3), dp(4))
            isClickable = true
            isFocusable = true
            background = rounded(Color.argb(0, 255, 255, 255), 8)
            setOnClickListener { action() }
        }
        val glyph = FluentIconView(this, iconKind(name), Color.WHITE, Color.argb(38, 255, 255, 255))
        item.addView(glyph, LinearLayout.LayoutParams(dp(46), dp(44)).apply { gravity = Gravity.CENTER })
        item.addView(label(name, 10f, Color.WHITE, true, Gravity.CENTER),
            LinearLayout.LayoutParams(-1, dp(25)))
        parent.addView(item, LinearLayout.LayoutParams(-1, dp(76)))
    }

    private fun taskbarButton(value: String, size: Float, action: () -> Unit): TextView =
            label(value, size, Color.WHITE, true, Gravity.CENTER).apply {
                isClickable = true
                isFocusable = true
                background = rounded(Color.argb(0, 255, 255, 255), 10)
                setOnClickListener { action() }
            }
    
        private fun toggleStartMenu() {
        val root = desktopRoot ?: return
        if (startPanel != null) {
            root.removeView(startPanel)
            startPanel = null
            return
        }
        quickPanel?.let { root.removeView(it); quickPanel = null }

        val ink = Color.rgb(30, 35, 43)
        val secondary = Color.rgb(105, 113, 125)
        val panelView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(16))
            background = rounded(Color.argb(248, 246, 247, 250), 18, Color.rgb(218, 222, 230))
            elevation = dp(32).toFloat()
        }

        val search = EditText(this).apply {
            hint = "Search for apps, settings, and documents"
            textSize = 14f
            isSingleLine = true
            setTextColor(ink)
            setHintTextColor(Color.rgb(122, 130, 141))
            setPadding(dp(16), 0, dp(16), 0)
            background = rounded(Color.WHITE, 8, Color.rgb(215, 220, 228))
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            setCompoundDrawablesWithIntrinsicBounds(null, null, null, null)
            elevation = dp(1).toFloat()
            setOnEditorActionListener { _, _, _ ->
                showSearch(text.toString())
                true
            }
        }
        panelView.addView(search, LinearLayout.LayoutParams(-1, dp(44)))
        addGap(panelView, 18)

        val pinnedHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        pinnedHeader.addView(label("Pinned", 15f, ink, true),
            LinearLayout.LayoutParams(0, dp(30), 1f))
        val allApps = label("All apps  ›", 12f, Color.rgb(0, 103, 192), true, Gravity.CENTER)
        allApps.isClickable = true
        allApps.setOnClickListener { showApps() }
        pinnedHeader.addView(allApps, LinearLayout.LayoutParams(-2, dp(30)))
        panelView.addView(pinnedHeader)

        val grid = android.widget.GridLayout(this).apply {
            columnCount = 4
            rowCount = 3
            useDefaultMargins = false
        }
        addStartTile(grid, "▤", "Edge") { openBrowser() }
        addStartTile(grid, "📁", "الملفات") { showExplorer() }
        addStartTile(grid, "⚙", "الإعدادات") { showSettings() }
        addStartTile(grid, "▦", "التطبيقات") { showApps() }
        addStartTile(grid, "📝", "ملاحظات") { showNotesWindow() }
        addStartTile(grid, "🛍", "المتجر") { openBrowser() }
        addStartTile(grid, "🌐", "Chrome") { launchAppByName("Chrome") }
        addStartTile(grid, "✳", "ChatGPT") { openBrowserUrl("https://chatgpt.com") }
        addStartTile(grid, "▶", "YouTube") { openBrowserUrl("https://youtube.com") }
        addStartTile(grid, "🖼️", "الصور") { openWindowFilePicker("image/*") }
        addStartTile(grid, "⬇️", "التنزيلات") { openWindowFilePicker("*/*") }
        addStartTile(grid, "🎵", "الموسيقى") { openWindowFilePicker("audio/*") }
        panelView.addView(grid, LinearLayout.LayoutParams(-1, dp(270)))

        addGap(panelView, 10)
        val divider = View(this).apply { setBackgroundColor(Color.rgb(226, 229, 235)) }
        panelView.addView(divider, LinearLayout.LayoutParams(-1, dp(1)))
        addGap(panelView, 8)

        val recommendedHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        recommendedHeader.addView(label("Recommended", 15f, ink, true),
            LinearLayout.LayoutParams(0, dp(30), 1f))
        val more = label("More  ›", 11f, secondary, false, Gravity.CENTER)
        more.isClickable = true
        more.setOnClickListener { showApps() }
        recommendedHeader.addView(more, LinearLayout.LayoutParams(-2, dp(30)))
        panelView.addView(recommendedHeader)

        getLaunchableApps().take(4).forEach { info ->
            panelView.addView(appRow(info) { launchApp(info) })
        }

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = rounded(Color.rgb(235, 237, 241), 9)
        }
        val avatar = label("Z", 14f, Color.WHITE, true, Gravity.CENTER)
        avatar.background = rounded(Color.rgb(65, 115, 174), 40)
        footer.addView(avatar, LinearLayout.LayoutParams(dp(30), dp(30)))
        footer.addView(label("HyperDroid User", 12f, ink, true),
            LinearLayout.LayoutParams(0, dp(38), 1f).apply { leftMargin = dp(10) })
        footer.addView(taskbarButton("⏻", 19f) { showPowerMenu() },
            LinearLayout.LayoutParams(dp(38), dp(38)))
        panelView.addView(footer)

        val width = minOf(dp(620), resources.displayMetrics.widthPixels - dp(28))
        val height = minOf(dp(650), resources.displayMetrics.heightPixels - dp(76))
        root.addView(panelView, FrameLayout.LayoutParams(width, height,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(60) })
        panelView.alpha = 0f
        panelView.translationY = dp(16).toFloat()
        panelView.animate().alpha(1f).translationY(0f).setDuration(190L)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        startPanel = panelView
    }

    private fun addStartTile(parent: android.widget.GridLayout, icon: String, name: String, action: () -> Unit) {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(5), dp(2), dp(4))
            isClickable = true
            isFocusable = true
            background = rounded(Color.TRANSPARENT, 8)
            setOnClickListener { action() }
        }
        val iconBox = FluentIconView(this, iconKind(name), Color.rgb(35, 91, 151), Color.TRANSPARENT)
        tile.addView(iconBox, LinearLayout.LayoutParams(dp(42), dp(42)).apply {
            gravity = Gravity.CENTER
        })
        tile.addView(label(name, 10f, Color.rgb(38, 44, 53), false, Gravity.CENTER),
            LinearLayout.LayoutParams(-1, dp(25)))
        parent.addView(tile, android.widget.GridLayout.LayoutParams().apply {
            width = 0
            height = dp(90)
            columnSpec = android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f)
        })
    }

    private fun toggleQuickSettings() {
        val root = desktopRoot ?: return
        if (quickPanel != null) {
            root.removeView(quickPanel)
            quickPanel = null
            return
        }
        startPanel?.let { root.removeView(it); startPanel = null }

        val ink = Color.rgb(31, 37, 46)
        val mutedInk = Color.rgb(104, 113, 126)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(12))
            background = rounded(Color.argb(249, 247, 248, 251), 16, Color.rgb(218, 223, 231))
            elevation = dp(30).toFloat()
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(label("Quick settings", 15f, ink, true),
            LinearLayout.LayoutParams(0, dp(32), 1f))
        val settings = label("⚙", 19f, ink, false, Gravity.CENTER)
        settings.isClickable = true
        settings.setOnClickListener { showSettings() }
        header.addView(settings, LinearLayout.LayoutParams(dp(36), dp(32)))
        panel.addView(header)

        val grid = android.widget.GridLayout(this).apply { columnCount = 2 }
        addQuickTile(grid, "ᛒ", "Bluetooth") { openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS) }
        addQuickTile(grid, "⇅", "Wi-Fi") { openSystemSettings(Settings.ACTION_WIFI_SETTINGS) }
        addQuickTile(grid, "♧", "Accessibility") { openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
        addQuickTile(grid, "☾", "Night light") { openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS) }
        addQuickTile(grid, "⌁", "Focus") { openSystemSettings(Settings.ACTION_SETTINGS) }
        addQuickTile(grid, "▣", "Battery saver") { openSystemSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS) }
        panel.addView(grid, LinearLayout.LayoutParams(-1, dp(190)))
        addGap(panel, 8)

        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val volumeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        volumeRow.addView(FluentIconView(this, "apps", ink, Color.TRANSPARENT),
            LinearLayout.LayoutParams(dp(28), dp(30)))
        val seek = SeekBar(this).apply {
            max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            progress = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) audio.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0)
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        }
        volumeRow.addView(seek, LinearLayout.LayoutParams(0, dp(38), 1f))
        panel.addView(volumeRow)

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        footer.addView(label("Battery", 11f, mutedInk))
        footer.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(label(batteryPercentage().toString() + "%", 12f, ink, true))
        panel.addView(footer)

        val width = minOf(dp(360), resources.displayMetrics.widthPixels - dp(16))
        root.addView(panel, FrameLayout.LayoutParams(width, dp(310),
            Gravity.BOTTOM or Gravity.END).apply {
            marginEnd = dp(8)
            bottomMargin = dp(62)
        })
        panel.alpha = 0f
        panel.translationY = dp(12).toFloat()
        panel.animate().alpha(1f).translationY(0f).setDuration(170L)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        quickPanel = panel
    }

    private fun addQuickTile(parent: android.widget.GridLayout, icon: String, title: String, action: () -> Unit) {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(7), dp(5), dp(7))
            background = rounded(Color.WHITE, 9, Color.rgb(224, 228, 235))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        tile.addView(FluentIconView(this, iconKind(title), Color.rgb(0, 103, 192), Color.TRANSPARENT),
            LinearLayout.LayoutParams(dp(24), dp(24)))
        tile.addView(label(title, 10f, Color.rgb(39, 46, 57), true),
            LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(5) })
        parent.addView(tile, android.widget.GridLayout.LayoutParams().apply {
            width = 0
            height = dp(64)
            columnSpec = android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f)
            setMargins(dp(3), dp(3), dp(3), dp(3))
        })
    }

    private fun batteryPercentage(): Int {
            val battery = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = battery?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = battery?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
            return if (level >= 0 && scale > 0) level * 100 / scale else 100
        }
    
        private fun loadSavedWebShortcuts(): List<Pair<String, String>> {
            val array = try { JSONArray(prefs.getString("web_shortcuts", "[]")) } catch (_: Exception) { JSONArray() }
            return (0 until array.length()).mapNotNull { index ->
                try {
                    val item = array.getJSONObject(index)
                    item.optString("name").takeIf { it.isNotBlank() }?.let { it to item.optString("url") }
                } catch (_: Exception) { null }
            }
        }
    
        private fun openBrowserUrl(value: String) {
            try {
                val uri = android.net.Uri.parse(value.trim())
                if (uri.scheme != "https" && uri.scheme != "http") {
                    Toast.makeText(this, "استخدم رابطاً يبدأ بـ https:// أو http://", Toast.LENGTH_SHORT).show()
                    return
                }
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (_: Exception) {
                Toast.makeText(this, "تعذر فتح الرابط", Toast.LENGTH_SHORT).show()
            }
        }
    
        private fun launchAppByName(part: String) {
            val app = getLaunchableApps().firstOrNull {
                it.loadLabel(packageManager).toString().contains(part, true)
            }
            if (app != null) launchApp(app) else openBrowserUrl("https://www.google.com")
        }
    
        private fun createDesktopWindow(title: String, content: View, icon: String = "▣"): LinearLayout? {
            val layer = windowLayer ?: return null
            val width = minOf(dp(620), resources.displayMetrics.widthPixels - dp(28)).coerceAtLeast(dp(280))
            val height = minOf(dp(570), resources.displayMetrics.heightPixels - dp(100)).coerceAtLeast(dp(260))
            val shell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(Color.rgb(249, 250, 252), 13, Color.rgb(214, 219, 227))
                elevation = dp(24).toFloat()
                clipToOutline = true
            }
            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(4), dp(8), dp(4))
                background = rounded(Color.rgb(245, 246, 249), 12)
            }
            header.addView(label(icon, 17f, Color.WHITE, false, Gravity.CENTER), LinearLayout.LayoutParams(dp(30), dp(34)))
            val titleView = label(title, 13f, Color.rgb(45, 50, 59), false, Gravity.START)
            header.addView(titleView, LinearLayout.LayoutParams(0, dp(34), 1f))
            val minimize = taskbarButton("—", 18f) { shell.visibility = View.GONE }
            val maximize = taskbarButton("□", 17f) {
                val lp = shell.layoutParams as FrameLayout.LayoutParams
                if (shell.tag == "max") {
                    lp.width = width; lp.height = height; lp.gravity = Gravity.CENTER
                    shell.tag = "normal"
                } else {
                    lp.width = -1; lp.height = height + dp(38); lp.gravity = Gravity.CENTER
                    shell.tag = "max"
                }
                shell.layoutParams = lp
            }
            val close = taskbarButton("×", 22f) { layer.removeView(shell) }
            header.addView(minimize, LinearLayout.LayoutParams(dp(36), dp(34)))
            header.addView(maximize, LinearLayout.LayoutParams(dp(36), dp(34)))
            header.addView(close, LinearLayout.LayoutParams(dp(36), dp(34)))
            shell.addView(header, LinearLayout.LayoutParams(-1, dp(42)))
            val body = FrameLayout(this).apply { setPadding(0, 0, 0, 0) }
            body.addView(content, FrameLayout.LayoutParams(-1, -1))
            shell.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
            var downX = 0f
            var downY = 0f
            var baseX = 0f
            var baseY = 0f
            titleView.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX; downY = event.rawY
                        baseX = shell.translationX; baseY = shell.translationY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        shell.translationX = baseX + event.rawX - downX
                        shell.translationY = baseY + event.rawY - downY
                        true
                    }
                    MotionEvent.ACTION_UP -> true
                    else -> false
                }
            }
            layer.addView(shell, FrameLayout.LayoutParams(width, height, Gravity.CENTER))
            shell.tag = "normal"
            shell.alpha = 0f
            shell.scaleX = 0.97f
            shell.scaleY = 0.97f
            shell.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180L)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
            header.setOnClickListener { shell.bringToFront() }
            return shell
        }
    
        private fun windowContent(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
    
        private fun showNotesWindow() {
            val body = windowContent()
            val note = EditText(this).apply {
                hint = "اكتب ملاحظاتك هنا..."
                setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY)
                gravity = Gravity.TOP
                minLines = 8
                background = rounded(Color.rgb(43, 46, 52), 10)
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setText(prefs.getString("notes", ""))
            }
            note.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    prefs.edit().putString("notes", s?.toString().orEmpty()).apply()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
            body.addView(note, LinearLayout.LayoutParams(-1, -1))
            createDesktopWindow("المفكرة", body, "📝")
        }
    
        private fun showInstallerWindow() {
            val body = windowContent()
            body.addView(label("اسم التطبيق", 14f, Color.WHITE, true))
            val name = EditText(this).apply {
                hint = "مثال: تطبيق الويب"
                setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY)
                background = rounded(Color.rgb(46, 50, 56), 9)
                setPadding(dp(12), 0, dp(12), 0)
            }
            body.addView(name, LinearLayout.LayoutParams(-1, dp(48)))
            addGap(body, 10)
            body.addView(label("أدخل عنوان URL", 14f, Color.WHITE, true))
            val url = EditText(this).apply {
                hint = "https://www.example.com"
                inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI
                setSingleLine(true)
                setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY)
                background = rounded(Color.rgb(46, 50, 56), 9)
                setPadding(dp(12), 0, dp(12), 0)
            }
            body.addView(url, LinearLayout.LayoutParams(-1, dp(48)))
            val shortcut = android.widget.CheckBox(this).apply {
                text = "إنشاء اختصار على سطح المكتب"
                setTextColor(Color.WHITE)
                isChecked = true
            }
            body.addView(shortcut)
            addGap(body, 14)
            val install = label("تثبيت", 15f, Color.WHITE, true, Gravity.CENTER)
            install.background = rounded(Color.rgb(0, 145, 230), 9)
            body.addView(install, LinearLayout.LayoutParams(dp(120), dp(44)))
            install.setOnClickListener {
                val appName = name.text.toString().trim()
                val address = url.text.toString().trim()
                if (appName.isBlank() || !(address.startsWith("https://") || address.startsWith("http://"))) {
                    Toast.makeText(this, "أدخل اسم التطبيق ورابطاً صحيحاً", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (shortcut.isChecked) {
                    val values = JSONArray(prefs.getString("web_shortcuts", "[]"))
                    values.put(org.json.JSONObject().put("name", appName).put("url", address))
                    prefs.edit().putString("web_shortcuts", values.toString()).apply()
                    desktopIconColumn?.let { column ->
                        addDesktopShortcut(column, "🌐", appName) { openBrowserUrl(address) }
                    }
                }
                Toast.makeText(this, "تمت إضافة اختصار الويب داخل HyperDroid", Toast.LENGTH_LONG).show()
                openBrowserUrl(address)
            }
            createDesktopWindow("إضافة تطبيق", body, "🛍️")
        }
    
        private fun openWindowFilePicker(type: String) {
            try {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    this.type = type
                }
                startActivity(pick)
            } catch (_: Exception) {
                Toast.makeText(this, "منتقي ملفات Android غير متاح", Toast.LENGTH_SHORT).show()
            }
        }
    
        private fun showExplorerWindow() {
        val ink = Color.rgb(32, 39, 50)
        val mutedInk = Color.rgb(105, 114, 128)
        val line = Color.rgb(225, 229, 235)
        val surface = Color.WHITE
        val canvasColor = Color.rgb(247, 248, 250)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(canvasColor)
        }
        val sidebarScroll = ScrollView(this).apply {
            isFillViewport = true
            background = rounded(Color.rgb(241, 243, 246), 0)
        }
        val sidebar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(9), dp(14), dp(8), dp(14))
        }
        sidebar.addView(label("Home", 15f, ink, true).apply {
            setPadding(dp(12), dp(13), dp(8), dp(13))
            background = rounded(Color.rgb(224, 235, 249), 9)
        })
        sidebar.addView(label("Quick access", 11f, mutedInk, true).apply {
            setPadding(dp(12), dp(18), dp(8), dp(7))
        })

        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(14))
            setBackgroundColor(canvasColor)
        }
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        heading.addView(label("Home", 21f, ink, true), LinearLayout.LayoutParams(0, dp(38), 1f))
        val openFolder = label("Open folder", 11f, Color.WHITE, true, Gravity.CENTER).apply {
            background = rounded(Color.rgb(0, 103, 192), 8)
            setPadding(dp(12), 0, dp(12), 0)
            isClickable = true
            setOnClickListener { openFolderTree() }
        }
        heading.addView(openFolder, LinearLayout.LayoutParams(-2, dp(34)))
        main.addView(heading)
        addGap(main, 10)

        val search = EditText(this).apply {
            hint = "Search folders and locations"
            textSize = 13f
            setTextColor(ink)
            setHintTextColor(mutedInk)
            isSingleLine = true
            setPadding(dp(14), 0, dp(14), 0)
            background = rounded(surface, 9, line)
        }
        main.addView(search, LinearLayout.LayoutParams(-1, dp(42)))
        addGap(main, 14)

        val quickTitle = label("Quick access", 16f, ink, true)
        main.addView(quickTitle)
        addGap(main, 8)

        val locations = listOf(
            Triple("Desktop", "folder", "*/*"),
            Triple("Downloads", "download", "*/*"),
            Triple("Documents", "document", "application/*"),
            Triple("Pictures", "image", "image/*"),
            Triple("Music", "music", "audio/*"),
            Triple("Videos", "video", "video/*")
        )
        val grid = android.widget.GridLayout(this).apply {
            columnCount = 2
            useDefaultMargins = false
        }
        val locationTiles = mutableListOf<Pair<String, View>>()
        locations.forEach { (name, kind, mime) ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(9), dp(8), dp(9))
                background = rounded(surface, 10, line)
                isClickable = true
                isFocusable = true
                setOnClickListener { openWindowFilePicker(mime) }
            }
            tile.addView(FluentIconView(this, kind, Color.rgb(35, 112, 190), Color.TRANSPARENT),
                LinearLayout.LayoutParams(dp(36), dp(36)))
            val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            words.addView(label(name, 12f, ink, true))
            words.addView(label("Browse with Android", 9f, mutedInk))
            tile.addView(words, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(8) })
            grid.addView(tile, android.widget.GridLayout.LayoutParams().apply {
                width = 0
                height = dp(66)
                columnSpec = android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            })
            locationTiles.add(name to tile)
        }
        main.addView(grid, LinearLayout.LayoutParams(-1, -2))
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s?.toString().orEmpty()
                locationTiles.forEach { (name, tile) ->
                    tile.visibility = if (name.contains(query, true)) View.VISIBLE else View.GONE
                }
                quickTitle.text = if (query.isBlank()) "Quick access" else "Search results"
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        addGap(main, 18)
        main.addView(label("Devices and drives", 16f, ink, true))
        addGap(main, 8)
        val drive = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = rounded(surface, 10, line)
            isClickable = true
            isFocusable = true
            setOnClickListener { openFolderTree() }
        }
        drive.addView(FluentIconView(this, "pc", Color.rgb(42, 102, 170), Color.TRANSPARENT),
            LinearLayout.LayoutParams(dp(40), dp(40)))
        val driveWords = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        driveWords.addView(label("Internal storage", 13f, ink, true))
        driveWords.addView(label("Choose a folder and grant access securely", 10f, mutedInk))
        drive.addView(driveWords, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(10) })
        drive.addView(label("›", 22f, mutedInk))
        main.addView(drive)

        sidebarScroll.addView(sidebar)
        root.addView(sidebarScroll, LinearLayout.LayoutParams(dp(142), -1))
        val contentScroll = ScrollView(this).apply { addView(main) }
        root.addView(contentScroll, LinearLayout.LayoutParams(0, -1, 1f))
        createDesktopWindow("File Explorer", root, "📁")
    }


    private fun showExplorerDirectory(documentId: String? = null) {
        val raw = prefs.getString("explorer_tree_uri", null)
        if (raw.isNullOrBlank()) { openFolderTree(); return }
        val tree = android.net.Uri.parse(raw)
        val rootId = android.provider.DocumentsContract.getTreeDocumentId(tree)
        if (documentId != null) explorerPath.add(documentId)
        val currentId = explorerPath.lastOrNull() ?: rootId
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundColor(Color.rgb(247,248,250))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(label("‹",26f,Color.DKGRAY,true,Gravity.CENTER).apply {
            setOnClickListener { if (explorerPath.isNotEmpty()) { explorerPath.removeAt(explorerPath.lastIndex); showExplorerDirectory() } else showExplorerWindow() }
        }, LinearLayout.LayoutParams(dp(42),dp(40)))
        header.addView(label("This device",19f,Color.rgb(32,39,50),true), LinearLayout.LayoutParams(0,dp(40),1f))
        header.addView(label("↻",22f,Color.DKGRAY,true,Gravity.CENTER).apply { setOnClickListener { showExplorerDirectory() } },
            LinearLayout.LayoutParams(dp(40),dp(40)))
        page.addView(header)
        addGap(page,8)
        page.addView(label("Storage  ›  " + (explorerPath.size + 1),11f,Color.GRAY))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(list) }
        page.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        try {
            val uri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree,currentId)
            val cols = arrayOf(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE,
                android.provider.DocumentsContract.Document.COLUMN_SIZE)
            var count = 0
            contentResolver.query(uri,cols,null,null,android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME+" ASC")?.use { c ->
                val ci=c.getColumnIndexOrThrow(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val cn=c.getColumnIndexOrThrow(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val cm=c.getColumnIndexOrThrow(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
                val cs=c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_SIZE)
                while(c.moveToNext()) {
                    val id=c.getString(ci); val name=c.getString(cn) ?: "Untitled"; val mime=c.getString(cm) ?: "*/*"
                    val folder=mime==android.provider.DocumentsContract.Document.MIME_TYPE_DIR
                    val size=if(cs>=0 && !c.isNull(cs)) c.getLong(cs) else 0L
                    val row=LinearLayout(this).apply {
                        orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL
                        setPadding(dp(10),dp(9),dp(10),dp(9)); background=rounded(Color.WHITE,9,Color.rgb(229,233,239))
                        isClickable=true; isFocusable=true
                    }
                    row.addView(FluentIconView(this,if(folder) "folder" else "document",Color.rgb(42,112,185),Color.TRANSPARENT),
                        LinearLayout.LayoutParams(dp(38),dp(38)))
                    val words=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(9),0,0,0) }
                    words.addView(label(name,13f,Color.rgb(32,39,50),true))
                    words.addView(label(if(folder) "Folder" else if(size>0) (size/1024).toString()+" KB" else mime,10f,Color.GRAY))
                    row.addView(words,LinearLayout.LayoutParams(0,-2,1f))
                    row.addView(label(if(folder) "›" else "",20f,Color.GRAY))
                    row.setOnClickListener {
                        if(folder) showExplorerDirectory(id) else try {
                            val file=android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,id)
                            startActivity(Intent(Intent.ACTION_VIEW).apply { setDataAndType(file,mime); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) })
                        } catch(_:Exception) { Toast.makeText(this,"ماكو تطبيق يفتح هذا الملف",Toast.LENGTH_SHORT).show() }
                    }
                    list.addView(row,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(6) })
                    count++
                }
            }
            if(count==0) list.addView(label("هذا المجلد فارغ",14f,Color.GRAY,false,Gravity.CENTER).apply { setPadding(0,dp(32),0,dp(32)) })
        } catch(_: SecurityException) {
            list.addView(label("انتهت صلاحية الوصول. اختار المجلد مرة ثانية.",13f,Color.DKGRAY))
            list.addView(actionTile("اختيار مجلد","منح صلاحية الوصول","📁") { explorerPath.clear(); openFolderTree() })
        } catch(_: Exception) { list.addView(label("تعذر قراءة محتويات هذا المجلد",13f,Color.DKGRAY)) }
        createDesktopWindow("File Explorer",page,"📁")
    }

    private fun openFolderTree() {
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(intent, 72)
        } catch (_: Exception) {
            Toast.makeText(this, "Folder access is unavailable on this Android version", Toast.LENGTH_SHORT).show()
        }
    }
    private fun mimeForExplorer(name: String): String = when (name) {
        "Pictures" -> "image/*"
        "Music" -> "audio/*"
        "Videos" -> "video/*"
        "Documents" -> "application/*"
        else -> "*/*"
    }

    private fun showModeSettingsWindow() {
            val body = windowContent()
            body.addView(actionTile("الوضع الأول: تطبيق عادي", "تشغيل HyperDroid كتطبيق Android", "▢") {
                prefs.edit().putString("mode", "normal").apply()
                Toast.makeText(this, "تم حفظ وضع التطبيق العادي", Toast.LENGTH_SHORT).show()
            })
            addGap(body, 8)
            body.addView(actionTile("الوضع الثاني: سطح المكتب", "اختيار HyperDroid كمشغّل Home", "⊞") {
                requestHomeRole()
            })
            addGap(body, 8)
            body.addView(actionTile("العودة إلى مشغّل Android", "اختيار المشغّل الأصلي من إعدادات النظام", "↩") {
                openHomeSettings()
            })
            createDesktopWindow("النظام", body, "⚙")
        }
    
    private fun showSettingsWindow() {
        val outer=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL
            setBackgroundColor(Color.rgb(247,248,250))
        }
        val sideScroll=ScrollView(this).apply { background=rounded(Color.rgb(242,244,247),0) }
        val side=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(7),dp(10),dp(7),dp(10))
        }
        val content=ScrollView(this).apply { setBackgroundColor(Color.rgb(247,248,250)) }
        val details=windowContent().apply { setPadding(dp(18),dp(16),dp(18),dp(16)) }
        content.addView(details)
        val profile=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL
            gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(6),dp(7),dp(4),dp(10))
        }
        profile.addView(label("●",22f,Color.rgb(0,103,192),true,Gravity.CENTER),LinearLayout.LayoutParams(dp(34),dp(36)))
        val profileText=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        profileText.addView(label("HyperDroid User",10f,Color.rgb(38,43,52),true))
        profileText.addView(label("Local account",9f,Color.rgb(105,112,123)))
        profile.addView(profileText)
        side.addView(profile)

        val categories=listOf(
            "System" to "▣","Bluetooth & devices" to "ᛒ","Network & internet" to "⇅",
            "Personalization" to "🎨","Apps" to "▦","Accounts" to "●",
            "Time & language" to "◷","Accessibility" to "♧",
            "Privacy & security" to "▤","Windows Update" to "↻"
        )
        val categoryViews=mutableListOf<TextView>()
        categories.forEachIndexed { index,pair ->
            val tile=label(pair.second+"  "+pair.first,10f,Color.rgb(43,49,59),false,Gravity.CENTER_VERTICAL)
            tile.setPadding(dp(7),dp(4),dp(3),dp(4))
            tile.background=rounded(if(index==0) Color.rgb(226,235,247) else Color.TRANSPARENT,6)
            tile.setOnClickListener {
                categoryViews.forEachIndexed { i,v ->
                    v.background=rounded(if(i==index) Color.rgb(226,235,247) else Color.TRANSPARENT,6)
                }
                details.removeAllViews()
                details.addView(label(pair.first,24f,Color.rgb(31,37,46),true))
                addGap(details,14)
                when(index) {
                    0 -> {
                        details.addView(label("Device specifications",15f,Color.rgb(38,44,54),true))
                        details.addView(label("HyperDroid  •  Android "+Build.VERSION.RELEASE+"\n"+Build.MANUFACTURER+" "+Build.MODEL,12f,Color.rgb(90,98,110)))
                        listOf("Display","Sound","Storage","Default launcher","Multitasking").forEach { item ->
                            addGap(details,8)
                            details.addView(actionTile(item,"Manage "+item.lowercase(),"▣") {
                                when(item) {
                                    "Display" -> openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS)
                                    "Sound" -> openSystemSettings(Settings.ACTION_SOUND_SETTINGS)
                                    "Storage" -> openSystemSettings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                                    "Default launcher" -> showModeSettingsWindow()
                                    else -> Toast.makeText(this,"Multitasking is available in HyperDroid",Toast.LENGTH_SHORT).show()
                                }
                            })
                        }
                    }
                    1 -> details.addView(actionTile("Bluetooth","Manage wireless devices","ᛒ") { openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS) })
                    2 -> details.addView(actionTile("Wi-Fi","Manage wireless networks","⇅") { openSystemSettings(Settings.ACTION_WIFI_SETTINGS) })
                    3 -> {
                        details.addView(actionTile("Windows 11 blue","Desktop background","🌊") { prefs.edit().putString("wallpaper","blue").apply(); showDesktop() })
                        addGap(details,8)
                        details.addView(actionTile("Midnight","Dark desktop background","🌙") { prefs.edit().putString("wallpaper","midnight").apply(); showDesktop() })
                    }
                    4 -> details.addView(actionTile("Installed apps","View apps on this device","▦") { showApps() })
                    5 -> details.addView(actionTile("Device account","Android account settings","●") { openSystemSettings(Settings.ACTION_SYNC_SETTINGS) })
                    6 -> details.addView(actionTile("Date & time","Regional settings","◷") { openSystemSettings(Settings.ACTION_DATE_SETTINGS) })
                    7 -> details.addView(actionTile("Accessibility","Accessibility controls","♧") { openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) })
                    8 -> details.addView(actionTile("Privacy","App permissions","▤") { openSystemSettings(Settings.ACTION_PRIVACY_SETTINGS) })
                    9 -> details.addView(actionTile("Android updates","System update settings","↻") { openSystemSettings(Settings.ACTION_SETTINGS) })
                }
            }
            categoryViews.add(tile)
            side.addView(tile,LinearLayout.LayoutParams(-1,dp(38)))
        }
        sideScroll.addView(side)
        outer.addView(sideScroll,LinearLayout.LayoutParams(dp(166),-1))
        outer.addView(content,LinearLayout.LayoutParams(0,-1,1f))
        side.getChildAt(1).performClick()
        createDesktopWindow("Settings",outer,"⚙")
    }

        private fun showSearch(initial: String = "") {
        val (page, body) = makePage("Search", "Find apps installed on this device")
        val field = EditText(this).apply {
            hint = "Type an app name"
            setText(initial)
            setTextColor(textColor)
            setHintTextColor(muted)
            isSingleLine = true
            background = rounded(panelLight, 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        body.addView(field, LinearLayout.LayoutParams(-1, dp(52)))
        addGap(body, 14)
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(results)
        fun refresh(query: String) {
            results.removeAllViews()
            val apps = getLaunchableApps().filter {
                it.loadLabel(packageManager).toString().contains(query, ignoreCase = true)
            }.take(30)
            apps.forEach { info ->
                results.addView(appRow(info) { launchApp(info) })
                addGap(results, 6)
            }
            if (apps.isEmpty()) results.addView(label("No matching apps", 14f, muted))
        }
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                refresh(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        refresh(initial)
        currentScreen = "search"
        showImmersive(false)
        setContentView(page)
        field.requestFocus()
        if (initial.isNotBlank()) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun showApps() {
        currentScreen = "apps"
        showImmersive(false)
        val (page, body) = makePage("All apps", "Applications installed on Android")
        val search = EditText(this).apply {
            hint = "Filter applications"
            setTextColor(textColor)
            setHintTextColor(muted)
            isSingleLine = true
            background = rounded(panelLight, 14)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        body.addView(search, LinearLayout.LayoutParams(-1, dp(50)))
        addGap(body, 12)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(list)
        fun populate(query: String) {
            list.removeAllViews()
            val apps = getLaunchableApps().filter {
                it.loadLabel(packageManager).toString().contains(query, ignoreCase = true)
            }
            apps.forEach { info ->
                list.addView(appRow(info) { launchApp(info) })
                addGap(list, 6)
            }
            if (apps.isEmpty()) list.addView(label("No apps found", 14f, muted))
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                populate(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        populate("")
        setContentView(page)
    }

    private fun appRow(info: ResolveInfo, action: () -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = rounded(Color.WHITE, 11, Color.rgb(229, 232, 238))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        val iconView = ImageView(this)
        try { iconView.setImageDrawable(info.loadIcon(packageManager)) } catch (_: Exception) {}
        row.addView(iconView, LinearLayout.LayoutParams(dp(34), dp(34)))
        val appName = info.loadLabel(packageManager).toString()
        row.addView(label(appName, 13f, Color.rgb(39, 46, 58), true), LinearLayout.LayoutParams(0, -2, 1f).apply {
            leftMargin = dp(12)
        })
        row.addView(label("›", 20f, Color.rgb(110, 119, 132), false, Gravity.CENTER))
        return row
    }

    private fun getLaunchableApps(): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()) }
    }

    private fun launchApp(info: ResolveInfo) {
        val launch = packageManager.getLaunchIntentForPackage(info.activityInfo.packageName)
        try {
            if (launch != null) startActivity(launch)
            else Toast.makeText(this, "This app cannot be opened from HyperDroid", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Unable to open this application", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showExplorer() {
            if (windowLayer != null) {
                showExplorerWindow()
            } else {
                currentScreen = "explorer"
                val (page, body) = makePage("مستكشف الملفات", "تصفح ملفات Android")
                body.addView(actionTile("وحدة التخزين الداخلية", "فتح الملفات والمجلدات", "📁") { openFilePicker() })
                addGap(body)
                body.addView(actionTile("الصور", "اختيار الصور", "🖼️") { openContentPicker("image/*") })
                addGap(body)
                body.addView(actionTile("الصوت", "اختيار ملفات الصوت", "♫") { openContentPicker("audio/*") })
                addGap(body)
                body.addView(actionTile("التنزيلات", "اختيار الملفات المنزلة", "⬇️") { openFilePicker() })
                setContentView(page)
            }
        }

        private fun openFilePicker() = openContentPicker("*/*")

    private fun openContentPicker(type: String) {
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                this.type = type
            }
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "The Android file picker is unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openBrowser() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com")))
        } catch (_: Exception) {
            Toast.makeText(this, "No browser is installed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showSettings() {
            if (windowLayer != null) {
                showSettingsWindow()
            } else {
                currentScreen = "settings"
                val (page, body) = makePage("الإعدادات", "إدارة HyperDroid")
                body.addView(actionTile("النظام والمشغّل", "اختيار وضع التطبيق أو سطح المكتب", "▣") { showModeSettings() })
                addGap(body)
                body.addView(actionTile("التخصيص والخلفية", "اختيار مظهر سطح المكتب", "🎨") { showPersonalization() })
                addGap(body)
                body.addView(actionTile("إعدادات Android", "الشبكة والصوت والعرض", "⚙") { openSystemSettings(Settings.ACTION_SETTINGS) })
                setContentView(page)
            }
        }

        private fun showModeSettings() {
        currentScreen = "mode"
        showImmersive(false)
        val (page, body) = makePage("Mode and launcher", "Android remains installed and keeps its data")
        body.addView(actionTile("Mode 1 · Normal app", "Open HyperDroid like any other Android app", "▢") {
            prefs.edit().putString("mode", "normal").apply()
            Toast.makeText(this, "Normal app mode saved", Toast.LENGTH_SHORT).show()
            openHomeSettings()
        })
        addGap(body, 10)
        body.addView(actionTile("Mode 2 · Desktop launcher", "Use HyperDroid when you press the Android Home button", "⊞") {
            requestHomeRole()
        })
        addGap(body, 10)
        body.addView(actionTile("Return to Android launcher", "Open Android Home settings and choose your original launcher", "↩") {
            prefs.edit().putString("mode", "normal").apply()
            openHomeSettings()
        })
        addGap(body, 18)
        body.addView(label("Important", 16f, textColor, true))
        body.addView(label("The Home launcher choice is controlled by Android. Choosing another launcher returns the Home button to that launcher. HyperDroid does not remove Android or change system partitions.",
            12f, muted))
        setContentView(page)
    }

    private fun showPersonalization() {
        currentScreen = "personalization"
        val (page, body) = makePage("Personalization", "Desktop colors and appearance")
        body.addView(actionTile("Ocean blue wallpaper", "Set the default HyperDroid blue desktop", "🌊") {
            prefs.edit().putString("wallpaper", "blue").apply()
            Toast.makeText(this, "Blue wallpaper selected", Toast.LENGTH_SHORT).show()
            showDesktop()
        })
        addGap(body, 8)
        body.addView(actionTile("Midnight wallpaper", "Use a darker desktop shade", "🌙") {
            prefs.edit().putString("wallpaper", "midnight").apply()
            Toast.makeText(this, "Midnight appearance selected", Toast.LENGTH_SHORT).show()
            showDesktop()
        })
        addGap(body, 18)
        body.addView(label("More appearance controls will be added in later builds.", 12f, muted))
        setContentView(page)
    }

    private fun showQuickSettings() {
            if (desktopRoot != null) toggleQuickSettings() else {
                val (page, body) = makePage("الإعدادات السريعة", "تحكم بإعدادات الجهاز")
                body.addView(actionTile("Wi-Fi", "إدارة الشبكات", "◖") { openSystemSettings(Settings.ACTION_WIFI_SETTINGS) })
                addGap(body)
                body.addView(actionTile("Bluetooth", "الأجهزة اللاسلكية", "ᛒ") { openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS) })
                addGap(body)
                body.addView(actionTile("الصوت", "مستوى الصوت", "♫") { openSystemSettings(Settings.ACTION_SOUND_SETTINGS) })
                setContentView(page)
            }
        }

        private fun showAbout() {
        currentScreen = "about"
        val (page, body) = makePage("About HyperDroid", "Windows-inspired desktop experience for Android")
        body.addView(label("HyperDroid", 28f, textColor, true))
        body.addView(label("Version 0.5.4", 14f, muted))
        addGap(body, 20)
        body.addView(label("What this app does", 16f, textColor, true))
        body.addView(label("• Provides a desktop-style home screen, Start menu, taskbar, app list, search, settings shortcuts and a Windows-inspired lock preview.\n• Can be used as a regular app or selected as the Android Home launcher.\n• Uses Android to open installed applications and protected files.",
            13f, muted))
        addGap(body, 18)
        body.addView(label("What it does not do", 16f, textColor, true))
        body.addView(label("• It does not replace Android, install Windows, or run Windows PC programs by itself.\n• The lock screen is an in-app visual screen. Android's real secure lock screen remains unchanged and protects your device.\n• Some appearance and system actions depend on the Android version and device manufacturer.",
            13f, muted))
        addGap(body, 20)
        body.addView(actionTile("Open project on GitHub", "View the HyperDroid source repository", "⌘") {
            try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/allamizaid4-png/Windows-11"))) } catch (_: Exception) {}
        })
        setContentView(page)
    }

    private fun showPowerMenu() {
        val items = arrayOf("Lock HyperDroid", "Android settings", "Return to Android Home settings", "Close HyperDroid")
        AlertDialog.Builder(this)
            .setTitle("Power")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showLockScreen()
                    1 -> openSystemSettings(Settings.ACTION_SETTINGS)
                    2 -> openHomeSettings()
                    3 -> finish()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun toggleStartMenuFromSettings() {
        showDesktop()
        handler.postDelayed({ toggleStartMenu() }, 120L)
    }

    private fun requestHomeRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val manager = getSystemService(RoleManager::class.java)
            if (manager != null && manager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                if (manager.isRoleHeld(RoleManager.ROLE_HOME)) {
                    prefs.edit().putString("mode", "system").apply()
                    showDesktop()
                    return
                }
                @Suppress("DEPRECATION")
                startActivityForResult(manager.createRequestRoleIntent(RoleManager.ROLE_HOME), 41)
                return
            }
        }
        openHomeSettings()
    }

    @Deprecated("Required for compatibility with Android Home role selection")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41) {
            val manager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                getSystemService(RoleManager::class.java) else null
            if (manager?.isRoleHeld(RoleManager.ROLE_HOME) == true) {
                prefs.edit().putString("mode", "system").apply()
                Toast.makeText(this, "HyperDroid is now your Home launcher", Toast.LENGTH_LONG).show()
                showDesktop()
            } else {
                Toast.makeText(this, "Home launcher was not changed", Toast.LENGTH_SHORT).show()
            }
        } else if (requestCode == 72 && resultCode == RESULT_OK) {
            val treeUri = data?.data
            if (treeUri != null) {
                try {
                    val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    contentResolver.takePersistableUriPermission(treeUri, flags)
                    prefs.edit().putString("explorer_tree_uri", treeUri.toString()).apply()
                    explorerPath.clear()
                    Toast.makeText(this, "تم ربط المجلد", Toast.LENGTH_SHORT).show()
                    showExplorerDirectory()
                } catch (_: Exception) {
                    Toast.makeText(this, "Folder selected, but persistent access was not granted.", Toast.LENGTH_LONG).show()
                }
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

    private fun openSystemSettings(action: String) {
        try {
            startActivity(Intent(action))
        } catch (_: Exception) {
            try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) {
                Toast.makeText(this, "Android settings could not be opened", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateClocks() {
        val now = Date()
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        val fullDate = SimpleDateFormat("d/M/yyyy", Locale.getDefault()).format(now)
        clockView?.text = time
        dateView?.text = fullDate
        taskbarClock?.text = time
    }

    private fun navigateBack() {
        when (currentScreen) {
            "lock" -> {
                if (prefs.getString("mode", "normal") == "normal") finish() else showDesktop()
            }
            "signin" -> showLockScreen()
            "desktop" -> {
                if (prefs.getString("mode", "normal") == "normal") finish()
            }
            else -> showDesktop()
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        navigateBack()
    }

    override fun onResume() {
        super.onResume()
        updateClocks()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private inner class BootSpinnerView(context: Context) : View(context) {
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val tick = object : Runnable {
            override fun run() {
                if (currentScreen != "boot" || isFinishing) return
                invalidate()
                postDelayed(this, 45L)
            }
        }
        init { post(tick) }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = dp(13).toFloat()
            val dotRadius = dp(2).toFloat()
            val phase = (android.os.SystemClock.uptimeMillis() / 90L) % 8L
            for (i in 0 until 8) {
                val angle = Math.PI * 2.0 * i / 8.0 - Math.PI / 2.0
                val x = cx + kotlin.math.cos(angle).toFloat() * radius
                val y = cy + kotlin.math.sin(angle).toFloat() * radius
                val age = (i - phase.toInt() + 8) % 8
                dotPaint.alpha = 55 + (7 - age) * 28
                canvas.drawCircle(x, y, dotRadius, dotPaint)
            }
        }
    }

    private inner class WindowsLogoView(context: Context) : View(context) {
        private val panePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val side = minOf(width, height).toFloat()
            if (side <= 0f) return
            val left = (width - side) / 2f
            val top = (height - side) / 2f
            val gap = side * 0.065f
            val pane = (side - gap) / 2f
            val right = left + side
            val bottom = top + side
            val rects = arrayOf(
                android.graphics.RectF(left, top, left + pane, top + pane),
                android.graphics.RectF(left + pane + gap, top, right, top + pane),
                android.graphics.RectF(left, top + pane + gap, left + pane, bottom),
                android.graphics.RectF(left + pane + gap, top + pane + gap, right, bottom)
            )
            panePaint.shader = LinearGradient(
                left, top, right, bottom,
                Color.rgb(0, 174, 239), Color.rgb(0, 103, 192), Shader.TileMode.CLAMP
            )
            val radius = side * 0.012f
            rects.forEach { canvas.drawRoundRect(it, radius, radius, panePaint) }
            panePaint.shader = null
        }
    }

    private inner class WallpaperView(context: Context) : View(context) {
        private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val petalPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val midnight = prefs.getString("wallpaper", "blue") == "midnight"
            val bgTop = if (midnight) Color.rgb(5, 16, 38) else Color.rgb(177, 205, 255)
            val bgBottom = if (midnight) Color.rgb(10, 38, 86) else Color.rgb(218, 231, 255)
            backgroundPaint.shader = LinearGradient(0f, 0f, w, h, bgTop, bgBottom, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, backgroundPaint)
            backgroundPaint.shader = null

            val cx = w * 0.57f
            val cy = h * 0.56f
            val scale = minOf(w, h)
            val glow = RadialGradient(cx, cy, scale * 0.78f,
                intArrayOf(Color.argb(100, 255, 255, 255), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP)
            bloomPaint.shader = glow
            canvas.drawRect(0f, 0f, w, h, bloomPaint)
            bloomPaint.shader = null

            fun ribbon(points: FloatArray, colors: IntArray, alpha: Int = 255) {
                val p = Path()
                p.moveTo(cx + points[0] * scale, cy + points[1] * scale)
                p.cubicTo(cx + points[2] * scale, cy + points[3] * scale,
                    cx + points[4] * scale, cy + points[5] * scale,
                    cx + points[6] * scale, cy + points[7] * scale)
                p.cubicTo(cx + points[8] * scale, cy + points[9] * scale,
                    cx + points[10] * scale, cy + points[11] * scale,
                    cx + points[12] * scale, cy + points[13] * scale)
                p.cubicTo(cx + points[14] * scale, cy + points[15] * scale,
                    cx + points[16] * scale, cy + points[17] * scale,
                    cx + points[18] * scale, cy + points[19] * scale)
                p.close()
                petalPaint.shader = LinearGradient(cx - scale * 0.5f, cy - scale * 0.5f,
                    cx + scale * 0.65f, cy + scale * 0.55f, colors, null, Shader.TileMode.CLAMP)
                petalPaint.alpha = alpha
                canvas.drawPath(p, petalPaint)
            }
            if (midnight) {
                ribbon(floatArrayOf(-.95f,.15f,-.45f,-.65f,.35f,-.85f,.65f,-.42f,
                    .92f,-.05f,.75f,.55f,.20f,.72f,-.30f,.88f,-.88f,.65f,-.95f,.15f),
                    intArrayOf(Color.rgb(0,65,150),Color.rgb(0,24,75),Color.rgb(0,105,210)))
            } else {
                // Layered folded blue ribbons inspired by the Windows 11 bloom wallpaper.
                ribbon(floatArrayOf(-.92f,.06f,-.72f,-.45f,-.15f,-.82f,.35f,-.62f,
                    .82f,-.43f,.98f,.10f,.64f,.50f,.35f,.82f,-.30f,.96f,-.92f,.06f),
                    intArrayOf(Color.rgb(0,155,255),Color.rgb(0,83,205),Color.rgb(0,42,142)))
                ribbon(floatArrayOf(-.98f,.35f,-.80f,-.05f,-.30f,-.38f,.12f,-.28f,
                    .58f,-.18f,.80f,.15f,.48f,.48f,.18f,.78f,-.42f,.90f,-.98f,.35f),
                    intArrayOf(Color.rgb(0,190,255),Color.rgb(0,107,226),Color.rgb(0,53,170)))
                ribbon(floatArrayOf(-.52f,-.52f,-.15f,-.95f,.50f,-.88f,.78f,-.42f,
                    .98f,-.08f,.72f,.36f,.38f,.48f,.02f,.66f,-.48f,.44f,-.52f,-.52f),
                    intArrayOf(Color.rgb(70,195,255),Color.rgb(0,119,230),Color.rgb(0,49,160)))
                ribbon(floatArrayOf(-.82f,.02f,-.46f,-.30f,-.05f,-.42f,.30f,-.20f,
                    .68f,.02f,.70f,.35f,.34f,.56f,.05f,.78f,-.48f,.58f,-.82f,.02f),
                    intArrayOf(Color.rgb(0,205,255),Color.rgb(0,125,238),Color.rgb(0,58,185)), 235)
            }
            petalPaint.shader = null
            petalPaint.alpha = 255
            val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(cx - scale * .25f, cy - scale * .3f, cx + scale * .3f,
                    cy + scale * .25f, Color.argb(95,255,255,255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
            canvas.drawCircle(cx - scale * .08f, cy - scale * .10f, scale * .24f, highlight)
        }
    }
}

/** Crisp, scalable Fluent-inspired line icons drawn locally; no emoji glyph dependency. */
private class FluentIconView(
    context: Context,
    private val kind: String,
    private val tint: Int,
    private val tileColor: Int
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.25f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = tint
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val side = minOf(width, height).toFloat()
        if (side <= 0f) return
        val save = canvas.save()
        canvas.translate((width - side) / 2f, (height - side) / 2f)
        canvas.scale(side / 48f, side / 48f)
        val tile = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tileColor; style = Paint.Style.FILL }
        canvas.drawRoundRect(1f, 1f, 47f, 47f, 11f, 11f, tile)
        paint.color = tint
        paint.style = Paint.Style.STROKE
        when (kind) {
            "folder" -> {
                val p = Path().apply { moveTo(5f,14f); lineTo(19f,14f); lineTo(23f,19f); lineTo(43f,19f); lineTo(43f,38f); lineTo(5f,38f); close() }
                canvas.drawPath(p, paint); canvas.drawLine(5f,20f,43f,20f,paint)
            }
            "pc" -> {
                canvas.drawRoundRect(5f,7f,43f,33f,3f,3f,paint)
                canvas.drawLine(24f,33f,24f,39f,paint); canvas.drawLine(15f,41f,33f,41f,paint)
            }
            "globe" -> {
                canvas.drawCircle(24f,24f,18f,paint); canvas.drawOval(15f,6f,33f,42f,paint)
                canvas.drawLine(7f,24f,41f,24f,paint)
                canvas.drawArc(8f,13f,40f,35f,0f,180f,false,paint)
            }
            "apps" -> for (y in 0..1) for (x in 0..1)
                canvas.drawRoundRect(7f+x*18f,7f+y*18f,21f+x*18f,21f+y*18f,3f,3f,paint)
            "settings" -> {
                canvas.drawCircle(24f,24f,14f,paint); canvas.drawCircle(24f,24f,5f,paint)
                for (i in 0..7) { val a = Math.PI*i/4.0; val x1=24+16*kotlin.math.cos(a).toFloat(); val y1=24+16*kotlin.math.sin(a).toFloat(); val x2=24+20*kotlin.math.cos(a).toFloat(); val y2=24+20*kotlin.math.sin(a).toFloat(); canvas.drawLine(x1,y1,x2,y2,paint) }
            }
            "note", "document" -> {
                canvas.drawRoundRect(10f,5f,38f,43f,3f,3f,paint)
                canvas.drawLine(16f,17f,32f,17f,paint); canvas.drawLine(16f,24f,32f,24f,paint)
                canvas.drawLine(16f,31f,29f,31f,paint)
            }
            "store" -> {
                canvas.drawRoundRect(8f,17f,40f,41f,4f,4f,paint)
                canvas.drawArc(15f,6f,33f,26f,180f,180f,false,paint)
                canvas.drawLine(8f,23f,40f,23f,paint)
            }
            "download" -> {
                canvas.drawLine(24f,6f,24f,30f,paint); canvas.drawLine(15f,22f,24f,31f,paint); canvas.drawLine(33f,22f,24f,31f,paint)
                canvas.drawLine(8f,37f,40f,37f,paint); canvas.drawLine(8f,37f,8f,32f,paint); canvas.drawLine(40f,37f,40f,32f,paint)
            }
            "image" -> {
                canvas.drawRoundRect(5f,8f,43f,40f,4f,4f,paint); canvas.drawCircle(31f,18f,3f,paint)
                val p=Path().apply{moveTo(8f,35f);lineTo(19f,23f);lineTo(26f,30f);lineTo(33f,24f);lineTo(41f,34f)}
                canvas.drawPath(p,paint)
            }
            "music" -> {
                canvas.drawLine(29f,9f,29f,33f,paint); canvas.drawLine(29f,9f,40f,6f,paint); canvas.drawLine(40f,6f,40f,29f,paint)
                canvas.drawOval(17f,29f,29f,39f,paint); canvas.drawOval(28f,25f,40f,35f,paint)
            }
            "video" -> {
                canvas.drawRoundRect(5f,10f,43f,38f,4f,4f,paint)
                val p=Path().apply{moveTo(21f,17f);lineTo(32f,24f);lineTo(21f,31f);close()}
                paint.style=Paint.Style.FILL; canvas.drawPath(p,paint); paint.style=Paint.Style.STROKE
            }
            "wifi" -> {
                canvas.drawArc(6f,8f,42f,44f,215f,110f,false,paint); canvas.drawArc(13f,16f,35f,38f,215f,110f,false,paint)
                canvas.drawCircle(24f,38f,2.4f,paint)
            }
            "bluetooth" -> {
                val p=Path().apply{moveTo(22f,5f);lineTo(35f,17f);lineTo(13f,32f);moveTo(22f,5f);lineTo(22f,43f);lineTo(35f,31f);lineTo(13f,16f)}
                canvas.drawPath(p,paint)
            }
            "user" -> { canvas.drawCircle(24f,16f,8f,paint); canvas.drawArc(7f,23f,41f,47f,180f,180f,false,paint) }
            "shield" -> { val p=Path().apply{moveTo(24f,5f);lineTo(40f,11f);lineTo(38f,28f);lineTo(24f,43f);lineTo(10f,28f);lineTo(8f,11f);close()}; canvas.drawPath(p,paint); canvas.drawLine(16f,24f,22f,30f,paint); canvas.drawLine(22f,30f,33f,18f,paint) }
            else -> { canvas.drawCircle(24f,24f,16f,paint); canvas.drawCircle(24f,24f,4f,paint) }
        }
        canvas.restoreToCount(save)
    }
}

