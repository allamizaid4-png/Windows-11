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
    private var startPanel: View? = null
    private var clockView: TextView? = null
    private var dateView: TextView? = null
    private var taskbarClock: TextView? = null
    private var currentScreen = "boot"
    private var touchStartY = 0f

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
            item.addView(label(icon, 25f, textColor, true, Gravity.CENTER),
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
        showImmersive(false)
        val root = FrameLayout(this)
        root.addView(WallpaperView(this))
        val shade = View(this).apply { setBackgroundColor(Color.argb(95, 2, 12, 30)) }
        root.addView(shade, FrameLayout.LayoutParams(-1, -1))
        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.hyperdroid_icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "HyperDroid Windows 11 inspired logo"
        }
        center.addView(logo, LinearLayout.LayoutParams(dp(104), dp(104)).apply {
            bottomMargin = dp(10)
        })
        center.addView(label("HyperDroid", 30f, textColor, true, Gravity.CENTER))
        center.addView(label("Starting your Windows experience", 13f, muted, false, Gravity.CENTER))
        val progress = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.rgb(105, 190, 255))
        }
        center.addView(progress, LinearLayout.LayoutParams(dp(180), dp(4)).apply {
            topMargin = dp(28)
        })
        root.addView(center, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        window.statusBarColor = navy
        window.navigationBarColor = navy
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
        val root = FrameLayout(this)
        root.addView(WallpaperView(this))
        root.addView(View(this).apply { setBackgroundColor(Color.argb(88, 0, 10, 28)) },
            FrameLayout.LayoutParams(-1, -1))
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
            background = rounded(Color.argb(205, 16, 33, 58), 26, Color.argb(80, 220, 240, 255))
        }
        val avatar = label("●", 46f, Color.rgb(170, 205, 240), true, Gravity.CENTER)
        avatar.background = rounded(Color.rgb(62, 91, 130), 60)
        card.addView(avatar, LinearLayout.LayoutParams(dp(92), dp(92)).apply {
            gravity = Gravity.CENTER
        })
        card.addView(label("HyperDroid User", 23f, textColor, true, Gravity.CENTER),
            LinearLayout.LayoutParams(-1, dp(48)))
        card.addView(label("Welcome back", 14f, muted, false, Gravity.CENTER))
        val signIn = label("Sign in", 16f, Color.WHITE, true, Gravity.CENTER)
        signIn.background = gradientBackground(Color.rgb(0, 135, 235), Color.rgb(0, 92, 180), 9)
        card.addView(signIn, LinearLayout.LayoutParams(dp(190), dp(48)).apply {
            gravity = Gravity.CENTER
            topMargin = dp(24)
        })
        signIn.setOnClickListener { showDesktop() }
        card.addView(label("This is a HyperDroid welcome screen.\nAndroid device security stays in control.",
            11f, muted, false, Gravity.CENTER), LinearLayout.LayoutParams(-1, dp(54)).apply {
            topMargin = dp(16)
        })
        val wrapper = FrameLayout(this)
        wrapper.addView(card, FrameLayout.LayoutParams(dp(340), -2, Gravity.CENTER))
        val back = label("‹  Lock screen", 14f, textColor, false, Gravity.CENTER)
        back.setOnClickListener { showLockScreen() }
        wrapper.addView(back, FrameLayout.LayoutParams(dp(150), dp(48), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = dp(26)
        })
        root.addView(wrapper, FrameLayout.LayoutParams(-1, -1))
        root.setOnClickListener { }
        setContentView(root)
    }

    private fun showDesktop() {
        currentScreen = "desktop"
        showImmersive(false)
        window.statusBarColor = Color.rgb(15, 31, 54)
        window.navigationBarColor = Color.rgb(20, 34, 56)
        val root = FrameLayout(this)
        desktopRoot = root
        startPanel = null
        root.addView(WallpaperView(this))

        val shade = View(this).apply { setBackgroundColor(Color.argb(18, 0, 5, 18)) }
        root.addView(shade, FrameLayout.LayoutParams(-1, -1))

        val icons = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(16), dp(8), dp(8))
        }
        addDesktopShortcut(icons, "🖥", "This PC") { showExplorer() }
        addDesktopShortcut(icons, "📁", "Files") { openFilePicker() }
        addDesktopShortcut(icons, "🌐", "Browser") { openBrowser() }
        addDesktopShortcut(icons, "⚙", "Settings") { showSettings() }
        addDesktopShortcut(icons, "📱", "Android apps") { showApps() }
        root.addView(icons, FrameLayout.LayoutParams(dp(100), -2, Gravity.TOP or Gravity.START))

        val taskbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = rounded(Color.argb(225, 17, 31, 53), 18, Color.argb(65, 220, 240, 255))
        }
        val start = taskbarButton("⊞", 28f) { toggleStartMenu() }
        taskbar.addView(start, LinearLayout.LayoutParams(dp(48), dp(46)))
        val search = taskbarButton("⌕", 25f) { showSearch() }
        taskbar.addView(search, LinearLayout.LayoutParams(dp(46), dp(46)))
        val appsButton = taskbarButton("▦", 21f) { showApps() }
        taskbar.addView(appsButton, LinearLayout.LayoutParams(dp(46), dp(46)))
        taskbar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val wifi = taskbarButton("◖", 18f) { openSystemSettings(Settings.ACTION_WIFI_SETTINGS) }
        taskbar.addView(wifi, LinearLayout.LayoutParams(dp(36), dp(42)))
        val settings = taskbarButton("⚙", 19f) { showQuickSettings() }
        taskbar.addView(settings, LinearLayout.LayoutParams(dp(38), dp(42)))
        val clockColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(6), 0, dp(4), 0)
        }
        taskbarClock = label("", 12f, textColor, false, Gravity.CENTER)
        clockColumn.addView(taskbarClock)
        clockColumn.addView(label("ENG", 9f, muted, false, Gravity.CENTER))
        taskbar.addView(clockColumn, LinearLayout.LayoutParams(dp(62), dp(44)))
        root.addView(taskbar, FrameLayout.LayoutParams(-1, dp(60), Gravity.BOTTOM).apply {
            setMargins(dp(10), 0, dp(10), dp(10))
        })

        val tip = label("HyperDroid  •  Android-powered desktop", 11f,
            Color.argb(210, 255, 255, 255), false, Gravity.CENTER)
        root.addView(tip, FrameLayout.LayoutParams(-1, dp(24), Gravity.TOP).apply {
            topMargin = dp(8)
        })
        root.setOnClickListener {
            if (startPanel != null) {
                root.removeView(startPanel)
                startPanel = null
            }
        }
        setContentView(root)
        updateClocks()
    }

    private fun addDesktopShortcut(parent: LinearLayout, icon: String, name: String, action: () -> Unit) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(5), dp(4), dp(5))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        item.addView(label(icon, 31f, textColor, false, Gravity.CENTER),
            LinearLayout.LayoutParams(-1, dp(42)))
        item.addView(label(name, 11f, textColor, false, Gravity.CENTER),
            LinearLayout.LayoutParams(-1, dp(25)))
        parent.addView(item, LinearLayout.LayoutParams(dp(82), dp(78)))
    }

    private fun taskbarButton(value: String, size: Float, action: () -> Unit): TextView =
        label(value, size, textColor, true, Gravity.CENTER).apply {
            isClickable = true
            isFocusable = true
            background = rounded(Color.argb(0, 255, 255, 255), 12)
            setOnClickListener { action() }
        }

    private fun toggleStartMenu() {
        val root = desktopRoot ?: return
        if (startPanel != null) {
            root.removeView(startPanel)
            startPanel = null
            return
        }
        val panelView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            background = rounded(Color.argb(245, 23, 38, 61), 24, Color.argb(95, 210, 230, 255))
            elevation = dp(24).toFloat()
        }
        val search = EditText(this).apply {
            hint = "Search for apps, settings, and files"
            textSize = 14f
            isSingleLine = true
            setTextColor(textColor)
            setHintTextColor(muted)
            setPadding(dp(14), dp(4), dp(14), dp(4))
            background = rounded(Color.rgb(47, 65, 91), 12)
            setOnEditorActionListener { _, _, _ ->
                val query = text.toString()
                showSearch(query)
                true
            }
        }
        panelView.addView(search, LinearLayout.LayoutParams(-1, dp(46)))
        addGap(panelView, 17)
        panelView.addView(label("Pinned", 19f, textColor, true))
        addGap(panelView, 10)
        val grid = android.widget.GridLayout(this).apply { columnCount = 3 }
        addStartTile(grid, "📁", "File Explorer") { showExplorer() }
        addStartTile(grid, "⚙", "Settings") { showSettings() }
        addStartTile(grid, "🌐", "Browser") { openBrowser() }
        addStartTile(grid, "▦", "All apps") { showApps() }
        addStartTile(grid, "🔒", "Lock") { showLockScreen() }
        addStartTile(grid, "📱", "Android") { openSystemSettings(Settings.ACTION_SETTINGS) }
        panelView.addView(grid, LinearLayout.LayoutParams(-1, dp(190)))
        addGap(panelView, 12)
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bottom.addView(label("HyperDroid User", 13f, textColor, true), LinearLayout.LayoutParams(0, dp(38), 1f))
        val power = label("⏻", 24f, textColor, true, Gravity.CENTER)
        power.background = rounded(Color.rgb(47, 65, 91), 12)
        bottom.addView(power, LinearLayout.LayoutParams(dp(46), dp(42)))
        power.setOnClickListener { showPowerMenu() }
        panelView.addView(bottom)
        val params = FrameLayout.LayoutParams(
            resources.displayMetrics.widthPixels.coerceAtMost(dp(560)) - dp(24),
            dp(420),
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply { bottomMargin = dp(78) }
        root.addView(panelView, params)
        startPanel = panelView
    }

    private fun addStartTile(parent: android.widget.GridLayout, icon: String, name: String, action: () -> Unit) {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        tile.addView(label(icon, 26f, textColor, false, Gravity.CENTER),
            LinearLayout.LayoutParams(-1, dp(40)))
        tile.addView(label(name, 11f, textColor, false, Gravity.CENTER),
            LinearLayout.LayoutParams(-1, dp(30)))
        parent.addView(tile, android.widget.GridLayout.LayoutParams().apply {
            width = 0
            height = dp(76)
            columnSpec = android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f)
        })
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
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = rounded(panel, 14)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        val iconView = ImageView(this)
        try { iconView.setImageDrawable(info.loadIcon(packageManager)) } catch (_: Exception) {}
        row.addView(iconView, LinearLayout.LayoutParams(dp(38), dp(38)))
        val appName = info.loadLabel(packageManager).toString()
        row.addView(label(appName, 14f, textColor, true), LinearLayout.LayoutParams(0, -2, 1f).apply {
            leftMargin = dp(12)
        })
        row.addView(label("›", 22f, muted, false, Gravity.CENTER))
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
        currentScreen = "explorer"
        showImmersive(false)
        val (page, body) = makePage("File Explorer", "Browse files stored on your Android device")
        body.addView(actionTile("Internal storage", "Open documents and folders", "📁") { openFilePicker() })
        addGap(body)
        body.addView(actionTile("Images and photos", "Choose an image from your device", "🖼") { openContentPicker("image/*") })
        addGap(body)
        body.addView(actionTile("Audio files", "Choose music or audio", "♫") { openContentPicker("audio/*") })
        addGap(body)
        body.addView(actionTile("Downloads", "Browse downloaded documents", "⬇") { openFilePicker() })
        addGap(body, 18)
        body.addView(label("Android controls file access. HyperDroid opens the system file picker and does not scan private folders.",
            12f, muted))
        setContentView(page)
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
        currentScreen = "settings"
        showImmersive(false)
        val (page, body) = makePage("Settings", "Personalize and manage HyperDroid")
        body.addView(label("System", 17f, textColor, true))
        addGap(body, 8)
        body.addView(actionTile("Mode and launcher", "Choose normal app or default Home launcher", "▣") {
            showModeSettings()
        })
        addGap(body, 8)
        body.addView(actionTile("Lock screen", "Preview the Windows-inspired welcome screen", "🔒") {
            showLockScreen()
        })
        addGap(body, 8)
        body.addView(actionTile("Android settings", "Wi-Fi, Bluetooth, display, sound and accounts", "⚙") {
            openSystemSettings(Settings.ACTION_SETTINGS)
        })
        addGap(body, 18)
        body.addView(label("Personalization", 17f, textColor, true))
        addGap(body, 8)
        body.addView(actionTile("Wallpaper and colors", "Choose the desktop appearance", "🎨") {
            showPersonalization()
        })
        addGap(body, 8)
        body.addView(actionTile("Taskbar and Start", "Open the Start menu and installed apps", "⊞") {
            toggleStartMenuFromSettings()
        })
        addGap(body, 18)
        body.addView(label("About", 17f, textColor, true))
        addGap(body, 8)
        body.addView(actionTile("About HyperDroid", "Version, limitations and project information", "ⓘ") {
            showAbout()
        })
        body.addView(label("HyperDroid is a Windows-inspired Android launcher, not a replacement operating system.",
            11f, muted), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        setContentView(page)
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
        currentScreen = "quick"
        val (page, body) = makePage("Quick settings", "These controls open Android system panels")
        body.addView(actionTile("Wi-Fi", "Manage wireless networks", "◖") {
            openSystemSettings(Settings.ACTION_WIFI_SETTINGS)
        })
        addGap(body, 8)
        body.addView(actionTile("Bluetooth", "Connect wireless devices", "ᛒ") {
            openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
        })
        addGap(body, 8)
        body.addView(actionTile("Display", "Brightness, refresh rate and screen timeout", "☼") {
            openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS)
        })
        addGap(body, 8)
        body.addView(actionTile("Sound", "Volume and audio options", "♫") {
            openSystemSettings(Settings.ACTION_SOUND_SETTINGS)
        })
        addGap(body, 8)
        body.addView(actionTile("All Android settings", "Open the full Android settings app", "⚙") {
            openSystemSettings(Settings.ACTION_SETTINGS)
        })
        setContentView(page)
    }

    private fun showAbout() {
        currentScreen = "about"
        val (page, body) = makePage("About HyperDroid", "Windows-inspired desktop experience for Android")
        body.addView(label("HyperDroid", 28f, textColor, true))
        body.addView(label("Version 0.2.0", 14f, muted))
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
        val fullDate = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(now)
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
            val top = if (midnight) Color.rgb(3, 12, 28) else Color.rgb(5, 22, 48)
            val bottom = if (midnight) Color.rgb(8, 35, 72) else Color.rgb(10, 65, 120)
            backgroundPaint.shader = LinearGradient(0f, 0f, w, h, top, bottom, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, backgroundPaint)
            backgroundPaint.shader = null

            val cx = w * 0.69f
            val cy = h * 0.49f
            val radius = minOf(w, h) * 0.44f
            bloomPaint.shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(Color.argb(160, 0, 145, 255), Color.argb(72, 0, 75, 170), Color.TRANSPARENT),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius, bloomPaint)
            bloomPaint.shader = null

            val colors = intArrayOf(
                Color.rgb(27, 150, 245),
                Color.rgb(0, 91, 190),
                Color.rgb(58, 181, 255)
            )
            petalPaint.shader = LinearGradient(cx - radius, cy - radius, cx + radius, cy + radius,
                colors, null, Shader.TileMode.CLAMP)
            petalPaint.alpha = 205
            canvas.save()
            canvas.rotate(-28f, cx, cy)
            val rw = radius * 0.96f
            val rh = radius * 0.30f
            val rect = android.graphics.RectF(cx - rw, cy - rh, cx + rw, cy + rh)
            canvas.drawRoundRect(rect, rh, rh, petalPaint)
            canvas.rotate(90f, cx, cy)
            canvas.drawRoundRect(rect, rh, rh, petalPaint)
            canvas.restore()
            petalPaint.shader = null
            petalPaint.alpha = 255

            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, radius * 0.42f,
                    intArrayOf(Color.argb(150, 135, 215, 255), Color.argb(20, 70, 165, 255), Color.TRANSPARENT),
                    null, Shader.TileMode.CLAMP)
            }
            canvas.drawCircle(cx, cy, radius * 0.42f, glow)
        }
    }
}
