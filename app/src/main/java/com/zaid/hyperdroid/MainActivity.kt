package com.zaid.hyperdroid

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * HyperDroid 0.6 — rebuilt UI shell.
 * This file intentionally replaces the previous monolithic screen implementation.
 */
class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("hyperdroid_settings", MODE_PRIVATE) }
    private val ink = Color.rgb(30, 34, 42)
    private val muted = Color.rgb(100, 108, 120)
    private val blue = Color.rgb(0, 103, 192)
    private val glass = Color.argb(246, 247, 249, 253)
    private var root: FrameLayout? = null
    private var overlay: FrameLayout? = null
    private var startPanel: View? = null
    private var quickPanel: View? = null
    private var clock: TextView? = null
    private var date: TextView? = null
    private var screen = "boot"
    private var folderUri: Uri? = null
    private val folderStack = mutableListOf<String?>()

    private val ticker = object : Runnable {
        override fun run() {
            val now = Date()
            clock?.text = SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
            date?.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val saved = prefs.getString("explorer_tree_uri", null)
        folderUri = saved?.let { runCatching { Uri.parse(it) }.getOrNull() }
        showBoot()
        handler.postDelayed({ if (!isFinishing && screen == "boot") showLock() }, 4200L)
        handler.post(ticker)
    }

    private fun d(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int = 18, stroke: Int = Color.TRANSPARENT) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = d(radius).toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(d(1), stroke)
        }

    private fun text(value: String, size: Float = 14f, color: Int = ink, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            includeFontPadding = true
        }

    private fun button(value: String, action: () -> Unit, filled: Boolean = false): TextView =
        text(value, 14f, if (filled) Color.WHITE else ink, true).apply {
            gravity = Gravity.CENTER
            setPadding(d(16), d(10), d(16), d(10))
            background = rounded(if (filled) blue else Color.WHITE, 10, if (filled) blue else Color.rgb(220, 224, 232))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

    private fun vertical(padding: Int = 0) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        if (padding > 0) setPadding(d(padding), d(padding), d(padding), d(padding))
    }

    private fun horizontal() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun gap(parent: LinearLayout, height: Int = 10) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, d(height)))
    }

    private fun showBoot() {
        screen = "boot"
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        val frame = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        frame.addView(WindowsMark(this), FrameLayout.LayoutParams(d(62), d(62), Gravity.CENTER).apply {
            topMargin = -d(112)
        })
        frame.addView(BootDots(this), FrameLayout.LayoutParams(d(54), d(30), Gravity.CENTER).apply {
            topMargin = d(165)
        })
        setContentView(frame)
    }

    private fun immersive() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
    }

    private fun showLock() {
        screen = "lock"
        startPanel = null
        immersive()
        val frame = FrameLayout(this)
        frame.addView(BloomWallpaper(this))
        frame.addView(View(this).apply { setBackgroundColor(Color.argb(42, 5, 14, 35)) },
            FrameLayout.LayoutParams(-1, -1))
        val info = vertical().apply { setPadding(d(54), d(76), d(24), 0) }
        val time = text("", 68f, Color.WHITE)
        val day = text("", 21f, Color.WHITE)
        info.addView(time)
        info.addView(day)
        frame.addView(info, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        val unlock = vertical(16).apply { gravity = Gravity.CENTER }
        unlock.addView(text("⌃", 34f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.argb(50, 255, 255, 255), 40)
        }, LinearLayout.LayoutParams(d(58), d(58)).apply { gravity = Gravity.CENTER })
        unlock.addView(text("اسحب للأعلى لتسجيل الدخول", 14f, Color.WHITE).apply {
            gravity = Gravity.CENTER
        })
        unlock.setOnClickListener { showSignIn() }
        frame.addView(unlock, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            bottomMargin = d(28)
        })
        frame.setOnTouchListener(object : View.OnTouchListener {
            var y = 0f
            override fun onTouch(v: View?, e: android.view.MotionEvent?): Boolean {
                if (e == null) return false
                if (e.action == android.view.MotionEvent.ACTION_DOWN) { y = e.y; return true }
                if (e.action == android.view.MotionEvent.ACTION_UP) {
                    if (y - e.y > d(35)) showSignIn()
                    return true
                }
                return true
            }
        })
        setContentView(frame)
        val update = object : Runnable {
            override fun run() {
                if (screen != "lock") return
                val now = Date()
                time.text = SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
                day.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
                handler.postDelayed(this, 1000L)
            }
        }
        handler.post(update)
    }

    private fun showSignIn() {
        screen = "signin"
        immersive()
        val frame = FrameLayout(this)
        frame.addView(BloomWallpaper(this))
        frame.addView(View(this).apply { setBackgroundColor(Color.argb(75, 4, 12, 30)) },
            FrameLayout.LayoutParams(-1, -1))
        val center = vertical(24).apply { gravity = Gravity.CENTER }
        center.addView(text("●", 54f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.argb(100, 210, 225, 245), 60)
        }, LinearLayout.LayoutParams(d(104), d(104)).apply { gravity = Gravity.CENTER; bottomMargin = d(18) })
        center.addView(text("HyperDroid", 24f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        val password = EditText(this).apply {
            hint = "Password"
            textSize = 15f
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            background = rounded(Color.argb(115, 25, 40, 62), 6, Color.argb(190, 255, 255, 255))
            setPadding(d(14), 0, d(14), 0)
            setOnEditorActionListener { _, _, _ -> showDesktop(); true }
        }
        center.addView(password, LinearLayout.LayoutParams(d(280), d(46)).apply {
            gravity = Gravity.CENTER; topMargin = d(20)
        })
        center.addView(button("Sign in  →", { showDesktop() }, true),
            LinearLayout.LayoutParams(d(140), d(42)).apply { gravity = Gravity.CENTER; topMargin = d(12) })
        frame.addView(center, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        frame.addView(text("Network     Accessibility     Power", 12f, Color.WHITE).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, 0, d(20), 0)
        }, FrameLayout.LayoutParams(-1, d(52), Gravity.BOTTOM))
        setContentView(frame)
    }

    private fun showDesktop() {
        screen = "desktop"
        immersive()
        startPanel = null
        quickPanel = null
        val frame = FrameLayout(this)
        root = frame
        frame.addView(BloomWallpaper(this), FrameLayout.LayoutParams(-1, -1))

        val shortcuts = vertical(8)
        val shortcutItems = listOf(
            Triple("File Explorer", "▣") { openExplorer() },
            Triple("Recycle Bin", "▤") { showRecycleBin() },
            Triple("Browser", "🌐") { openBrowser() },
            Triple("Apps", "▦") { showApps() }
        )
        shortcutItems.forEach { item ->
            val tile = vertical(3).apply {
                gravity = Gravity.CENTER
                isClickable = true
                setOnClickListener { item.third() }
            }
            tile.addView(text(item.second, 31f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
            tile.addView(text(item.first, 11f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
            shortcuts.addView(tile, LinearLayout.LayoutParams(d(90), d(82)))
        }
        frame.addView(shortcuts, FrameLayout.LayoutParams(d(104), -2, Gravity.TOP or Gravity.START).apply {
            topMargin = d(10); marginStart = d(8)
        })

        val bar = FrameLayout(this).apply {
            background = rounded(Color.argb(242, 246, 248, 252), 0, Color.argb(190, 255, 255, 255))
            elevation = d(24).toFloat()
        }
        val center = horizontal().apply { gravity = Gravity.CENTER }
        center.addView(WindowsMark(this).apply {
            isClickable = true
            setOnClickListener { toggleStart() }
        }, LinearLayout.LayoutParams(d(42), d(46)))
        center.addView(text("⌕  Search", 13f, Color.rgb(58, 65, 76)).apply {
            background = rounded(Color.WHITE, 8, Color.rgb(220, 224, 232))
            setPadding(d(10), 0, d(12), 0)
            isClickable = true
            setOnClickListener { showSearch() }
        }, LinearLayout.LayoutParams(d(112), d(34)).apply { leftMargin = d(5); rightMargin = d(5) })
        val pinned = listOf("▦", "▣", "📁", "🌐", "⚙", "▤")
        pinned.forEachIndexed { index, symbol ->
            center.addView(text(symbol, 23f, Color.rgb(38, 48, 65)).apply {
                gravity = Gravity.CENTER
                isClickable = true
                setOnClickListener {
                    when (index) {
                        0 -> showApps(); 1 -> openExplorer(); 2 -> openExplorer()
                        3 -> openBrowser(); 4 -> showSettings(); else -> showNotes()
                    }
                }
            }, LinearLayout.LayoutParams(d(42), d(44)))
        }
        bar.addView(center, FrameLayout.LayoutParams(-2, -1, Gravity.CENTER))
        val tray = horizontal().apply { gravity = Gravity.CENTER; setPadding(d(7), 0, d(10), 0) }
        tray.addView(text("⌃  ◖  ◉", 14f, ink).apply {
            gravity = Gravity.CENTER
            isClickable = true
            setOnClickListener { toggleQuick() }
        }, LinearLayout.LayoutParams(d(66), d(44)))
        val timeBox = vertical().apply { gravity = Gravity.CENTER }
        clock = text("", 12f, ink).apply { gravity = Gravity.CENTER }
        date = text("", 9f, muted).apply { gravity = Gravity.CENTER }
        timeBox.addView(clock); timeBox.addView(date)
        tray.addView(timeBox, LinearLayout.LayoutParams(d(78), d(48)))
        bar.addView(tray, FrameLayout.LayoutParams(-2, -1, Gravity.END))
        frame.addView(bar, FrameLayout.LayoutParams(-1, d(56), Gravity.BOTTOM))
        overlay = FrameLayout(this)
        frame.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        setContentView(frame)
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    private fun toggleStart() {
        if (startPanel != null) {
            startPanel?.let { overlay?.removeView(it) }
            startPanel = null
            return
        }
        quickPanel?.let { overlay?.removeView(it); quickPanel = null }
        val panel = vertical(22).apply {
            background = rounded(glass, 22, Color.argb(180, 255, 255, 255))
            elevation = d(30).toFloat()
        }
        val search = EditText(this).apply {
            hint = "Search for apps, settings, and documents"
            textSize = 14f
            isSingleLine = true
            setPadding(d(16), 0, d(16), 0)
            background = rounded(Color.WHITE, 10, Color.rgb(224, 228, 235))
        }
        panel.addView(search, LinearLayout.LayoutParams(-1, d(44)))
        val heading = horizontal().apply {
            addView(text("Pinned", 16f, ink, true), LinearLayout.LayoutParams(0, d(42), 1f))
            addView(text("All apps  ›", 12f, blue, true).apply {
                gravity = Gravity.CENTER
                isClickable = true
                setOnClickListener { showApps(); toggleStart() }
            })
        }
        panel.addView(heading)
        val grid = GridLayout(this).apply { columnCount = 6; useDefaultMargins = false }
        val apps = listOf(
            "Edge" to "🌐", "Mail" to "✉", "Photos" to "▧", "Settings" to "⚙",
            "Explorer" to "📁", "Store" to "▣", "Calendar" to "▦", "Clock" to "◷",
            "Notes" to "📝", "Terminal" to ">_", "Camera" to "◎", "Calculator" to "＋"
        )
        apps.forEach { (name, glyph) ->
            val cell = vertical(4).apply {
                gravity = Gravity.CENTER
                isClickable = true
                setOnClickListener {
                    when (name) {
                        "Edge" -> openBrowser()
                        "Settings" -> showSettings()
                        "Explorer" -> openExplorer()
                        "Notes" -> showNotes()
                        else -> Toast.makeText(this@MainActivity, "$name", Toast.LENGTH_SHORT).show()
                    }
                    toggleStart()
                }
            }
            cell.addView(text(glyph, 25f, Color.rgb(42, 75, 125)).apply { gravity = Gravity.CENTER })
            cell.addView(text(name, 11f, ink).apply { gravity = Gravity.CENTER })
            grid.addView(cell, GridLayout.LayoutParams().apply {
                width = 0; height = d(78); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            })
        }
        panel.addView(grid)
        gap(panel, 10)
        panel.addView(View(this).apply { setBackgroundColor(Color.rgb(226, 230, 237)) },
            LinearLayout.LayoutParams(-1, d(1)))
        panel.addView(text("Recommended", 16f, ink, true).apply {
            setPadding(0, d(10), 0, d(8))
        })
        val recent = horizontal()
        recent.addView(text("📄", 24f, ink), LinearLayout.LayoutParams(d(42), d(42)))
        val recentText = vertical()
        recentText.addView(text("Welcome to HyperDroid", 12f, ink, true))
        recentText.addView(text("Recently opened", 10f, muted))
        recent.addView(recentText)
        panel.addView(recent)
        val footer = horizontal().apply {
            setPadding(d(10), d(12), d(10), 0)
            background = rounded(Color.rgb(239, 242, 247), 12)
        }
        footer.addView(text("●   HyperDroid User", 12f, ink, true), LinearLayout.LayoutParams(0, d(42), 1f))
        footer.addView(text("⏻", 22f, ink).apply {
            gravity = Gravity.CENTER
            isClickable = true
            setOnClickListener { showPowerMenu() }
        }, LinearLayout.LayoutParams(d(48), d(42)))
        panel.addView(footer)
        val maxWidth = minOf(resources.displayMetrics.widthPixels - d(28), d(610))
        val params = FrameLayout.LayoutParams(maxWidth, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = d(66)
        }
        overlay?.addView(panel, params)
        startPanel = panel
    }

    private fun toggleQuick() {
        if (quickPanel != null) {
            overlay?.removeView(quickPanel); quickPanel = null; return
        }
        startPanel?.let { overlay?.removeView(it); startPanel = null }
        val panel = vertical(18).apply {
            background = rounded(glass, 22, Color.argb(190, 255, 255, 255))
            elevation = d(30).toFloat()
        }
        val tiles = GridLayout(this).apply { columnCount = 2 }
        val names = listOf("Wi-Fi" to "Connected", "Bluetooth" to "Off", "Airplane mode" to "Off", "Battery saver" to "Off")
        names.forEach { (name, state) ->
            val tile = vertical(12).apply {
                background = rounded(Color.rgb(226, 235, 248), 13)
                isClickable = true
                setOnClickListener {
                    Toast.makeText(this@MainActivity, "$name is controlled by Android", Toast.LENGTH_SHORT).show()
                }
            }
            tile.addView(text(name, 14f, ink, true))
            tile.addView(text(state, 11f, muted))
            tiles.addView(tile, GridLayout.LayoutParams().apply {
                width = (resources.displayMetrics.widthPixels - d(100)) / 2
                height = d(76)
                setMargins(d(4), d(4), d(4), d(4))
            })
        }
        panel.addView(tiles)
        gap(panel, 12)
        panel.addView(text("Brightness", 13f, ink, true))
        val brightness = android.widget.SeekBar(this).apply { max = 100; progress = 70 }
        panel.addView(brightness)
        panel.addView(button("Network settings", { openSettingsIntent(Settings.ACTION_WIFI_SETTINGS) }))
        overlay?.addView(panel, FrameLayout.LayoutParams(minOf(resources.displayMetrics.widthPixels - d(24), d(390)),
            -2, Gravity.BOTTOM or Gravity.END).apply { bottomMargin = d(66); marginEnd = d(12) })
        quickPanel = panel
    }

    private fun showWindow(title: String, body: View, widthRatio: Float = .94f) {
        startPanel?.let { overlay?.removeView(it); startPanel = null }
        quickPanel?.let { overlay?.removeView(it); quickPanel = null }
        val win = vertical().apply {
            background = rounded(Color.WHITE, 14, Color.rgb(218, 222, 230))
            elevation = d(35).toFloat()
            clipToOutline = true
        }
        val titlebar = horizontal().apply {
            background = rounded(Color.rgb(247, 248, 251), 0)
            setPadding(d(14), 0, d(8), 0)
        }
        titlebar.addView(text("▣", 18f, blue), LinearLayout.LayoutParams(d(30), d(46)))
        titlebar.addView(text(title, 13f, ink, true), LinearLayout.LayoutParams(0, d(46), 1f))
        titlebar.addView(text("—", 16f, muted).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(d(38), d(46)))
        titlebar.addView(text("□", 15f, muted).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(d(38), d(46)))
        titlebar.addView(text("×", 19f, ink).apply {
            gravity = Gravity.CENTER
            isClickable = true
            setOnClickListener { (win.parent as? android.view.ViewGroup)?.removeView(win) }
        }, LinearLayout.LayoutParams(d(38), d(46)))
        win.addView(titlebar)
        win.addView(View(this).apply { setBackgroundColor(Color.rgb(232, 235, 241)) },
            LinearLayout.LayoutParams(-1, d(1)))
        win.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        val w = minOf((resources.displayMetrics.widthPixels * widthRatio).toInt(), d(900))
        val h = minOf((resources.displayMetrics.heightPixels * .78f).toInt(), d(760))
        overlay?.addView(win, FrameLayout.LayoutParams(w, h, Gravity.CENTER))
    }

    private fun showApps() {
        val body = vertical(18)
        body.addView(text("All apps", 22f, ink, true))
        val scroll = ScrollView(this)
        val list = vertical()
        val entries = listOf("Microsoft Edge", "File Explorer", "Settings", "Notepad", "Photos", "Calculator", "Clock", "Microsoft Store")
        entries.forEach { name ->
            val row = horizontal().apply {
                setPadding(d(10), d(7), d(10), d(7))
                isClickable = true
                setOnClickListener {
                    when (name) {
                        "File Explorer" -> openExplorer()
                        "Settings" -> showSettings()
                        "Notepad" -> showNotes()
                        "Microsoft Edge" -> openBrowser()
                        else -> Toast.makeText(this@MainActivity, name, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            row.addView(text("▣", 22f, blue), LinearLayout.LayoutParams(d(44), d(44)))
            row.addView(text(name, 14f, ink, true))
            list.addView(row)
        }
        scroll.addView(list)
        body.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        showWindow("All apps", body)
    }

    private fun openExplorer() {
        if (folderUri == null) {
            AlertDialog.Builder(this).setTitle("File Explorer")
                .setMessage("Choose a folder to browse its files on this device.")
                .setPositiveButton("Choose folder") { _, _ ->
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                    startActivityForResult(intent, 72)
                }.setNegativeButton("Cancel", null).show()
        } else showExplorerDirectory(null)
    }

    private fun showExplorerDirectory(documentId: String?) {
        val tree = folderUri ?: return
        val body = vertical(14)
        val toolbar = horizontal()
        toolbar.addView(button("←", { showExplorerDirectory(null) }), LinearLayout.LayoutParams(d(46), d(40)))
        toolbar.addView(button("↻", { showExplorerDirectory(documentId) }), LinearLayout.LayoutParams(d(46), d(40)))
        toolbar.addView(text("  Home  ›  This device", 12f, muted))
        body.addView(toolbar)
        body.addView(text("Files", 22f, ink, true))
        val scroll = ScrollView(this)
        val rows = vertical()
        try {
            val childrenUri = if (documentId == null) {
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            } else DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId)
            contentResolver.query(childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE),
                null, null, DocumentsContract.Document.COLUMN_DISPLAY_NAME)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val id = cursor.getString(idCol)
                    val name = cursor.getString(nameCol) ?: "Unnamed"
                    val mime = cursor.getString(mimeCol) ?: ""
                    val folder = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val row = horizontal().apply {
                        setPadding(d(8), d(8), d(8), d(8))
                        isClickable = true
                        setOnClickListener {
                            if (folder) showExplorerDirectory(id) else {
                                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                                val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, contentResolver.getType(uri))
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                runCatching { startActivity(view) }.onFailure {
                                    Toast.makeText(this@MainActivity, "No app can open this file", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                    row.addView(text(if (folder) "📁" else "📄", 22f), LinearLayout.LayoutParams(d(42), d(42)))
                    row.addView(text(name, 13f, ink, true))
                    rows.addView(row)
                }
            }
        } catch (_: Exception) {
            rows.addView(text("Unable to read this folder. Reconnect folder access in Android.", 13f, muted))
        }
        if (rows.childCount == 0) rows.addView(text("This folder is empty", 13f, muted))
        scroll.addView(rows)
        body.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        body.addView(button("Choose another folder", {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 72)
        }))
        showWindow("File Explorer", body)
    }

    private fun showSettings() {
        val body = horizontal().apply { gravity = Gravity.TOP }
        val side = vertical(12).apply {
            background = rounded(Color.rgb(246, 247, 250), 0)
        }
        val content = vertical(18)
        val title = text("System", 23f, ink, true)
        content.addView(title)
        content.addView(text("Manage your device and HyperDroid experience", 12f, muted))
        val details = vertical(8)
        fun setting(name: String, subtitle: String, action: () -> Unit) {
            val card = vertical(10).apply {
                background = rounded(Color.rgb(248, 249, 252), 12, Color.rgb(230, 233, 239))
                isClickable = true
                setOnClickListener { action() }
            }
            card.addView(text(name, 14f, ink, true))
            card.addView(text(subtitle, 11f, muted))
            details.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(8) })
        }
        setting("Display", "Brightness, orientation and Android display settings") {
            openSettingsIntent(Settings.ACTION_DISPLAY_SETTINGS)
        }
        setting("Sound", "Volume and sound controls") { openSettingsIntent(Settings.ACTION_SOUND_SETTINGS) }
        setting("Network & internet", "Wi-Fi and connectivity") { openSettingsIntent(Settings.ACTION_WIFI_SETTINGS) }
        setting("Personalization", "Wallpaper and desktop options") { showPersonalization() }
        setting("About", "HyperDroid 0.6.0 • Android interface shell") {
            AlertDialog.Builder(this).setTitle("About HyperDroid")
                .setMessage("HyperDroid 0.6.0\nA Windows-inspired desktop environment running on Android.")
                .setPositiveButton("OK", null).show()
        }
        content.addView(details)
        val scroll = ScrollView(this).apply { addView(content) }
        side.addView(text("System", 13f, blue, true).apply { setPadding(d(10), d(12), d(10), d(12)) })
        listOf("Bluetooth", "Network", "Personalization", "Apps", "Accounts", "Time & language", "Accessibility", "Privacy").forEach {
            side.addView(text(it, 11f, ink).apply { setPadding(d(10), d(10), d(4), d(10)) })
        }
        body.addView(side, LinearLayout.LayoutParams(d(142), -1))
        body.addView(scroll, LinearLayout.LayoutParams(0, -1, 1f))
        showWindow("Settings", body)
    }

    private fun showPersonalization() {
        val body = vertical(18)
        body.addView(text("Personalization", 22f, ink, true))
        body.addView(text("Choose your desktop appearance", 13f, muted))
        body.addView(button("Windows 11 Bloom wallpaper", {
            prefs.edit().putString("wallpaper", "blue").apply()
            Toast.makeText(this, "Wallpaper selected", Toast.LENGTH_SHORT).show()
        }))
        body.addView(button("Dark blue wallpaper", {
            prefs.edit().putString("wallpaper", "dark").apply()
            Toast.makeText(this, "Wallpaper selected", Toast.LENGTH_SHORT).show()
        }))
        showWindow("Personalization", body)
    }

    private fun showNotes() {
        val body = vertical(12)
        val editor = EditText(this).apply {
            hint = "Start typing..."
            gravity = Gravity.TOP or Gravity.START
            textSize = 15f
            setTextColor(ink)
            setPadding(d(12), d(12), d(12), d(12))
            background = rounded(Color.WHITE, 8, Color.rgb(230, 232, 236))
        }
        body.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))
        body.addView(button("Save note", {
            prefs.edit().putString("last_note", editor.text.toString()).apply()
            Toast.makeText(this, "Note saved on this device", Toast.LENGTH_SHORT).show()
        }, true))
        editor.setText(prefs.getString("last_note", ""))
        showWindow("Notepad", body)
    }

    private fun showSearch() {
        val input = EditText(this).apply { hint = "Search the web"; setSingleLine(true) }
        AlertDialog.Builder(this).setTitle("Search").setView(input)
            .setPositiveButton("Search") { _, _ ->
                val q = android.net.Uri.encode(input.text.toString())
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$q"))) }
            }.setNegativeButton("Cancel", null).show()
    }

    private fun openBrowser() {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.microsoft.com/edge"))) }
            .onFailure { showSearch() }
    }

    private fun showRecycleBin() {
        AlertDialog.Builder(this).setTitle("Recycle Bin")
            .setMessage("The Android file system does not expose a Windows recycle bin.")
            .setPositiveButton("OK", null).show()
    }

    private fun showPowerMenu() {
        val choices = arrayOf("Lock", "Android settings", "Close HyperDroid")
        AlertDialog.Builder(this).setTitle("Power").setItems(choices) { _, which ->
            when (which) {
                0 -> showLock()
                1 -> openSettingsIntent(Settings.ACTION_SETTINGS)
                2 -> finish()
            }
        }.show()
    }

    private fun openSettingsIntent(action: String) {
        runCatching { startActivity(Intent(action)) }.onFailure {
            Toast.makeText(this, "Android settings unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 72 && resultCode == RESULT_OK) {
            data?.data?.let { uri ->
                val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                runCatching { contentResolver.takePersistableUriPermission(uri, flags) }
                folderUri = uri
                prefs.edit().putString("explorer_tree_uri", uri.toString()).apply()
                showExplorerDirectory(null)
            }
        }
    }

    override fun onBackPressed() {
        when (screen) {
            "desktop" -> {
                if (startPanel != null) toggleStart()
                else if (quickPanel != null) toggleQuick()
                else if (prefs.getString("mode", "normal") == "normal") finish()
            }
            "signin" -> showLock()
            "lock" -> if (prefs.getString("mode", "normal") == "normal") finish() else showDesktop()
            else -> super.onBackPressed()
        }
    }

    override fun onResume() {
        super.onResume()
        if (screen == "desktop") handler.post(ticker)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private class WindowsMark(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            val s = minOf(width, height).toFloat()
            if (s <= 0f) return
            val x = (width - s) / 2f
            val y = (height - s) / 2f
            val gap = s * .055f
            val half = (s - gap) / 2f
            paint.shader = LinearGradient(x, y, x + s, y + s,
                Color.rgb(0, 174, 239), Color.rgb(0, 94, 190), Shader.TileMode.CLAMP)
            canvas.drawRect(x, y, x + half, y + half, paint)
            canvas.drawRect(x + half + gap, y, x + s, y + half, paint)
            canvas.drawRect(x, y + half + gap, x + half, y + s, paint)
            canvas.drawRect(x + half + gap, y + half + gap, x + s, y + s, paint)
            paint.shader = null
        }
    }

    private class BootDots(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f; val cy = height / 2f
            val phase = (android.os.SystemClock.uptimeMillis() / 110L % 8).toInt()
            for (i in 0..7) {
                val angle = Math.PI * 2 * i / 8 - Math.PI / 2
                paint.alpha = 65 + ((i - phase + 8) % 8) * 24
                canvas.drawCircle(cx + kotlin.math.cos(angle).toFloat() * dpx(13f),
                    cy + kotlin.math.sin(angle).toFloat() * dpx(13f), dpx(2.1f), paint)
            }
            postInvalidateDelayed(60)
        }
        private fun dpx(v: Float) = v * resources.displayMetrics.density
    }

    private class BloomWallpaper(context: android.content.Context) : View(context) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0 || h <= 0) return
            val dark = context.getSharedPreferences("hyperdroid_settings", MODE_PRIVATE)
                .getString("wallpaper", "blue") == "dark"
            p.shader = LinearGradient(0f, 0f, w, h,
                if (dark) Color.rgb(4, 17, 43) else Color.rgb(178, 207, 250),
                if (dark) Color.rgb(7, 44, 98) else Color.rgb(218, 232, 255), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, p)
            p.shader = null
            val cx = w * .57f; val cy = h * .55f; val s = minOf(w, h)
            p.shader = RadialGradient(cx, cy, s * .75f,
                intArrayOf(Color.argb(150, 255, 255, 255), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, p); p.shader = null
            fun ribbon(points: FloatArray, colors: IntArray) {
                val path = Path().apply {
                    moveTo(cx + points[0] * s, cy + points[1] * s)
                    cubicTo(cx + points[2] * s, cy + points[3] * s, cx + points[4] * s, cy + points[5] * s,
                        cx + points[6] * s, cy + points[7] * s)
                    cubicTo(cx + points[8] * s, cy + points[9] * s, cx + points[10] * s, cy + points[11] * s,
                        cx + points[12] * s, cy + points[13] * s)
                    cubicTo(cx + points[14] * s, cy + points[15] * s, cx + points[16] * s, cy + points[17] * s,
                        cx + points[18] * s, cy + points[19] * s)
                    close()
                }
                p.shader = LinearGradient(cx - s * .5f, cy - s * .5f, cx + s * .6f, cy + s * .6f,
                    colors, null, Shader.TileMode.CLAMP)
                canvas.drawPath(path, p); p.shader = null
            }
            ribbon(floatArrayOf(-.95f,.12f,-.65f,-.55f,-.05f,-.8f,.4f,-.6f,.9f,-.35f,.95f,.1f,.6f,.48f,.25f,.8f,-.45f,.9f,-.95f,.12f),
                intArrayOf(Color.rgb(0,185,255), Color.rgb(0,88,210), Color.rgb(0,35,135)))
            ribbon(floatArrayOf(-.95f,.4f,-.65f,-.1f,-.2f,-.45f,.18f,-.28f,.65f,-.1f,.78f,.24f,.42f,.58f,.05f,.76f,-.5f,.75f,-.95f,.4f),
                intArrayOf(Color.rgb(65,205,255), Color.rgb(0,112,225), Color.rgb(0,48,160)))
            ribbon(floatArrayOf(-.55f,-.5f,-.2f,-.9f,.45f,-.85f,.78f,-.4f,1f,-.05f,.7f,.35f,.35f,.52f,.05f,.68f,-.4f,.5f,-.55f,-.5f),
                intArrayOf(Color.rgb(120,220,255), Color.rgb(0,130,240), Color.rgb(0,55,170)))
        }
    }
}
