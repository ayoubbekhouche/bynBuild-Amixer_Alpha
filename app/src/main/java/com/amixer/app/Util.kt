package com.amixer.app

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.InvocationTargetException
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()

object Bg { val io = Executors.newSingleThreadExecutor() }

// ───────────── Strings (Arabic / English) ─────────────
object Str {
    @Volatile var isAr = false
    fun t(k: String): String = (if (isAr) AR else EN)[k] ?: EN[k] ?: k

    private val EN = mapOf(
        "tab_mixer" to "Mixer", "tab_setup" to "Permissions", "tab_style" to "Style",
        "output" to "Output device", "dev_speaker" to "Phone speaker", "dev_earpiece" to "Earpiece",
        "dev_wired" to "Wired headphones", "dev_usb" to "USB audio", "dev_bt" to "Bluetooth", "dev_hdmi" to "HDMI",
        "volumes" to "Volumes", "media" to "Media", "ring" to "Ringtone", "notif" to "Notifications",
        "alarm" to "Alarm", "call" to "Calls",
        "apps" to "Active apps", "no_apps" to "No app is playing sound right now.",
        "apps_need_shizuku" to "Per-app volume needs Shizuku permission.",
        "apps_note" to "Android lets Amixer set an app's level but not read it back, so sliders show your last setting.",
        "apps_err" to "Per-app control problem", "current_app" to "Current app",
        "setup_title" to "Permissions & background", "grant_all" to "Grant all permissions",
        "grant" to "Grant", "granted" to "Granted", "missing" to "Not granted",
        "p_shizuku" to "Shizuku access", "p_notif" to "Notifications", "p_battery" to "Unrestricted battery",
        "p_overlay" to "Draw over other apps", "p_access" to "Volume-key service",
        "p_secure" to "Secure settings", "p_dnd" to "Do Not Disturb access",
        "svc_on" to "Keep Amixer running in the background", "log_title" to "Result",
        "shizuku_hint" to "Start Shizuku, allow Amixer, then tap Grant all permissions.",
        "language" to "Language", "theme" to "Theme", "system" to "System", "dark" to "Dark", "light" to "Light",
        "bar_color" to "Bar color", "hex" to "Hex color", "panel_side" to "Panel side", "left" to "Left", "right" to "Right",
        "hide_after" to "Hide after", "sec" to "s", "replace" to "Replace the system volume panel",
        "replace_desc" to "Takes over the volume keys through the accessibility service.",
        "auto_show" to "Show the panel on any volume change", "preview" to "Preview panel",
        "overlay_needed" to "Allow \"draw over other apps\" first.", "notif_text" to "Amixer is running",
        "red" to "Red", "green" to "Green", "blue" to "Blue", "colors" to "Panel & colors", "behavior" to "Behavior"
    )

    private val AR = mapOf(
        "tab_mixer" to "المازج", "tab_setup" to "الصلاحيات", "tab_style" to "المظهر",
        "output" to "جهاز الإخراج", "dev_speaker" to "سماعة الهاتف", "dev_earpiece" to "سماعة الأذن",
        "dev_wired" to "سماعات سلكية", "dev_usb" to "صوت USB", "dev_bt" to "بلوتوث", "dev_hdmi" to "HDMI",
        "volumes" to "مستويات الصوت", "media" to "الوسائط", "ring" to "الرنين", "notif" to "الإشعارات",
        "alarm" to "المنبه", "call" to "المكالمات",
        "apps" to "التطبيقات النشطة", "no_apps" to "لا يوجد تطبيق يشغّل صوتًا الآن.",
        "apps_need_shizuku" to "التحكم بصوت كل تطبيق يحتاج صلاحية Shizuku.",
        "apps_note" to "يسمح أندرويد لـ Amixer بتعيين مستوى كل تطبيق دون قراءته، لذلك تعرض الأشرطة آخر قيمة ضبطتها.",
        "apps_err" to "مشكلة في التحكم بصوت التطبيقات", "current_app" to "التطبيق الحالي",
        "setup_title" to "الصلاحيات والعمل في الخلفية", "grant_all" to "منح كل الصلاحيات",
        "grant" to "منح", "granted" to "ممنوحة", "missing" to "غير ممنوحة",
        "p_shizuku" to "صلاحية Shizuku", "p_notif" to "الإشعارات", "p_battery" to "استثناء البطارية",
        "p_overlay" to "العرض فوق التطبيقات", "p_access" to "خدمة أزرار الصوت",
        "p_secure" to "إعدادات النظام الآمنة", "p_dnd" to "الوصول إلى عدم الإزعاج",
        "svc_on" to "إبقاء Amixer يعمل في الخلفية", "log_title" to "النتيجة",
        "shizuku_hint" to "شغّل Shizuku وامنح Amixer الإذن ثم اضغط «منح كل الصلاحيات».",
        "language" to "اللغة", "theme" to "المظهر", "system" to "النظام", "dark" to "مظلم", "light" to "فاتح",
        "bar_color" to "لون الشريط", "hex" to "رمز اللون", "panel_side" to "مكان الشريط", "left" to "يسار", "right" to "يمين",
        "hide_after" to "الإخفاء بعد", "sec" to "ث", "replace" to "استبدال شريط الصوت الافتراضي",
        "replace_desc" to "يلتقط أزرار الصوت عبر خدمة إمكانية الوصول.",
        "auto_show" to "إظهار الشريط عند أي تغيير في الصوت", "preview" to "معاينة الشريط",
        "overlay_needed" to "اسمح أولًا بالعرض فوق التطبيقات.", "notif_text" to "Amixer يعمل",
        "red" to "أحمر", "green" to "أخضر", "blue" to "أزرق", "colors" to "الشريط والألوان", "behavior" to "السلوك"
    )
}

// ───────────── Preferences ─────────────
object Prefs {
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("amixer", Context.MODE_PRIVATE)
    fun str(c: Context, k: String, d: String): String = sp(c).getString(k, d) ?: d
    fun setStr(c: Context, k: String, v: String) { sp(c).edit().putString(k, v).apply() }
    fun int(c: Context, k: String, d: Int): Int = sp(c).getInt(k, d)
    fun setInt(c: Context, k: String, v: Int) { sp(c).edit().putInt(k, v).apply() }
    fun float(c: Context, k: String, d: Float): Float = sp(c).getFloat(k, d)
    fun setFloat(c: Context, k: String, v: Float) { sp(c).edit().putFloat(k, v).apply() }
    fun bool(c: Context, k: String, d: Boolean): Boolean = sp(c).getBoolean(k, d)
    fun setBool(c: Context, k: String, v: Boolean) { sp(c).edit().putBoolean(k, v).apply() }

    fun arabic(c: Context): Boolean {
        val l = str(c, "lang", "system")
        return if (l == "system") Locale.getDefault().language == "ar" else l == "ar"
    }

    fun dark(c: Context): Boolean = when (str(c, "theme", "system")) {
        "dark" -> true
        "light" -> false
        else -> (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    fun barColor(c: Context): Int = int(c, "bar", 0xFF8E6CFF.toInt())
    fun hideMs(c: Context): Long = (float(c, "hide", 3f) * 1000).toLong()
}

// ───────────── Shizuku shell ─────────────
object Sh {
    fun running(): Boolean = try { Shizuku.pingBinder() } catch (_: Throwable) { false }

    fun ready(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun request(code: Int) {
        try {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(code)
            }
        } catch (_: Throwable) { }
    }

    private fun newProcess(cmd: Array<String>): Process {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
        m.isAccessible = true
        try {
            return m.invoke(null, cmd, null, null) as Process
        } catch (e: InvocationTargetException) {
            throw (e.targetException ?: e)
        }
    }

    fun run(command: String): Pair<Int, String> {
        return try {
            val p = newProcess(arrayOf("sh", "-c", command))
            val out = p.inputStream.bufferedReader().readText()
            val err = p.errorStream.bufferedReader().readText()
            val code = p.waitFor()
            code to (if (code == 0) out else err.ifBlank { out }).trim()
        } catch (t: Throwable) {
            -1 to (t.message ?: t.toString())
        }
    }
}

// ───────────── System audio streams ─────────────
object Aud {
    class StreamDef(val id: Int, val key: String, val icon: String)

    val STREAMS = listOf(
        StreamDef(AudioManager.STREAM_MUSIC, "media", "🎵"),
        StreamDef(AudioManager.STREAM_VOICE_CALL, "call", "📞"),
        StreamDef(AudioManager.STREAM_RING, "ring", "🔔"),
        StreamDef(AudioManager.STREAM_NOTIFICATION, "notif", "💬"),
        StreamDef(AudioManager.STREAM_ALARM, "alarm", "⏰")
    )

    fun am(c: Context): AudioManager = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private fun range(a: AudioManager, id: Int): Pair<Int, Int> {
        val max = a.getStreamMaxVolume(id)
        val min = if (Build.VERSION.SDK_INT >= 28) a.getStreamMinVolume(id) else 0
        return min to max
    }

    fun fraction(c: Context, id: Int): Float {
        val a = am(c)
        val (mn, mx) = range(a, id)
        return if (mx <= mn) 0f else ((a.getStreamVolume(id) - mn).toFloat() / (mx - mn)).coerceIn(0f, 1f)
    }

    fun setFraction(c: Context, id: Int, f: Float) {
        val a = am(c)
        val (mn, mx) = range(a, id)
        val idx = (mn + f * (mx - mn)).roundToInt().coerceIn(mn, mx)
        if (a.getStreamVolume(id) == idx) return
        try { a.setStreamVolume(id, idx, 0) } catch (_: Throwable) { }
        if (a.getStreamVolume(id) != idx && Sh.ready()) {
            Bg.io.execute { Sh.run("cmd media_session volume --stream $id --set $idx") }
        }
    }

    fun adjust(c: Context, id: Int, up: Boolean) {
        val a = am(c)
        val before = a.getStreamVolume(id)
        try {
            a.adjustStreamVolume(id, if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
        } catch (_: Throwable) { }
        if (a.getStreamVolume(id) == before && Sh.ready()) {
            val (mn, mx) = range(a, id)
            val target = (before + if (up) 1 else -1).coerceIn(mn, mx)
            if (target != before) Bg.io.execute { Sh.run("cmd media_session volume --stream $id --set $target") }
        }
    }

    fun primaryStream(c: Context): Int {
        val m = am(c).mode
        return if (m == AudioManager.MODE_IN_CALL || m == AudioManager.MODE_IN_COMMUNICATION)
            AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_MUSIC
    }

    // Active output route: phone, wired, USB, HDMI or any Bluetooth device.
    fun output(c: Context): String {
        val devs = am(c).getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        fun find(vararg types: Int) = devs.firstOrNull { it.type in types }
        find(8, 7, 23, 26, 27, 30)?.let { return "🎧 " + Str.t("dev_bt") + " · " + it.productName.toString() }
        find(22, 11, 12)?.let { return "🎧 " + Str.t("dev_usb") + " · " + it.productName.toString() }
        find(3, 4, 5, 6, 19)?.let { return "🎧 " + Str.t("dev_wired") }
        find(9, 10)?.let { return "📺 " + Str.t("dev_hdmi") }
        find(2)?.let { return "📱 " + Str.t("dev_speaker") }
        find(1)?.let { return "📱 " + Str.t("dev_earpiece") }
        return "📱 " + Str.t("dev_speaker")
    }
}

// ───────────── Per-app volume (privileged, through Shizuku) ─────────────
class AppAudio(val pkg: String, val label: String, val uid: Int)

object PerApp {
    @Volatile var lastError: String? = null
    private var bypassed = false
    private var svc: Any? = null
    private var getConfigs: java.lang.reflect.Method? = null

    private fun ensure(): Boolean {
        if (!bypassed) {
            bypassed = true
            try { HiddenApiBypass.addHiddenApiExemptions("L") } catch (_: Throwable) { }
        }
        if (svc != null && getConfigs != null) return true
        return try {
            val binder = SystemServiceHelper.getSystemService("audio") ?: return false
            val wrapped = ShizukuBinderWrapper(binder)
            val stub = Class.forName("android.media.IAudioService\$Stub")
            svc = stub.getMethod("asInterface", IBinder::class.java).invoke(null, wrapped)
            getConfigs = Class.forName("android.media.IAudioService").getMethod("getActivePlaybackConfigurations")
            true
        } catch (t: Throwable) {
            lastError = (t.cause ?: t).toString()
            false
        }
    }

    private fun configs(): List<Any> {
        if (!Sh.ready() || !ensure()) return emptyList()
        return try {
            (getConfigs!!.invoke(svc) as? List<*>)?.filterNotNull() ?: emptyList()
        } catch (t: Throwable) {
            svc = null
            lastError = (t.cause ?: t).toString()
            emptyList()
        }
    }

    private fun call(o: Any, name: String): Any? = try {
        val m = o.javaClass.getMethod(name)
        m.isAccessible = true
        m.invoke(o)
    } catch (_: Throwable) { null }

    private fun uidOf(conf: Any): Int = (call(conf, "getClientUid") as? Int) ?: -1
    private fun stateOf(conf: Any): Int = (call(conf, "getPlayerState") as? Int) ?: -1

    private fun proxyOf(conf: Any): Any? = call(conf, "getPlayerProxy") ?: try {
        val f = conf.javaClass.getDeclaredField("mIPlayerShell")
        f.isAccessible = true
        f.get(conf)
    } catch (_: Throwable) { null }

    private fun invokeSetVolume(target: Any, vol: Float): Boolean {
        val all = target.javaClass.methods.toList() + target.javaClass.declaredMethods.toList()
        for (m in all) {
            if (m.name == "setVolume" && m.parameterTypes.size == 1 && m.parameterTypes[0] == Float::class.javaPrimitiveType) {
                return try {
                    m.isAccessible = true
                    m.invoke(target, vol)
                    true
                } catch (t: Throwable) {
                    lastError = (t.cause ?: t).toString()
                    false
                }
            }
        }
        lastError = "setVolume not found"
        return false
    }

    private fun pkgOf(c: Context, uid: Int): String? =
        c.packageManager.getPackagesForUid(uid)?.firstOrNull()

    fun activeApps(c: Context): List<AppAudio> {
        val pm = c.packageManager
        val seen = LinkedHashMap<String, AppAudio>()
        for (conf in configs()) {
            val st = stateOf(conf)
            if (st != 2 && st != -1) continue
            val uid = uidOf(conf)
            if (uid < 10000) continue
            val pkg = pkgOf(c, uid) ?: continue
            if (pkg == c.packageName || seen.containsKey(pkg)) continue
            val label = try { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (_: Throwable) { pkg }
            seen[pkg] = AppAudio(pkg, label, uid)
        }
        val fg = KeyService.foreground
        return seen.values.sortedBy { if (it.pkg == fg) 0 else 1 }
    }

    // Foreground app: from the accessibility service, or from Shizuku when it is not running.
    fun foregroundPkg(c: Context): String? {
        KeyService.foreground?.let { return it }
        if (!Sh.ready()) return null
        val (code, out) = Sh.run("dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity' | head -n 1")
        if (code != 0) return null
        return Regex("""\bu\d+\s+([A-Za-z0-9_.]+)/""").find(out)?.groupValues?.get(1)
    }

    // Apps shown in the floating panel: the app you are inside + every app playing sound.
    fun panelApps(c: Context): List<AppAudio> {
        val active = activeApps(c)
        val fg = foregroundPkg(c) ?: return active
        if (fg == c.packageName || active.any { it.pkg == fg }) return active
        if (fg == "android" || fg == "com.android.systemui") return active
        val pm = c.packageManager
        val home = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
        if (fg == home) return active
        return try {
            val label = pm.getApplicationLabel(pm.getApplicationInfo(fg, 0)).toString()
            listOf(AppAudio(fg, label, pm.getPackageUid(fg, 0))) + active
        } catch (_: Throwable) { active }
    }

    fun setVolume(c: Context, pkg: String, vol: Float): Boolean {
        val uid = try { c.packageManager.getPackageUid(pkg, 0) } catch (_: Throwable) { return false }
        var ok = false
        for (conf in configs()) {
            if (uidOf(conf) != uid) continue
            val target = proxyOf(conf) ?: continue
            if (invokeSetVolume(target, vol)) ok = true
        }
        return ok
    }

    // Re-applies the levels you saved every time an app starts a new player.
    fun applySaved(c: Context) {
        for (conf in configs()) {
            val uid = uidOf(conf)
            if (uid < 10000) continue
            val pkg = pkgOf(c, uid) ?: continue
            val v = Prefs.float(c, "av_$pkg", -1f)
            if (v < 0f || v >= 1f) continue
            val target = proxyOf(conf) ?: continue
            invokeSetVolume(target, v)
        }
    }
}

// ───────────── Accessibility service helper (works without opening the app) ─────────────
object Access {
    private fun comp(c: Context) = ComponentName(c, KeyService::class.java).flattenToString()

    fun isOn(c: Context): Boolean {
        val cur = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        return cur.split(':').contains(comp(c))
    }

    fun enable(c: Context): Boolean {
        if (isOn(c)) return true
        val cur = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        val n = if (cur.isBlank()) comp(c) else cur + ":" + comp(c)
        return try {
            Settings.Secure.putString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, n) &&
                Settings.Secure.putString(c.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, "1")
        } catch (_: Throwable) { false }
    }

    // Runs every time the background service starts, so nothing needs to be opened by hand.
    fun autoSetup(c: Context) {
        if (!Sh.ready()) return
        val p = c.packageName
        if (c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) {
            Sh.run("pm grant $p android.permission.WRITE_SECURE_SETTINGS")
        }
        if (!Settings.canDrawOverlays(c)) Sh.run("appops set $p SYSTEM_ALERT_WINDOW allow")
        if (Prefs.bool(c, "replace", true) && !isOn(c)) enable(c)
    }
}
