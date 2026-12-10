package com.amixer.app

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import kotlin.math.roundToInt

val LocalAr = compositionLocalOf { false }
val LocalDark = compositionLocalOf { true }

@Composable
fun T(key: String): String {
    LocalAr.current
    return Str.t(key)
}

class UiPrefs(private val c: Context) {
    var lang by mutableStateOf(Prefs.str(c, "lang", "system"))
        private set
    var theme by mutableStateOf(Prefs.str(c, "theme", "system"))
        private set
    var bar by mutableStateOf(Prefs.barColor(c))
        private set
    var side by mutableStateOf(Prefs.str(c, "side", "right"))
        private set
    var hide by mutableStateOf(Prefs.float(c, "hide", 3f))
        private set
    var replace by mutableStateOf(Prefs.bool(c, "replace", false))
        private set
    var autoShow by mutableStateOf(Prefs.bool(c, "auto", true))
        private set
    var service by mutableStateOf(Prefs.bool(c, "service", true))
        private set

    fun putLang(v: String) { lang = v; Prefs.setStr(c, "lang", v) }
    fun putTheme(v: String) { theme = v; Prefs.setStr(c, "theme", v) }
    fun putBar(v: Int) { bar = v; Prefs.setInt(c, "bar", v) }
    fun putSide(v: String) { side = v; Prefs.setStr(c, "side", v) }
    fun putHide(v: Float) { hide = v; Prefs.setFloat(c, "hide", v) }
    fun putReplace(v: Boolean) { replace = v; Prefs.setBool(c, "replace", v) }
    fun putAutoShow(v: Boolean) { autoShow = v; Prefs.setBool(c, "auto", v) }
    fun putService(v: Boolean) { service = v; Prefs.setBool(c, "service", v) }
}

class PermState(
    val shizukuRunning: Boolean, val shizukuReady: Boolean, val notif: Boolean, val battery: Boolean,
    val overlay: Boolean, val access: Boolean, val secure: Boolean, val dnd: Boolean
)

@Composable
fun PillBar(value: Float, icon: String, fill: Int, onChange: (Float, Boolean) -> Unit) {
    val track = if (LocalDark.current) 0xFF3B3558.toInt() else 0xFFDAD3F0.toInt()
    AndroidView(
        modifier = Modifier.size(64.dp, 200.dp),
        factory = { PillView(it) },
        update = { v ->
            v.fillColor = fill
            v.trackColor = track
            v.icon = icon
            v.onChange = onChange
            if (!v.touching) v.value = value
        }
    )
}

@Composable
fun ColorPicker(color: Int, onColor: (Int) -> Unit) {
    val presets = listOf(0xFF8E6CFF, 0xFF3D8BFF, 0xFF00C2A8, 0xFF4CD964, 0xFFFFC53D, 0xFFFF8A3D, 0xFFFF4D6D, 0xFFFFFFFF)
        .map { it.toInt() }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (p in presets) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color(p))
                    .border(if (p == color) 3.dp else 1.dp,
                        if (p == color) MaterialTheme.colorScheme.onSurface else Color.Gray, CircleShape)
                    .clickable { onColor(p) }
            )
        }
    }
    val r = android.graphics.Color.red(color)
    val g = android.graphics.Color.green(color)
    val b = android.graphics.Color.blue(color)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column {
            Text(T("red")); Slider(value = r / 255f, onValueChange = { onColor(android.graphics.Color.rgb((it * 255).roundToInt(), g, b)) })
            Text(T("green")); Slider(value = g / 255f, onValueChange = { onColor(android.graphics.Color.rgb(r, (it * 255).roundToInt(), b)) })
            Text(T("blue")); Slider(value = b / 255f, onValueChange = { onColor(android.graphics.Color.rgb(r, g, (it * 255).roundToInt())) })
        }
    }
    var hex by remember(color) { mutableStateOf("%06X".format(color and 0xFFFFFF)) }
    OutlinedTextField(
        value = hex,
        onValueChange = { s ->
            val t = s.trim().removePrefix("#").uppercase()
            hex = t
            if (t.length == 6) t.toIntOrNull(16)?.let { onColor(0xFF000000.toInt() or it) }
        },
        label = { Text(T("hex")) },
        singleLine = true
    )
}

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)
    private val onBinder = Shizuku.OnBinderReceivedListener { tick++ }
    private val onDead = Shizuku.OnBinderDeadListener { tick++ }
    private val onPerm = Shizuku.OnRequestPermissionResultListener { _, _ -> tick++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        try {
            Shizuku.addBinderReceivedListenerSticky(onBinder)
            Shizuku.addBinderDeadListener(onDead)
            Shizuku.addRequestPermissionResultListener(onPerm)
        } catch (_: Throwable) { }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
        }
        if (Prefs.bool(this, "service", true)) VolumeService.start(this)
        setContent { App() }
    }

    override fun onResume() {
        super.onResume()
        tick++
        if (Prefs.bool(this, "service", true)) VolumeService.start(this)
    }

    override fun onDestroy() {
        try {
            Shizuku.removeBinderReceivedListener(onBinder)
            Shizuku.removeBinderDeadListener(onDead)
            Shizuku.removeRequestPermissionResultListener(onPerm)
        } catch (_: Throwable) { }
        super.onDestroy()
    }

    // ───────── permission helpers ─────────
    private fun accessibilityOn(): Boolean {
        val comp = ComponentName(this, KeyService::class.java).flattenToString()
        val cur = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        return cur.split(':').contains(comp)
    }

    private fun enableAccessibility(): Boolean {
        if (accessibilityOn()) return true
        val comp = ComponentName(this, KeyService::class.java).flattenToString()
        val cur = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        val n = if (cur.isBlank()) comp else "$cur:$comp"
        return try {
            Settings.Secure.putString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, n) &&
                Settings.Secure.putString(contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, "1")
        } catch (_: Throwable) { false }
    }

    private fun status() = PermState(
        Sh.running(), Sh.ready(),
        NotificationManagerCompat.from(this).areNotificationsEnabled(),
        (getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName),
        Settings.canDrawOverlays(this),
        accessibilityOn(),
        checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED,
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).isNotificationPolicyAccessGranted
    )

    private fun grantAll(onDone: (String) -> Unit) {
        Thread {
            val out = StringBuilder()
            if (!Sh.ready()) {
                Sh.request(11)
                out.append(Str.t("shizuku_hint"))
            } else {
                val p = packageName
                val cmds = ArrayList<String>()
                if (Build.VERSION.SDK_INT >= 33) cmds.add("pm grant $p android.permission.POST_NOTIFICATIONS")
                cmds.add("pm grant $p android.permission.WRITE_SECURE_SETTINGS")
                cmds.add("appops set $p SYSTEM_ALERT_WINDOW allow")
                cmds.add("appops set $p RUN_IN_BACKGROUND allow")
                cmds.add("appops set $p RUN_ANY_IN_BACKGROUND allow")
                cmds.add("dumpsys deviceidle whitelist +$p")
                cmds.add("cmd notification allow_dnd $p")
                cmds.add("am set-standby-bucket $p active")
                for (c in cmds) {
                    val (code, text) = Sh.run(c)
                    out.append(if (code == 0) "✓ " else "✗ ").append(c)
                    if (code != 0 && text.isNotBlank()) out.append(" — ").append(text.take(80))
                    out.append('\n')
                }
                val acc = enableAccessibility()
                out.append(if (acc) "✓ " else "✗ ").append(Str.t("p_access"))
            }
            runOnUiThread {
                onDone(out.toString())
                tick++
            }
        }.start()
    }

    private fun grantOne(key: String) {
        try {
            when (key) {
                "shizuku" -> {
                    if (Sh.running()) Sh.request(11)
                    else packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")?.let { startActivity(it) }
                }
                "notif" -> if (Build.VERSION.SDK_INT >= 33)
                    ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
                else startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                "battery" -> startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                "overlay" -> startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                "access" -> if (!enableAccessibility()) startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                "secure" -> Bg.io.execute {
                    Sh.run("pm grant $packageName android.permission.WRITE_SECURE_SETTINGS")
                    runOnUiThread { tick++ }
                }
                "dnd" -> startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
        } catch (_: Throwable) { }
        tick++
    }

    // ───────── UI ─────────
    @Composable
    private fun App() {
        val ui = remember { UiPrefs(this) }
        val isAr = if (ui.lang == "system") java.util.Locale.getDefault().language == "ar" else ui.lang == "ar"
        val dark = when (ui.theme) {
            "dark" -> true
            "light" -> false
            else -> isSystemInDarkTheme()
        }
        Str.isAr = isAr
        val view = LocalView.current
        SideEffect {
            val c = WindowCompat.getInsetsController(window, view)
            c.isAppearanceLightStatusBars = !dark
            c.isAppearanceLightNavigationBars = !dark
        }
        val colors = if (dark) darkColorScheme(
            primary = Color(0xFF9B6BFF), background = Color(0xFF0E0B1A),
            surface = Color(0xFF17142B), surfaceContainerHighest = Color(0xFF241F42)
        ) else lightColorScheme(
            primary = Color(0xFF6A3DE8), background = Color(0xFFF6F3FF),
            surface = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFEAE5FF)
        )
        CompositionLocalProvider(
            LocalAr provides isAr,
            LocalDark provides dark,
            LocalLayoutDirection provides if (isAr) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            MaterialTheme(colorScheme = colors) {
                var tab by rememberSaveable { mutableStateOf(0) }
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(selected = tab == 0, onClick = { tab = 0 },
                                icon = { Text("🎚") }, label = { Text(T("tab_mixer")) })
                            NavigationBarItem(selected = tab == 1, onClick = { tab = 1 },
                                icon = { Text("🔐") }, label = { Text(T("tab_setup")) })
                            NavigationBarItem(selected = tab == 2, onClick = { tab = 2 },
                                icon = { Text("🎨") }, label = { Text(T("tab_style")) })
                        }
                    }
                ) { pad ->
                    Box(Modifier.padding(pad)) {
                        when (tab) {
                            0 -> MixerTab(ui)
                            1 -> SetupTab()
                            else -> StyleTab(ui)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun MixerTab(ui: UiPrefs) {
        val ctx = this
        var levels by remember { mutableStateOf(Aud.STREAMS.associate { it.id to Aud.fraction(ctx, it.id) }) }
        var touching by remember { mutableStateOf(false) }
        var device by remember { mutableStateOf(Aud.output(ctx)) }
        var apps by remember { mutableStateOf(emptyList<AppAudio>()) }
        val ready = remember(tick) { Sh.ready() }

        LaunchedEffect(Unit) {
            while (true) {
                if (!touching) levels = Aud.STREAMS.associate { it.id to Aud.fraction(ctx, it.id) }
                device = Aud.output(ctx)
                delay(400)
            }
        }
        LaunchedEffect(ready) {
            while (true) {
                apps = if (ready) withContext(Dispatchers.IO) { PerApp.activeApps(ctx) } else emptyList()
                delay(1500)
            }
        }

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Amixer", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(T("output"), style = MaterialTheme.typography.labelMedium)
                    Text(device, style = MaterialTheme.typography.titleMedium)
                }
            }
            Text(T("volumes"), style = MaterialTheme.typography.titleMedium)
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    for (s in Aud.STREAMS) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            PillBar(levels[s.id] ?: 0f, s.icon, ui.bar) { v, done ->
                                touching = !done
                                levels = levels + (s.id to v)
                                Aud.setFraction(ctx, s.id, v)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(T(s.key), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            Text(T("apps"), style = MaterialTheme.typography.titleMedium)
            if (!ready) {
                Text(T("apps_need_shizuku"))
            } else if (apps.isEmpty()) {
                Text(T("no_apps"))
            } else {
                for (a in apps) AppRow(a)
            }
            val err = PerApp.lastError
            if (ready && err != null) {
                Text(T("apps_err") + ": " + err, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
            Text(T("apps_note"), style = MaterialTheme.typography.bodySmall)
        }
    }

    @Composable
    private fun AppRow(a: AppAudio) {
        val ctx = this
        var v by remember(a.pkg) { mutableStateOf(Prefs.float(ctx, "av_${a.pkg}", 1f)) }
        var last by remember { mutableStateOf(0L) }
        val icon = remember(a.pkg) {
            runCatching { packageManager.getApplicationIcon(a.pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (icon != null) Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(36.dp).clip(CircleShape))
                    Column(Modifier.weight(1f)) {
                        Text(a.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                        if (a.pkg == KeyService.foreground) {
                            Text(T("current_app"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text("${(v * 100).roundToInt()}%")
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Slider(
                        value = v,
                        onValueChange = { nv ->
                            v = nv
                            Prefs.setFloat(ctx, "av_${a.pkg}", nv)
                            val now = System.currentTimeMillis()
                            if (now - last > 60) {
                                last = now
                                Bg.io.execute { PerApp.setVolume(ctx, a.pkg, nv) }
                            }
                        },
                        onValueChangeFinished = { Bg.io.execute { PerApp.setVolume(ctx, a.pkg, v) } }
                    )
                }
            }
        }
    }

    @Composable
    private fun PermRow(title: String, ok: Boolean, key: String) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(if (ok) "✓ " + T("granted") else "✗ " + T("missing"),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
            if (!ok) OutlinedButton(onClick = { grantOne(key) }) { Text(T("grant")) }
        }
    }

    @Composable
    private fun SetupTab() {
        val t = tick
        val st = remember(t) { status() }
        var log by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(T("setup_title"), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Button(
                onClick = {
                    busy = true
                    grantAll { log = it; busy = false }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text(T("grant_all")) }
            if (!st.shizukuReady) Text(T("shizuku_hint"), style = MaterialTheme.typography.bodySmall)
            if (log.isNotBlank()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(T("log_title"), style = MaterialTheme.typography.labelMedium)
                        Text(log, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PermRow(T("p_shizuku"), st.shizukuReady, "shizuku")
                    PermRow(T("p_notif"), st.notif, "notif")
                    PermRow(T("p_battery"), st.battery, "battery")
                    PermRow(T("p_overlay"), st.overlay, "overlay")
                    PermRow(T("p_access"), st.access, "access")
                    PermRow(T("p_secure"), st.secure, "secure")
                    PermRow(T("p_dnd"), st.dnd, "dnd")
                }
            }
        }
    }

    @Composable
    private fun Chips(current: String, options: List<Pair<String, String>>, onPick: (String) -> Unit) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((k, name) in options) {
                FilterChip(selected = current == k, onClick = { onPick(k) }, label = { Text(name) })
            }
        }
    }

    @Composable
    private fun StyleTab(ui: UiPrefs) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(T("tab_style"), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(T("language"), style = MaterialTheme.typography.titleSmall)
            Chips(ui.lang, listOf("system" to T("system"), "ar" to "العربية", "en" to "English")) { ui.putLang(it) }
            Text(T("theme"), style = MaterialTheme.typography.titleSmall)
            Chips(ui.theme, listOf("system" to T("system"), "dark" to T("dark"), "light" to T("light"))) { ui.putTheme(it) }

            Text(T("colors"), style = MaterialTheme.typography.titleSmall)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        PillBar(0.6f, "🎵", ui.bar) { _, _ -> }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(T("bar_color"), style = MaterialTheme.typography.titleSmall)
                            Button(onClick = {
                                if (Settings.canDrawOverlays(this@MainActivity)) {
                                    PanelHost.show(this@MainActivity, AudioManager.STREAM_MUSIC)
                                } else {
                                    Toast.makeText(this@MainActivity, Str.t("overlay_needed"), Toast.LENGTH_LONG).show()
                                }
                            }) { Text(T("preview")) }
                        }
                    }
                    ColorPicker(ui.bar) { ui.putBar(it) }
                }
            }

            Text(T("panel_side"), style = MaterialTheme.typography.titleSmall)
            Chips(ui.side, listOf("left" to T("left"), "right" to T("right"))) { ui.putSide(it) }

            Text(T("hide_after") + ": " + ui.hide.roundToInt() + " " + T("sec"), style = MaterialTheme.typography.titleSmall)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Slider(value = ui.hide, onValueChange = { ui.putHide(it.roundToInt().toFloat()) }, valueRange = 2f..10f)
            }

            Text(T("behavior"), style = MaterialTheme.typography.titleSmall)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(T("replace"))
                            Text(T("replace_desc"), style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = ui.replace, onCheckedChange = {
                            ui.putReplace(it)
                            if (it) enableAccessibility()
                            tick++
                        })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(T("auto_show"), Modifier.weight(1f))
                        Switch(checked = ui.autoShow, onCheckedChange = { ui.putAutoShow(it) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(T("svc_on"), Modifier.weight(1f))
                        Switch(checked = ui.service, onCheckedChange = {
                            ui.putService(it)
                            if (it) VolumeService.start(this@MainActivity) else VolumeService.stop(this@MainActivity)
                        })
                    }
                }
            }
        }
    }
}
