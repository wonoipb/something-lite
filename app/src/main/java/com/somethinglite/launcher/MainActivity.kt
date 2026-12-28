package com.somethinglite.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.UserHandle
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedDispatcher
import java.util.concurrent.Executors

private const val AUTO = 0
private const val LIGHT = 1
private const val DARK = 2

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("lite", MODE_PRIVATE) }
    private val worker = Executors.newSingleThreadExecutor()
    private var turn = 0
    private var apps = emptyList<App>(); private var byKey = emptyMap<String, App>(); private var found = emptyList<App>()
    private var slots = Slots.read(null); private var hidden = emptySet<String>()
    private var theme = AUTO; private var mono = false
    private lateinit var p: Palette
    private lateinit var root: Root; private lateinit var home: LinearLayout; private lateinit var board: Board
    private lateinit var drawer: LinearLayout; private lateinit var query: EditText; private lateinit var grid: GridView; private lateinit var nothing: LinearLayout
    private var overlay: View? = null
    private var bars = Rect()
    private val iconPx by lazy { (56 * resources.displayMetrics.density).toInt() }

    private val watcher = object : LauncherApps.Callback() {
        override fun onPackageRemoved(pkg: String, u: UserHandle) { val twin = if (u == android.os.Process.myUserHandle()) null else getSystemService(android.os.UserManager::class.java).getSerialNumberForUser(u); slots = Slots.remove(slots) { keyIs(it, pkg, twin) }; save(); reload() }
        override fun onPackageAdded(pkg: String, u: UserHandle) = reload()
        override fun onPackageChanged(pkg: String, u: UserHandle) = reload()
        override fun onPackagesAvailable(pkgs: Array<out String>, u: UserHandle, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(pkgs: Array<out String>, u: UserHandle, replacing: Boolean) = reload()
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        theme = prefs.getInt("theme", AUTO); mono = prefs.getBoolean("mono", false)
        slots = Slots.read(prefs.getString("slots", null)); hidden = prefs.getStringSet("hidden", null).orEmpty().toSet()
        window.setDecorFitsSystemWindows(false)
        onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { back() }
        launcherApps(this).registerCallback(watcher)
        build(); reload()
    }

    override fun onDestroy() { launcherApps(this).unregisterCallback(watcher); worker.shutdown(); super.onDestroy() }
    override fun onStop() { super.onStop(); if (!isChangingConfigurations) { dismiss(); root.settle(false) } }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); if (i.hasCategory(Intent.CATEGORY_HOME)) { dismiss(); root.settle(false) } }
    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); if (wantsDark() != p.dark) recolour() }

    private fun wantsDark() = when (theme) { LIGHT -> false; DARK -> true; else -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES }
    private fun back() { when { overlay != null -> dismiss(); root.isOpen && query.text.isNotEmpty() -> query.setText(""); else -> root.settle(false) } }
    private fun save() = prefs.edit().putString("slots", Slots.write(slots)).putStringSet("hidden", hidden).putInt("theme", theme).putBoolean("mono", mono).apply()
    private fun say(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun isHome() = getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
    private fun recolour() { val open = root.isOpen; dismiss(); build(); show(); root.post { root.jump(open) }; if (mono) reload() }

    private fun reload() {
        val mine = ++turn; val colours = if (mono) p.field to p.ink else null
        if (worker.isShutdown) return
        worker.execute {
            val l = loadApps(this, iconPx, colours)
            runOnUiThread { if (mine == turn && !isDestroyed) { apps = l; byKey = l.associateBy { it.key }
                if (!prefs.contains("slots") && l.isNotEmpty()) { slots = firstSlots(this, l); save() }
                show() } }
        }
    }

    private fun show() { board.show(slots, { byKey[it] }) { Cell(this, p.ink, iconPx) }; filter() }

    private fun filter() {
        found = search(apps.filter { it.key !in hidden }, query.text.toString()) { it.label }
        (grid.adapter as BaseAdapter).notifyDataSetChanged()
        val none = found.isEmpty() && query.text.isNotBlank(); nothing.visibility = if (none) View.VISIBLE else View.GONE; grid.visibility = if (none) View.GONE else View.VISIBLE
    }

    // ---- building the screen ----

    private fun round(colour: Int, r: Float) = GradientDrawable().apply { setColor(colour); cornerRadius = r * resources.displayMetrics.density }
    private fun tap(colour: Int, r: Float) = RippleDrawable(ColorStateList.valueOf(p.ink and 0x22FFFFFF), round(colour, r), round(Color.WHITE, r))
    private fun text(s: String, size: Float, colour: Int = p.ink) = TextView(this).apply { text = s; textSize = size; setTextColor(colour) }
    private fun glyph(id: Int, name: String, act: () -> Unit) = ImageView(this).apply {
        setImageResource(id); imageTintList = ColorStateList.valueOf(p.ink); contentDescription = name; scaleType = ImageView.ScaleType.CENTER
        background = tap(Color.TRANSPARENT, 24f); setOnClickListener { act() }
    }

    @SuppressLint("SetTextI18n")
    private fun build() {
        p = Palette(wantsDark()); window.setBackgroundDrawable(ColorDrawable(p.bg))
        root = Root(this, { Go.notifications(this) }, { query.setText(""); grid.setSelection(0) }, { hideKeyboard() })
        home = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setOnLongClickListener { settings(); true }; isHapticFeedbackEnabled = true }
        val head = FrameLayout(this)
        val time = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val clock = TextClock(this).apply {
            format12Hour = "h:mm"; format24Hour = "HH:mm"; textSize = 76f; typeface = Typeface.create("sans-serif-light", Typeface.NORMAL); setTextColor(p.ink)
            includeFontPadding = false; letterSpacing = -.03f; fontFeatureSettings = "tnum"; setOnClickListener { Go.alarms(context) }
        }
        val date = TextClock(this).apply {
            val f = android.text.format.DateFormat.getBestDateTimePattern(resources.configuration.locales[0], "EEEEdMMMM"); format12Hour = f; format24Hour = f
            textSize = 17f; setTextColor(p.soft); setPadding(dp(4f), dp(6f), dp(4f), dp(10f)); setOnClickListener { Go.calendar(context) }
        }
        time.addView(clock, WRAP_CONTENT, WRAP_CONTENT); time.addView(date, WRAP_CONTENT, WRAP_CONTENT)
        head.addView(time, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.START or Gravity.TOP).apply { marginStart = home.dp(24f); topMargin = home.dp(36f) })
        head.addView(glyph(if (p.dark) R.drawable.ic_sun else R.drawable.ic_moon, if (p.dark) t("Pakai tampilan terang", "Use light look") else t("Pakai tampilan gelap", "Use dark look")) { theme = if (p.dark) LIGHT else DARK; save(); recolour() },
            FrameLayout.LayoutParams(home.dp(48f), home.dp(48f), Gravity.END or Gravity.TOP).apply { marginEnd = home.dp(12f); topMargin = home.dp(12f) })
        home.addView(head, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        board = Board(this, { v -> v.app?.let { Go.open(v, it) } }, { menu(it, true) }) { a, b -> root.post { slots = Slots.swap(slots, a, b); save(); show() } }
        home.addView(board, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { marginStart = home.dp(12f); marginEnd = home.dp(12f) })
        val pill = text(t("Cari aplikasi", "Search apps"), 16f, p.soft).apply {
            gravity = Gravity.CENTER_VERTICAL; background = tap(p.field, 26f); setPadding(dp(20f), 0, dp(20f), 0); compoundDrawablePadding = dp(12f); lens(this)
            setOnClickListener { root.settle(true); typing() }
        }
        home.addView(pill, LinearLayout.LayoutParams(MATCH_PARENT, home.dp(52f)).apply { setMargins(home.dp(20f), home.dp(6f), home.dp(20f), home.dp(14f)) })

        query = EditText(this).apply {
            hint = t("Cari aplikasi", "Search apps"); setHintTextColor(p.soft); setTextColor(p.ink); textSize = 16f; background = round(p.field, 26f); setPadding(dp(20f), 0, dp(20f), 0); compoundDrawablePadding = dp(12f); lens(this)
            setSingleLine(); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS; imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(s: Editable?) = filter()
            })
            setOnEditorActionListener { v, _, e -> if (text.isNotBlank() && (e == null || e.action == android.view.KeyEvent.ACTION_DOWN)) found.firstOrNull()?.let { Go.open(v, it) } ?: Go.web(context, text.toString()); true }
        }
        grid = GridView(this).apply {
            numColumns = COLS; selector = ColorDrawable(Color.TRANSPARENT); isVerticalScrollBarEnabled = false; clipToPadding = false; stretchMode = GridView.STRETCH_COLUMN_WIDTH; overScrollMode = View.OVER_SCROLL_NEVER
            adapter = object : BaseAdapter() {
                override fun getCount() = found.size
                override fun getItem(i: Int) = found[i]
                override fun getItemId(i: Int) = i.toLong()
                override fun getView(i: Int, old: View?, parent: ViewGroup) = (old as? Cell ?: Cell(this@MainActivity, p.ink, iconPx).apply { layoutParams = android.widget.AbsListView.LayoutParams(MATCH_PARENT, dp(96f)) }).also { it.show(found[i]) }
            }
            setOnItemClickListener { _, v, _, _ -> (v as Cell).app?.let { Go.open(v, it) } }
            setOnItemLongClickListener { _, v, _, _ -> hideKeyboard(); menu(v as Cell, false); true }
        }
        nothing = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE
            addView(text(t("Tidak ada aplikasi dengan nama itu", "No app with that name"), 15f, p.soft).apply { setPadding(dp(20f), dp(20f), dp(20f), dp(8f)) })
            addView(row(t("Cari di web", "Search the web")) { Go.web(context, query.text.toString()) }); addView(row(t("Cari di Play Store", "Search Play Store")) { Go.store(context, query.text.toString()) }) }
        drawer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(p.bg); isClickable = true }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(query, LinearLayout.LayoutParams(0, home.dp(52f), 1f)); top.addView(glyph(R.drawable.ic_tune, t("Setelan", "Settings")) { hideKeyboard(); settings() }, LinearLayout.LayoutParams(home.dp(48f), home.dp(48f)).apply { marginStart = home.dp(4f) })
        drawer.addView(top, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(home.dp(20f), home.dp(10f), home.dp(12f), home.dp(8f)) })
        drawer.addView(grid, LinearLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)); drawer.addView(nothing, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        root.home = home; root.drawer = drawer; root.blocked = { overlay != null }
        root.listAtTop = { grid.visibility != View.VISIBLE || grid.childCount == 0 || grid.firstVisiblePosition == 0 && grid.getChildAt(0).top >= grid.paddingTop }
        root.addView(home, MATCH_PARENT, MATCH_PARENT); root.addView(drawer, MATCH_PARENT, MATCH_PARENT); drawer.visibility = View.INVISIBLE
        root.setOnApplyWindowInsetsListener { _, i ->
            val s = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()); val k = i.getInsets(WindowInsets.Type.ime()).bottom; bars = Rect(s.left, s.top, s.right, s.bottom)
            home.setPadding(s.left, s.top, s.right, s.bottom); drawer.setPadding(s.left, s.top, s.right, 0); grid.setPadding(home.dp(12f), 0, home.dp(12f), maxOf(s.bottom, k) + home.dp(12f)); WindowInsets.CONSUMED
        }
        setContentView(root); root.requestApplyInsets()
        val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (p.dark) 0 else light, light)
    }

    private fun lens(v: TextView) { val d = getDrawable(R.drawable.ic_search)!!.mutate(); d.setTint(p.soft); v.setCompoundDrawablesRelativeWithIntrinsicBounds(d, null, null, null) }
    private fun typing() { query.requestFocus(); query.post { getSystemService(InputMethodManager::class.java).showSoftInput(query, 0) } }
    private fun hideKeyboard() { getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(root.windowToken, 0); query.clearFocus() }

    // ---- menus ----

    private fun row(s: String, act: () -> Unit) = text(s, 16f).apply {
        gravity = Gravity.CENTER_VERTICAL; minHeight = dp(50f); setPadding(dp(20f), dp(8f), dp(20f), dp(8f)); maxLines = 2; ellipsize = TextUtils.TruncateAt.END; background = tap(Color.TRANSPARENT, 0f); setOnClickListener { act() }
    }

    private fun dismiss() { overlay?.let { root.removeView(it) }; overlay = null }

    /** A panel over everything; touching outside closes it. */
    private fun over(panel: View, at: FrameLayout.LayoutParams, scrim: Int) {
        dismiss(); overlay = FrameLayout(this).apply { setBackgroundColor(scrim); setOnClickListener { dismiss() }; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            addView(panel, at); alpha = 0f; animate().alpha(1f).duration = 110 }
        root.addView(overlay, MATCH_PARENT, MATCH_PARENT)
    }
    private fun panel() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = round(p.panel, 22f); clipToOutline = true; elevation = dp(8f).toFloat(); isClickable = true; setPadding(0, dp(8f), 0, dp(8f)) }

    private fun menu(v: Cell, onHome: Boolean) {
        val a = v.app ?: return; val m = panel()
        fun item(s: String, act: () -> Unit) = m.addView(row(s) { dismiss(); act() }, MATCH_PARENT, WRAP_CONTENT)
        m.addView(text(a.label, 13f, p.soft).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(dp(20f), dp(8f), dp(20f), dp(6f)) })
        quickActions(this, a).forEach { s -> item((s.shortLabel ?: s.id).toString()) { Go.open(this, s) } }
        if (onHome) item(t("Lepas dari layar utama", "Remove from Home")) { slots = Slots.remove(slots) { it == a.key }; save(); show() }
        else {
            if (a.key !in slots) item(t("Taruh di layar utama", "Add to Home")) { Slots.add(slots, a.key) { it in byKey }?.let { slots = it; save(); show(); say(t("Ditaruh di layar utama", "Added to Home")) } ?: say(t("Layar utama penuh", "Home is full")) }
            item(t("Sembunyikan dari daftar", "Hide from list")) { hidden = hidden + a.key; save(); filter(); say(t("Tampilkan lagi lewat Setelan", "Show it again in Settings")) }
        }
        item(t("Info aplikasi", "App info")) { Go.info(this, a) }
        if (!a.system && !a.twin) item(t("Copot", "Uninstall")) { Go.uninstall(this, a.pkg) }
        val w = root.dp(232f); m.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        val r = root.boundsOf(v); val gap = root.dp(4f); val h = m.measuredHeight; val low = root.height - bars.bottom - gap
        val y = (if (r.top - h - gap > bars.top) r.top - h - gap else r.bottom + gap).coerceAtMost(low - h).coerceAtLeast(bars.top)
        val x = (r.centerX() - w / 2).coerceIn(root.dp(12f), root.width - w - root.dp(12f))
        over(m, FrameLayout.LayoutParams(w, WRAP_CONTENT, Gravity.TOP or Gravity.LEFT).apply { leftMargin = x; topMargin = y }, p.scrim)
    }

    private fun choice(title: String, names: List<String>, now: Int, pick: (Int) -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(20f), dp(8f), dp(20f), dp(12f)); addView(text(title, 14f, p.soft).apply { setPadding(0, 0, 0, dp(8f)) })
        addView(LinearLayout(context).apply { names.forEachIndexed { i, n ->
            addView(text(n, 15f, if (i == now) p.bg else p.ink).apply { gravity = Gravity.CENTER; background = tap(if (i == now) p.ink else p.field, 22f); isSelected = i == now; setOnClickListener { if (i != now) pick(i) } }, LinearLayout.LayoutParams(0, dp(44f), 1f).apply { if (i > 0) marginStart = dp(8f) })
        } })
    }

    private fun settings() {
        val m = panel(); m.setPadding(0, m.dp(20f), 0, m.dp(12f))
        m.addView(choice(t("Tampilan", "Look"), listOf(t("Otomatis", "Auto"), t("Terang", "Light"), t("Gelap", "Dark")), theme) { theme = it; save(); recolour(); settings() })
        m.addView(choice(t("Ikon", "Icons"), listOf(t("Berwarna", "Colour"), t("Satu warna", "One colour")), if (mono) 1 else 0) { mono = it == 1; save(); reload(); settings() })
        if (hidden.isNotEmpty()) m.addView(row(t("Tampilkan ${hidden.size} aplikasi tersembunyi", "Show ${hidden.size} hidden apps")) { hidden = emptySet(); save(); filter(); dismiss() })
        m.addView(row(if (isHome()) t("Ganti launcher utama", "Change default launcher") else t("Jadikan launcher utama", "Make this the default launcher")) { dismiss(); askHome() })
        over(m, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM).apply { setMargins(root.dp(12f), 0, root.dp(12f), bars.bottom + root.dp(12f)) }, p.scrim)
    }

    @Suppress("DEPRECATION")
    private fun askHome() {
        if (isHome()) { Go.homeApp(this); return }
        runCatching { startActivityForResult(getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME), 1) }.onFailure { Go.homeApp(this) }
    }
}
