package com.somethinglite.launcher

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import android.util.Log
import android.view.View
import android.widget.Toast
import java.util.Locale

const val TAG = "SomethingLite"

fun t(id: String, en: String) = if (Locale.getDefault().language.let { it == "in" || it == "id" }) id else en

/** [twin] marks the second copy of an app that is installed twice ("dual apps"); it lives under another [user]. */
class App(val component: ComponentName, val label: String, val icon: Bitmap, val system: Boolean, val user: UserHandle, val twin: Boolean, serial: Long) {
    val key: String = appKey(component.flattenToShortString(), if (twin) serial else null)
    val pkg: String get() = component.packageName
}

fun launcherApps(c: Context): LauncherApps = c.getSystemService(LauncherApps::class.java)

/** The app's own icon. Some phone makers hand launchers a pre-cut bitmap instead, which cannot be recoloured. */
private fun rawIcon(c: Context, a: LauncherActivityInfo): Drawable {
    val given = a.getIcon(480); if (given is AdaptiveIconDrawable) return given
    val id = a.activityInfo.iconResource
    val own = if (id == 0) null else runCatching { c.packageManager.getResourcesForApplication(a.applicationInfo).getDrawableForDensity(id, 480, null) }.getOrNull()
    return own as? AdaptiveIconDrawable ?: given ?: c.packageManager.defaultActivityIcon
}

/** Slow (draws every icon): call off the main thread. [mono] is background and mark colour, or null for the app's own colours. */
fun loadApps(c: Context, px: Int, mono: Pair<Int, Int>?): List<App> {
    val la = launcherApps(c); val me = Process.myUserHandle(); val users = c.getSystemService(UserManager::class.java)
    // The second space also carries copies of system apps; only what the user put there is worth an icon.
    val twins = runCatching { la.profiles }.getOrDefault(emptyList()).filter { it != me }.flatMap { u -> runCatching { la.getActivityList(null, u) }.getOrDefault(emptyList()) }.filter { it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
    return (la.getActivityList(null, me) + twins).filter { it.applicationInfo.packageName != c.packageName }
    .mapNotNull { a ->
        runCatching {
            val icon = runCatching { Icons.render(rawIcon(c, a), px, mono) }.getOrElse { Log.w(TAG, "plain icon for ${a.componentName}", it); Icons.render(c.packageManager.defaultActivityIcon, px, mono) }
            val twin = a.user != me; if (twin) Icons.badge(icon)
            App(a.componentName, a.label.toString() + if (twin) " 2" else "", icon, a.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0, a.user, twin, users.getSerialNumberForUser(a.user))
        }
            .onFailure { Log.w(TAG, "skipping ${a.componentName}", it) }.getOrNull()
    }.sortedBy { plain(it.label) }
}

/** What a new Home starts with: phone, messages, browser and camera in the dock, then common apps that are installed. */
fun firstSlots(c: Context, apps: List<App>): List<String> {
    fun of(i: Intent): App? { val r = c.packageManager.resolveActivity(i, 0)?.activityInfo ?: return null; val mine = apps.filter { it.pkg == r.packageName }; return mine.firstOrNull { it.component.className == r.name } ?: mine.firstOrNull() }
    val dock = listOf(
        of(Intent(Intent.ACTION_DIAL)), apps.firstOrNull { it.pkg == Telephony.Sms.getDefaultSmsPackage(c) },
        of(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))), of(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
    ).map { it?.key.orEmpty() }
    val grid = listOf("com.google.android.youtube", "com.ss.android.ugc.trill", "com.instagram.android", "com.shopee.id", "com.whatsapp", "com.miui.gallery", "com.google.android.apps.maps", "com.google.android.gm", "com.android.vending", "com.android.settings")
        .mapNotNull { p -> apps.firstOrNull { it.pkg == p }?.key }.filter { it !in dock }.take(GRID)
    // Bottom rows fill first, where a thumb reaches.
    val rows = (grid.size + COLS - 1) / COLS
    return List(GRID) { grid.getOrElse(it - (ROWS - rows) * COLS) { "" } } + dock
}

/** Quick actions an app offers on long press; Android only tells the default Home app. */
fun quickActions(c: Context, a: App): List<ShortcutInfo> {
    val la = launcherApps(c); if (!la.hasShortcutHostPermission()) return emptyList()
    val q = LauncherApps.ShortcutQuery().setPackage(a.pkg).setActivity(a.component).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
    return runCatching { la.getShortcuts(q, a.user) }.getOrNull().orEmpty().filter { it.isEnabled }.sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank })).take(3)
}

object Go {
    fun open(v: View, a: App) {
        val o = ActivityOptions.makeScaleUpAnimation(v, 0, 0, v.width, v.height).toBundle()
        runCatching { launcherApps(v.context).startMainActivity(a.component, a.user, null, o) }
            .onFailure { Log.w(TAG, "cannot open ${a.key}", it); Toast.makeText(v.context, t("Tidak bisa membuka ${a.label}", "Can't open ${a.label}"), Toast.LENGTH_SHORT).show() }
    }
    fun open(c: Context, s: ShortcutInfo) { runCatching { launcherApps(c).startShortcut(s, null, null) }.onFailure { Log.w(TAG, "cannot open shortcut", it) } }
    private fun start(c: Context, i: Intent) = runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { Log.w(TAG, "cannot start $i: $it") }.isSuccess
    fun info(c: Context, a: App) { runCatching { launcherApps(c).startAppDetailsActivity(a.component, a.user, null, null) }.onFailure { Log.w(TAG, "no details for ${a.key}", it) } }
    fun uninstall(c: Context, pkg: String) = start(c, Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")))
    fun homeApp(c: Context) = start(c, Intent(Settings.ACTION_HOME_SETTINGS)) || start(c, Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    fun alarms(c: Context) = start(c, Intent(AlarmClock.ACTION_SHOW_ALARMS))
    fun calendar(c: Context) = start(c, Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(System.currentTimeMillis().toString()).build()))
    fun web(c: Context, q: String) = start(c, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search").buildUpon().appendQueryParameter("q", q).build()))
    fun store(c: Context, q: String) = start(c, Intent(Intent.ACTION_VIEW, Uri.parse("market://search").buildUpon().appendQueryParameter("q", q).build()))

    /** Hidden in the public API, but every launcher needs it and Android lets EXPAND_STATUS_BAR holders call it. */
    @SuppressLint("WrongConstant", "PrivateApi")
    fun notifications(c: Context) { runCatching { Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(c.getSystemService("statusbar")) }.onFailure { Log.w(TAG, "no notification panel", it) } }
}
