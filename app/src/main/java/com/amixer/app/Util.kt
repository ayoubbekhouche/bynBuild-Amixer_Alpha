package com.amixer.app

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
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
        "apps_note" to "App levels are remembered separately for the phone and for headphones. Android lets Amixer set a level but not read it back, so sliders show your last setting.",
        "apps_err" to "Per-app control problem", "current_app" to "Current app",
        "setup_title" to "Permissions & background", "grant_all" to "Grant all permissions",
        "grant" to "Grant", "granted" to "Granted", "missing" to "Not granted",
        "p_shizuku" to "Shizuku access", "p_notif" to "Notifications", "p_battery" to "Unrestricted battery",
        "p_overlay" to "Draw over other apps", "p_access" to "Volume-key service",
        "p_secure" to "Secure settings", "p_dnd" to "Do Not Disturb access",
        "svc_on" to "Keep Amixer running in the background", "log_title" to "Result",
        "shizuku_hint" to "Start Shizuku, allow Amixer, then tap Grant all permissions.",
        "language" to "Language", "theme" to "Theme", "system" to "System", "dark" to "Dark", "light" to "Light",
        "bar_size" to "Volume bar size", "size_very_small" to "Very small", "size_small" to "Small", "size_medium" to "Medium", "size_large" to "Large", "size_very_large" to "Very large",
        "bar_color" to "Bar color", "hex" to "Hex color", "panel_side" to "Panel side", "left" to "Left", "right" to "Right",
        "hide_after" to "Hide after", "sec" to "s", "replace" to "Replace the system volume panel",
        "replace_desc" to "Takes over the volume keys through the accessibility service.",
        "auto_show" to "Show the panel on any volume change", "preview" to "Preview panel",
        "overlay_needed" to "Allow \"draw over other apps\" first.", "notif_text" to "Amixer is running",
        "red" to "Red", "green" to "Green", "blue" to "Blue", "colors" to "Panel & colors", "behavior" to "Behavior",
        "playing_on" to "Playing %1 on", "audio_output" to "Audio output", "ring_muted" to "Unavailable because ring is muted",
        "done" to "Done", "settings" to "Settings", "out_switch" to "Output device", "sound_settings" to "Sound settings",
        "reset_apps" to "Reset app volumes", "default" to "Default"
    )

    private val AR = mapOf(
        "tab_mixer" to "المازج", "tab_setup" to "الصلاحيات", "tab_style" to "المظهر",
        "output" to "جهاز الإخراج", "dev_speaker" to "سماعة الهاتف", "dev_earpiece" to "سماعة الأذن",
        "dev_wired" to "سماعات سلكية", "dev_usb" to "صوت USB", "dev_bt" to "بلوتوث", "dev_hdmi" to "HDMI",
        "volumes" to "مستويات الصوت", "media" to "الوسائط", "ring" to "الرنين", "notif" to "الإشعارات",
        "alarm" to "المنبه", "call" to "المكالمات",
        "apps" to "التطبيقات النشطة", "no_apps" to "لا يوجد تطبيق يشغّل صوتًا الآن.",
        "apps_need_shizuku" to "التحكم بصوت كل تطبيق يحتاج صلاحية Shizuku.",
        "apps_note" to "تُحفظ مستويات التطبيقات بشكل منفصل لسماعة الهاتف وللسماعات الخارجية. يسمح أندرويد بتعيين المستوى دون قراءته، لذلك تعرض الأشرطة آخر قيمة ضبطتها.",
        "apps_err" to "مشكلة في التحكم بصوت التطبيقات", "current_app" to "التطبيق الحالي",
        "setup_title" to "الصلاحيات والعمل في الخلفية", "grant_all" to "منح كل الصلاحيات",
        "grant" to "منح", "granted" to "ممنوحة", "missing" to "غير ممنوحة",
        "p_shizuku" to "صلاحية Shizuku", "p_notif" to "الإشعارات", "p_battery" to "استثناء البطارية",
        "p_overlay" to "العرض فوق التطبيقات", "p_access" to "خدمة أزرار الصوت",
        "p_secure" to "إعدادات النظام الآمنة", "p_dnd" to "الوصول إلى عدم الإزعاج",
        "svc_on" to "إبقاء Amixer يعمل في الخلفية", "log_title" to "النتيجة",
        "shizuku_hint" to "شغّل Shizuku وامنح Amixer الإذن ثم اضغط «منح كل الصلاحيات».",
        "language" to "اللغة", "theme" to "المظهر", "system" to "النظام", "dark" to "مظلم", "light" to "فاتح",
        "bar_size" to "حجم شريط الصوت", "size_very_small" to "صغير جداً", "size_small" to "صغير", "size_medium" to "متوسط", "size_large" to "كبير", "size_very_large" to "كبير جداً",
        "bar_color" to "لون الشريط", "hex" to "رمز اللون", "panel_side" to "مكان الشريط", "left" to "يسار", "right" to "يمين",
        "hide_after" to "الإخفاء بعد", "sec" to "ث", "replace" to "استبدال شريط الصوت الافتراضي",
        "replace_desc" to "يلتقط أزرار الصوت عبر خدمة إمكانية الوصول.",
        "auto_show" to "إظهار الشريط عند أي تغيير في الصوت", "preview" to "معاينة الشريط",
        "overlay_needed" to "اسمح أولًا بالعرض فوق التطبيقات.", "notif_text" to "Amixer يعمل",
        "red" to "أحمر", "green" to "أخضر", "blue" to "أزرق", "colors" to "الشريط والألوان", "behavior" to "السلوك",
        "playing_on" to "يتم تشغيل %1 على", "audio_output" to "إخراج الصوت", "ring_muted" to "غير متاح لأن الرنين صامت",
        "done" to "تم", "settings" to "الإعدادات", "out_switch" to "مخرج الصوت", "sound_settings" to "إعدادات الصوت",
        "reset_apps" to "إعادة ضبط صوت التطبيقات", "default" to "افتراضي"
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

    fun bar(c: Context): Int = int(c, "bar2", 0)
    fun setBar(c: Context, v: Int) { setInt(c, "bar2", v) }
    fun has(c: Context, k: String): Boolean = sp(c).contains(k)
    fun removePrefix(c: Context, prefix: String) {
        val s = sp(c)
        val e = s.edit()
        s.all.keys.filter { it.startsWith(prefix) }.forEach { e.remove(it) }
        e.apply()
    }
    fun hideMs(c: Context): Long = (float(c, "hide", 3f) * 1000).toLong()
}


// ───────────── Android 17 style palette ─────────────
object Pal {
    class P(val sheet: Int, val fill: Int, val onFill: Int, val track: Int, val onTrack: Int, val label: Int, val muted: Int)

    private fun lum(c: Int): Double = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0

    fun defaultFill(dark: Boolean): Int = if (dark) 0xFFA9C2FF.toInt() else 0xFF465C90.toInt()

    fun of(dark: Boolean, custom: Int = 0): P {
        val fill = if (custom == 0) defaultFill(dark) else custom
        val onFill = when {
            custom == 0 -> if (dark) 0xFF0E2A5E.toInt() else 0xFFFFFFFF.toInt()
            lum(fill) > 0.6 -> 0xFF1B1730.toInt()
            else -> Color.WHITE
        }
        return if (dark) P(0xF01B1F2E.toInt(), fill, onFill, 0xFF2E3447.toInt(), 0xFFC3D0F5.toInt(), 0xFFE3E8F7.toInt(), 0xB3E3E8F7.toInt())
        else P(0xF0CBD5EA.toInt(), fill, onFill, 0xFFF2F4FB.toInt(), 0xFF465C90.toInt(), 0xFF1D2433.toInt(), 0xB31D2433.toInt())
    }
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

// ───────────── Output route (phone speaker / headphones) ─────────────
data class Route(val kind: String, val name: String) {
    val isPhone: Boolean get() = kind == "speaker" || kind == "earpiece" || kind == "hdmi"
    val profile: String get() = if (kind == "bt" || kind == "wired" || kind == "usb") "head" else "phone"
    fun title(): String = when (kind) {
        "bt" -> "🎧 " + Str.t("dev_bt") + (if (name.isNotBlank()) " · $name" else "")
        "usb" -> "🎧 " + Str.t("dev_usb") + (if (name.isNotBlank()) " · $name" else "")
        "wired" -> "🎧 " + Str.t("dev_wired")
        "hdmi" -> "📺 " + Str.t("dev_hdmi")
        "earpiece" -> "📱 " + Str.t("dev_earpiece")
        else -> "📱 " + Str.t("dev_speaker")
    }
}

// ───────────── System audio streams ─────────────
object Aud {
    class StreamDef(val id: Int, val key: String, val icon: Int)

    val STREAMS = listOf(
        StreamDef(AudioManager.STREAM_MUSIC, "media", R.drawable.ic_music),
        StreamDef(AudioManager.STREAM_VOICE_CALL, "call", R.drawable.ic_call),
        StreamDef(AudioManager.STREAM_RING, "ring", R.drawable.ic_ring),
        StreamDef(AudioManager.STREAM_NOTIFICATION, "notif", R.drawable.ic_bell),
        StreamDef(AudioManager.STREAM_ALARM, "alarm", R.drawable.ic_alarm)
    )

    fun am(c: Context): AudioManager = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun iconRes(s: StreamDef, ringer: Int): Int =
        if (s.id == AudioManager.STREAM_RING) when (ringer) {
            AudioManager.RINGER_MODE_VIBRATE -> R.drawable.ic_vibrate
            AudioManager.RINGER_MODE_SILENT -> R.drawable.ic_volume_off
            else -> R.drawable.ic_ring
        } else s.icon

    private fun range(a: AudioManager, id: Int): Pair<Int, Int> {
        val max = a.getStreamMaxVolume(id)
        val min = if (Build.VERSION.SDK_INT >= 28) a.getStreamMinVolume(id) else 0
        return min to max
    }

    // Calls, alarms and notifications can never be dragged down to silence by accident.
    private fun floorIdx(id: Int, mn: Int): Int = when (id) {
        AudioManager.STREAM_VOICE_CALL, AudioManager.STREAM_ALARM, AudioManager.STREAM_NOTIFICATION -> maxOf(mn, 1)
        else -> mn
    }

    fun ringMuted(c: Context): Boolean = am(c).ringerMode != AudioManager.RINGER_MODE_NORMAL

    fun fraction(c: Context, id: Int): Float {
        val a = am(c)
        if ((id == AudioManager.STREAM_RING || id == AudioManager.STREAM_NOTIFICATION) &&
            a.ringerMode != AudioManager.RINGER_MODE_NORMAL) return 0f
        val (mn, mx) = range(a, id)
        return if (mx <= mn) 0f else ((a.getStreamVolume(id) - mn).toFloat() / (mx - mn)).coerceIn(0f, 1f)
    }

    // The shell fallback skips Android's safe-volume protection, so it is never used for headphones.
    private fun canForce(c: Context, id: Int): Boolean = id != AudioManager.STREAM_MUSIC || route(c).isPhone

    private fun applyIdx(c: Context, a: AudioManager, id: Int, idx: Int) {
        if (a.getStreamVolume(id) == idx) return
        try { a.setStreamVolume(id, idx, 0) } catch (_: Throwable) { }
        if (a.getStreamVolume(id) != idx && Sh.ready() && canForce(c, id)) {
            Bg.io.execute { Sh.run("cmd media_session volume --stream $id --set $idx") }
        }
    }

    fun setFraction(c: Context, id: Int, f: Float) {
        val a = am(c)
        val (mn, mx) = range(a, id)
        if (id == AudioManager.STREAM_RING) {
            val raw = (mn + f * (mx - mn)).roundToInt()
            if (f <= 0.02f || raw <= 0) {
                try { a.ringerMode = AudioManager.RINGER_MODE_VIBRATE } catch (_: Throwable) { }
            } else {
                try { if (a.ringerMode != AudioManager.RINGER_MODE_NORMAL) a.ringerMode = AudioManager.RINGER_MODE_NORMAL } catch (_: Throwable) { }
                applyIdx(c, a, id, raw.coerceIn(maxOf(mn, 1), mx))
            }
            return
        }
        if (id == AudioManager.STREAM_NOTIFICATION && a.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val idx = (mn + f * (mx - mn)).roundToInt().coerceIn(floorIdx(id, mn), mx)
        applyIdx(c, a, id, idx)
    }

    fun adjust(c: Context, id: Int, up: Boolean) {
        val a = am(c)
        val before = a.getStreamVolume(id)
        try {
            a.adjustStreamVolume(id, if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
        } catch (_: Throwable) { }
        if (a.getStreamVolume(id) == before && Sh.ready() && canForce(c, id)) {
            val (mn, mx) = range(a, id)
            val target = (before + if (up) 1 else -1).coerceIn(floorIdx(id, mn), mx)
            if (target != before) Bg.io.execute { Sh.run("cmd media_session volume --stream $id --set $target") }
        }
    }

    fun primaryStream(c: Context): Int {
        val m = am(c).mode
        return if (m == AudioManager.MODE_IN_CALL || m == AudioManager.MODE_IN_COMMUNICATION)
            AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_MUSIC
    }

    private fun kindOf(t: Int): String? = when (t) {
        8, 7, 23, 26, 27, 30 -> "bt"
        22, 11, 12 -> "usb"
        3, 4, 5, 6, 19 -> "wired"
        9, 10 -> "hdmi"
        2 -> "speaker"
        1 -> "earpiece"
        else -> null
    }

    // The route that media is really playing on right now (phone speaker or a specific headset).
    fun route(c: Context): Route {
        val a = am(c)
        var devs: List<AudioDeviceInfo> = emptyList()
        if (Build.VERSION.SDK_INT >= 33) {
            devs = try {
                a.getAudioDevicesForAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()).toList()
            } catch (_: Throwable) { emptyList() }
        }
        if (devs.isEmpty()) {
            val all = a.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
            @Suppress("DEPRECATION")
            val bt = try { a.isBluetoothA2dpOn } catch (_: Throwable) { false }
            @Suppress("DEPRECATION")
            val wired = try { a.isWiredHeadsetOn } catch (_: Throwable) { false }
            devs = when {
                bt -> all.filter { kindOf(it.type) == "bt" }
                wired -> all.filter { kindOf(it.type) == "wired" || kindOf(it.type) == "usb" }
                else -> all.filter { it.type == 2 }
            }
        }
        for (k in listOf("bt", "usb", "wired", "hdmi", "speaker", "earpiece")) {
            val d = devs.firstOrNull { kindOf(it.type) == k }
            if (d != null) return Route(k, d.productName?.toString() ?: "")
        }
        return Route("speaker", "")
    }

    fun output(c: Context): String = route(c).title()
}

// ───────────── Shortcuts to system screens ─────────────
object Out {
    private fun go(c: Context, list: List<Intent>) {
        for (i in list) {
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                c.startActivity(i)
                return
            } catch (_: Throwable) { }
        }
    }

    fun switcher(c: Context) {
        val l = ArrayList<Intent>()
        l.add(Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
            .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", c.packageName))
        if (Build.VERSION.SDK_INT >= 30) l.add(Intent(Settings.Panel.ACTION_VOLUME))
        l.add(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        go(c, l)
    }

    fun sound(c: Context) = go(c, listOf(Intent(Settings.ACTION_SOUND_SETTINGS)))

    fun app(c: Context) = go(c, listOf(Intent(c, MainActivity::class.java)))
}

// ───────────── Per-app volume (privileged, through Shizuku) ─────────────
class AppAudio(val pkg: String, val label: String, val uid: Int)

object PerApp {
    const val MIN = 0.03f
    @Volatile var lastError: String? = null
    private var bypassed = false
    private var svc: Any? = null
    private var getConfigs: java.lang.reflect.Method? = null
    private val modified = java.util.Collections.synchronizedSet(HashSet<String>())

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
    private fun proxyOf(conf: Any): Any? = call(conf, "getPlayerProxy")

    // Only music, video and game players are touched. Calls, alarms, ringtones and notification sounds never are.
    private fun isMedia(conf: Any): Boolean {
        val u: Int = (try { (conf as? AudioPlaybackConfiguration)?.audioAttributes?.usage } catch (_: Throwable) { null }) ?: return false
        return u == AudioAttributes.USAGE_MEDIA || u == AudioAttributes.USAGE_GAME || u == AudioAttributes.USAGE_UNKNOWN
    }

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

    // Levels are remembered separately for the phone and for headphones.
    private fun keyFor(pkg: String, profile: String) = "av_${pkg}_$profile"
    fun saved(c: Context, pkg: String): Float = Prefs.float(c, keyFor(pkg, Aud.route(c).profile), 1f)
    fun save(c: Context, pkg: String, v: Float) {
        Prefs.setFloat(c, keyFor(pkg, Aud.route(c).profile), v.coerceIn(MIN, 1f))
    }

    fun activeApps(c: Context): List<AppAudio> {
        val pm = c.packageManager
        val seen = LinkedHashMap<String, AppAudio>()
        for (conf in configs()) {
            val st = stateOf(conf)
            if (st != 2 && st != -1) continue
            if (!isMedia(conf)) continue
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

    // Apps shown in the panel: the app you are inside + every app playing sound.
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
        val v = vol.coerceIn(MIN, 1f)
        var ok = false
        for (conf in configs()) {
            if (uidOf(conf) != uid || !isMedia(conf)) continue
            val target = proxyOf(conf) ?: continue
            if (invokeSetVolume(target, v)) { ok = true; modified.add(pkg) }
        }
        return ok
    }

    // Re-applies the saved level to media players that are playing right now (never during calls).
    fun applySaved(c: Context) {
        if (!Sh.ready()) return
        if (Aud.am(c).mode != AudioManager.MODE_NORMAL) return
        val profile = Aud.route(c).profile
        for (conf in configs()) {
            if (stateOf(conf) != 2 || !isMedia(conf)) continue
            val uid = uidOf(conf)
            if (uid < 10000) continue
            val pkg = pkgOf(c, uid) ?: continue
            if (pkg == c.packageName) continue
            val key = keyFor(pkg, profile)
            val target = proxyOf(conf) ?: continue
            if (Prefs.has(c, key)) {
                invokeSetVolume(target, Prefs.float(c, key, 1f).coerceIn(MIN, 1f))
                modified.add(pkg)
            } else if (modified.contains(pkg)) {
                invokeSetVolume(target, 1f)
            }
        }
    }

    fun resetAll(c: Context) {
        Prefs.removePrefix(c, "av_")
        modified.clear()
        for (conf in configs()) {
            if (!isMedia(conf)) continue
            val target = proxyOf(conf) ?: continue
            invokeSetVolume(target, 1f)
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
