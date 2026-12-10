package com.amixer.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

// Rounded vertical "pill" slider used by the floating panel and by the app screen.
class PillView(ctx: Context) : View(ctx) {
    var value = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var fillColor = Color.WHITE
        set(v) { field = v; invalidate() }
    var trackColor = 0xFF3B3558.toInt()
        set(v) { field = v; invalidate() }
    var icon = "🔊"
        set(v) { field = v; invalidate() }
    var onChange: ((Float, Boolean) -> Unit)? = null
    @Volatile var touching = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()

    private fun contrast(c: Int): Int {
        val l = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0
        return if (l > 0.6) 0xFF1B1730.toInt() else Color.WHITE
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val r = w / 2f
        path.reset()
        path.addRoundRect(0f, 0f, w, h, r, r, Path.Direction.CW)
        c.save()
        c.clipPath(path)
        paint.color = trackColor
        c.drawRect(0f, 0f, w, h, paint)
        paint.color = fillColor
        c.drawRect(0f, h * (1f - value), w, h, paint)
        c.restore()

        text.textSize = w * 0.42f
        text.color = if (value > (w * 0.9f) / h) contrast(fillColor) else contrast(trackColor)
        c.drawText(icon, w / 2f, h - w * 0.5f + text.textSize * 0.35f, text)

        text.textSize = w * 0.26f
        text.color = if (value > 1f - (w * 0.9f) / h) contrast(fillColor) else contrast(trackColor)
        c.drawText("${(value * 100).roundToInt()}", w / 2f, w * 0.5f + text.textSize * 0.35f, text)
    }

    private fun update(y: Float, done: Boolean) {
        if (height <= 0) return
        value = 1f - y / height
        onChange?.invoke(value, done)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touching = true
                parent?.requestDisallowInterceptTouchEvent(true)
                update(e.y, false)
            }
            MotionEvent.ACTION_MOVE -> update(e.y, false)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                update(e.y, true)
                touching = false
            }
        }
        return true
    }
}

// Floating volume panel drawn over every app.
class Panel(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val h = Handler(Looper.getMainLooper())
    private var root: FrameLayout? = null
    private var expanded = false
    private var focusStream = AudioManager.STREAM_MUSIC
    private var apps: List<AppAudio> = emptyList()
    private val pills = LinkedHashMap<Int, PillView>()
    private val hideRun = Runnable { dismiss() }
    private var appKey = ""
    private var loading = false

    fun show(stream: Int) {
        Str.isAr = Prefs.arabic(ctx)
        if (Aud.STREAMS.any { it.id == stream }) focusStream = stream
        if (root == null) {
            expanded = false
            attach()
        } else {
            refresh()
        }
        schedule()
        loadApps()
    }

    // Finds the app you are in and every app playing sound, then adds a slider for each.
    private fun loadApps() {
        if (loading) return
        loading = true
        Bg.io.execute {
            val l = try { PerApp.panelApps(ctx) } catch (_: Throwable) { emptyList() }
            h.post {
                loading = false
                if (root == null) return@post
                val key = l.joinToString(",") { it.pkg }
                if (key == appKey || pills.values.any { it.touching }) return@post
                appKey = key
                apps = l
                render()
            }
        }
    }

    fun refresh() {
        for ((id, p) in pills) if (!p.touching) p.value = Aud.fraction(ctx, id)
    }

    private fun schedule() {
        h.removeCallbacks(hideRun)
        h.postDelayed(hideRun, Prefs.hideMs(ctx))
    }

    fun dismiss() {
        h.removeCallbacks(hideRun)
        val r = root ?: return
        root = null
        pills.clear()
        r.animate().alpha(0f).setDuration(140).withEndAction {
            try { wm.removeView(r) } catch (_: Throwable) { }
        }.start()
    }

    private fun attach() {
        val r = FrameLayout(ctx)
        r.setPadding(ctx.dp(10), ctx.dp(10), ctx.dp(10), ctx.dp(10))
        r.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_OUTSIDE) dismiss()
            false
        }
        root = r
        render()
        val right = Prefs.str(ctx, "side", "right") == "right"
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = (if (right) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
        try {
            wm.addView(r, lp)
        } catch (_: Throwable) {
            root = null
            return
        }
        r.alpha = 0f
        r.translationX = if (right) ctx.dp(40).toFloat() else -ctx.dp(40).toFloat()
        r.animate().alpha(1f).translationX(0f).setDuration(180).start()
    }

    private fun render() {
        val r = root ?: return
        r.removeAllViews()
        pills.clear()
        val dark = Prefs.dark(ctx)
        val bg = if (dark) 0xF01E1A2E.toInt() else 0xF2F7F3FF.toInt()
        val fg = if (dark) Color.WHITE else 0xFF1B1730.toInt()
        val track = if (dark) 0xFF3B3558.toInt() else 0xFFDAD3F0.toInt()
        val fill = Prefs.barColor(ctx)
        val pillH = minOf(ctx.dp(220), (ctx.resources.displayMetrics.heightPixels * 0.38f).toInt())

        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        fun column(label: String, pill: PillView, appIcon: View?, spacer: Boolean) {
            val c = LinearLayout(ctx)
            c.orientation = LinearLayout.VERTICAL
            c.gravity = Gravity.CENTER_HORIZONTAL
            c.setPadding(ctx.dp(7), 0, ctx.dp(7), 0)
            if (appIcon != null) {
                c.addView(appIcon, LinearLayout.LayoutParams(ctx.dp(28), ctx.dp(28)).apply { bottomMargin = ctx.dp(6) })
            } else if (spacer) {
                c.addView(View(ctx), LinearLayout.LayoutParams(ctx.dp(28), ctx.dp(34)))
            }
            c.addView(pill, LinearLayout.LayoutParams(ctx.dp(60), pillH))
            val t = TextView(ctx)
            t.text = label
            t.setTextColor(fg)
            t.textSize = 11f
            t.maxLines = 1
            t.ellipsize = TextUtils.TruncateAt.END
            t.gravity = Gravity.CENTER
            c.addView(t, LinearLayout.LayoutParams(ctx.dp(72), LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = ctx.dp(6) })
            row.addView(c)
        }

        fun streamPill(s: Aud.StreamDef): PillView {
            val p = PillView(ctx)
            p.fillColor = fill
            p.trackColor = track
            p.icon = s.icon
            p.value = Aud.fraction(ctx, s.id)
            p.onChange = { v, _ ->
                Aud.setFraction(ctx, s.id, v)
                schedule()
            }
            pills[s.id] = p
            return p
        }

        val shown = if (expanded) Aud.STREAMS else Aud.STREAMS.filter { it.id == focusStream }
        for (s in shown) column(Str.t(s.key), streamPill(s), null, apps.isNotEmpty())

        run {
            for (a in apps) {
                val p = PillView(ctx)
                p.fillColor = fill
                p.trackColor = track
                p.icon = "🔈"
                p.value = Prefs.float(ctx, "av_${a.pkg}", 1f).coerceIn(0f, 1f)
                var last = 0L
                p.onChange = { v, done ->
                    val now = System.currentTimeMillis()
                    if (done || now - last > 60) {
                        last = now
                        Bg.io.execute { PerApp.setVolume(ctx, a.pkg, v) }
                    }
                    if (done) Prefs.setFloat(ctx, "av_${a.pkg}", v)
                    schedule()
                }
                val icon = ImageView(ctx)
                try { icon.setImageDrawable(ctx.packageManager.getApplicationIcon(a.pkg)) } catch (_: Throwable) { }
                column(a.label, p, icon, false)
            }
        }

        val more = TextView(ctx)
        more.text = if (expanded) "‹" else "⋯"
        more.textSize = 22f
        more.gravity = Gravity.CENTER
        more.setTextColor(fg)
        more.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(track) }
        more.setOnClickListener {
            expanded = !expanded
            schedule()
            render()
        }
        row.addView(more, LinearLayout.LayoutParams(ctx.dp(40), ctx.dp(40)).apply {
            marginStart = ctx.dp(6)
            marginEnd = ctx.dp(2)
        })

        val scroll = HorizontalScrollView(ctx)
        scroll.isHorizontalScrollBarEnabled = false
        scroll.addView(row)
        val card = FrameLayout(ctx)
        card.setPadding(ctx.dp(10), ctx.dp(14), ctx.dp(10), ctx.dp(14))
        card.elevation = ctx.dp(10).toFloat()
        card.background = GradientDrawable().apply {
            cornerRadius = ctx.dp(36).toFloat()
            setColor(bg)
        }
        card.addView(scroll)
        r.addView(card)
    }
}

object PanelHost {
    private var panel: Panel? = null
    private val main = Handler(Looper.getMainLooper())

    fun show(c: Context, stream: Int = -1) {
        val app = c.applicationContext
        main.post {
            if (!Settings.canDrawOverlays(app)) return@post
            if (panel == null) panel = Panel(app)
            try { panel?.show(stream) } catch (_: Throwable) { }
        }
    }

    fun refresh() {
        main.post { panel?.refresh() }
    }
}
