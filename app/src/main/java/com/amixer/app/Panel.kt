package com.amixer.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt
import androidx.core.content.ContextCompat

// Horizontal slider in the Android 17 style: filled pill, thin thumb bar, light track with an icon.
class HSlider(ctx: Context) : View(ctx) {
    var value = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var pal: Pal.P = Pal.of(true)
        set(v) { field = v; invalidate() }
    var rtl = false
        set(v) { field = v; invalidate() }
    var onChange: ((Float, Boolean) -> Unit)? = null
    @Volatile var touching = false

    private var icon: Drawable? = null
    private var iconRes = 0
    private var tintIcon = true
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val radii = FloatArray(8)

    fun setIconRes(res: Int) {
        if (res == iconRes && tintIcon && icon != null) return
        iconRes = res
        tintIcon = true
        icon = try { ContextCompat.getDrawable(context, res)?.mutate() } catch (_: Throwable) { null }
        invalidate()
    }

    fun setAppIcon(d: Drawable?) {
        if (icon === d && !tintIcon) return
        iconRes = 0
        tintIcon = false
        icon = d
        invalidate()
    }

    private fun fillPaint(col: Int, alpha: Int) {
        paint.color = col
        paint.alpha = Color.alpha(col) * alpha / 255
    }

    private fun rr(l: Float, t: Float, r: Float, b: Float, tl: Float, tr: Float, br: Float, bl: Float) {
        radii[0] = tl; radii[1] = tl; radii[2] = tr; radii[3] = tr
        radii[4] = br; radii[5] = br; radii[6] = bl; radii[7] = bl
        rect.set(l, t, r, b)
        path.reset()
        path.addRoundRect(rect, radii, Path.Direction.CW)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val d = resources.displayMetrics.density
        val bh = minOf(h, 26f * d)
        val top = (h - bh) / 2f
        val tw = 3f * d
        val gap = 4f * d
        val big = bh / 2f
        val small = 3f * d
        val a = if (isEnabled) 255 else 90
        val cx = tw / 2f + value * (w - tw)
        val fillEnd = cx - tw / 2f - gap
        val trackStart = cx + tw / 2f + gap

        c.save()
        if (rtl) c.scale(-1f, 1f, w / 2f, h / 2f)
        if (fillEnd > 0f) {
            rr(0f, top, fillEnd, top + bh, big, small, small, big)
            fillPaint(pal.fill, a)
            c.drawPath(path, paint)
        }
        if (trackStart < w) {
            rr(trackStart, top, w, top + bh, small, big, big, small)
            fillPaint(pal.track, a)
            c.drawPath(path, paint)
        }
        rect.set(cx - tw / 2f, top - 2f * d, cx + tw / 2f, top + bh + 2f * d)
        fillPaint(pal.fill, a)
        c.drawRoundRect(rect, tw / 2f, tw / 2f, paint)
        c.restore()

        val ic = icon ?: return
        val ixU = w - 19f * d
        val covered = fillEnd > ixU
        val ix = if (rtl) w - ixU else ixU
        val half = (9f * d).toInt()
        ic.setBounds((ix - half).toInt(), (h / 2f - half).toInt(), (ix + half).toInt(), (h / 2f + half).toInt())
        if (tintIcon) ic.setTint(if (covered) pal.onFill else pal.onTrack)
        ic.alpha = a
        ic.draw(c)
    }

    private fun upd(x: Float, done: Boolean) {
        val w = width.toFloat()
        if (w <= 0f) return
        val tw = 3f * resources.displayMetrics.density
        val xx = if (rtl) w - x else x
        value = ((xx - tw / 2f) / (w - tw)).coerceIn(0f, 1f)
        onChange?.invoke(value, done)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touching = true
                parent?.requestDisallowInterceptTouchEvent(true)
                upd(e.x, false)
            }
            MotionEvent.ACTION_MOVE -> upd(e.x, false)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                upd(e.x, true)
                touching = false
            }
        }
        return true
    }
}

// Vertical slider for the side panel: filled pill from the bottom, thin thumb bar, icon at the bottom.
class VSlider(ctx: Context) : View(ctx) {
    var value = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var pal: Pal.P = Pal.of(true)
        set(v) { field = v; invalidate() }
    var onChange: ((Float, Boolean) -> Unit)? = null
    @Volatile var touching = false

    private var icon: Drawable? = null
    private var iconRes = 0
    private var tintIcon = true
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val radii = FloatArray(8)

    fun setIconRes(res: Int) {
        if (res == iconRes && tintIcon && icon != null) return
        iconRes = res
        tintIcon = true
        icon = try { ContextCompat.getDrawable(context, res)?.mutate() } catch (_: Throwable) { null }
        invalidate()
    }

    fun setAppIcon(d: Drawable?) {
        if (icon === d && !tintIcon) return
        iconRes = 0
        tintIcon = false
        icon = d
        invalidate()
    }

    private fun fillPaint(col: Int, alpha: Int) {
        paint.color = col
        paint.alpha = Color.alpha(col) * alpha / 255
    }

    private fun rr(l: Float, t: Float, r: Float, b: Float, tl: Float, tr: Float, br: Float, bl: Float) {
        radii[0] = tl; radii[1] = tl; radii[2] = tr; radii[3] = tr
        radii[4] = br; radii[5] = br; radii[6] = bl; radii[7] = bl
        rect.set(l, t, r, b)
        path.reset()
        path.addRoundRect(rect, radii, Path.Direction.CW)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val d = resources.displayMetrics.density
        val scale = Prefs.float(context, "bar_size", 1f).coerceIn(0.5f, 2.5f)
        val bw = minOf(w, 30f * d * scale)
        val left = (w - bw) / 2f
        val tw = 3f * d * scale
        val gap = 3f * d * scale
        val big = bw / 2f
        val small = 3f * d
        val a = if (isEnabled) 255 else 90
        val cy = h - (tw / 2f + value * (h - tw))
        val fillTop = cy + tw / 2f + gap
        val trackBottom = cy - tw / 2f - gap

        if (fillTop < h) {
            rr(left, fillTop, left + bw, h, small, small, big, big)
            fillPaint(pal.fill, a)
            c.drawPath(path, paint)
        }
        if (trackBottom > 0f) {
            rr(left, 0f, left + bw, trackBottom, big, big, small, small)
            fillPaint(pal.track, a)
            c.drawPath(path, paint)
        }
        rect.set(left - 2f * d, cy - tw / 2f, left + bw + 2f * d, cy + tw / 2f)
        fillPaint(pal.fill, a)
        c.drawRoundRect(rect, tw / 2f, tw / 2f, paint)

        val ic = icon ?: return
        val iy = h - 17f * d
        val covered = fillTop < iy - 8f * d
        val half = (8f * d).toInt()
        val ix = w / 2f
        ic.setBounds((ix - half).toInt(), (iy - half).toInt(), (ix + half).toInt(), (iy + half).toInt())
        if (tintIcon) ic.setTint(if (covered) pal.onFill else pal.onTrack)
        ic.alpha = a
        ic.draw(c)
    }

    private fun upd(y: Float, done: Boolean) {
        val h = height.toFloat()
        if (h <= 0f) return
        val tw = 3f * resources.displayMetrics.density * Prefs.float(context, "bar_size", 1f).coerceIn(0.5f, 2.5f)
        value = (1f - (y - tw / 2f) / (h - tw)).coerceIn(0f, 1f)
        onChange?.invoke(value, done)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touching = true
                parent?.requestDisallowInterceptTouchEvent(true)
                upd(e.y, false)
            }
            MotionEvent.ACTION_MOVE -> upd(e.y, false)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                upd(e.y, true)
                touching = false
            }
        }
        return true
    }
}

// Volume panel drawn over every app, styled like the Android 17 volume sheet.
class Panel(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val h = Handler(Looper.getMainLooper())
    private var root: FrameLayout? = null
    private var moreOpen = false
    private var apps: List<AppAudio> = emptyList()
    private var playing: String? = null
    private val sliders = LinkedHashMap<Int, VSlider>()
    private val appSliders = ArrayList<VSlider>()
    private val hideRun = Runnable { dismiss() }
    private var appKey = ""
    private var loading = false
    private var lastRinger = -1
    private var lastRoute = ""

    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    private fun dp(v: Int) = ctx.dp(v)

    fun show(@Suppress("UNUSED_PARAMETER") stream: Int) {
        Str.isAr = Prefs.arabic(ctx)
        if (root == null) { moreOpen = false; attach() } else refresh()
        schedule()
        loadApps()
    }

    private fun isTouching() = sliders.values.any { it.touching } || appSliders.any { it.touching }

    // Finds the app you are in and every app playing sound, then lists them under Media.
    private fun loadApps() {
        if (loading) return
        loading = true
        Bg.io.execute {
            val l = try { PerApp.panelApps(ctx) } catch (_: Throwable) { emptyList() }
            val p = try { PerApp.activeApps(ctx).firstOrNull()?.label } catch (_: Throwable) { null }
            h.post {
                loading = false
                if (root == null) return@post
                val key = l.joinToString(",") { it.pkg } + "|" + (p ?: "")
                if (key == appKey || isTouching()) return@post
                appKey = key
                apps = l
                playing = p
                render()
            }
        }
    }

    fun refresh() {
        if (root == null) return
        if ((Aud.am(ctx).ringerMode != lastRinger || Aud.route(ctx).title() != lastRoute) && !isTouching()) {
            render()
            return
        }
        for ((id, s) in sliders) if (!s.touching) s.value = Aud.fraction(ctx, id)
    }

    fun reload() {
        if (root != null && !isTouching()) render()
    }

    private fun schedule() {
        h.removeCallbacks(hideRun)
        h.postDelayed(hideRun, Prefs.hideMs(ctx))
    }

    fun dismiss() {
        h.removeCallbacks(hideRun)
        val r = root ?: return
        root = null
        sliders.clear()
        appSliders.clear()
        r.animate().alpha(0f).translationX(slideFrom()).setDuration(160).withEndAction {
            try { wm.removeView(r) } catch (_: Throwable) { }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun attach() {
        val r = FrameLayout(ctx)
        r.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_OUTSIDE) dismiss()
            false
        }
        root = r
        render()
        val lp = WindowManager.LayoutParams(
            WC, WC,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = (if (leftSide()) Gravity.LEFT else Gravity.RIGHT) or Gravity.CENTER_VERTICAL
        lp.x = dp(8)
        try {
            wm.addView(r, lp)
        } catch (_: Throwable) {
            root = null
            return
        }
        r.alpha = 0f
        r.translationX = slideFrom()
        r.animate().alpha(1f).translationX(0f).setDuration(200).start()
    }

    private fun leftSide() = Prefs.str(ctx, "side", "right") == "left"
    private fun slideFrom(): Float = dp(60).toFloat() * (if (leftSide()) -1 else 1)

    private fun navBar(): Int {
        val res = ctx.resources
        var id = res.getIdentifier("navigation_bar_gesture_height", "dimen", "android")
        if (id <= 0) id = res.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (id > 0) res.getDimensionPixelSize(id) else 0
    }

    private fun tv(text: String, sp: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(ctx)
        t.text = text
        t.textSize = sp
        t.setTextColor(color)
        if (bold) t.typeface = Typeface.DEFAULT_BOLD
        return t
    }

    private fun bg(color: Int, radius: Int): GradientDrawable {
        val g = GradientDrawable()
        g.cornerRadius = radius.toFloat()
        g.setColor(color)
        return g
    }

    private fun iconButton(res: Int, back: Int, tint: Int, size: Int, radius: Int, click: () -> Unit): ImageView {
        val b = ImageView(ctx)
        b.setImageResource(res)
        b.setColorFilter(tint)
        b.scaleType = ImageView.ScaleType.CENTER_INSIDE
        b.setPadding(dp(size / 4), dp(size / 4), dp(size / 4), dp(size / 4))
        b.background = bg(back, dp(radius))
        b.setOnClickListener { click() }
        return b
    }

    private fun render() {
        val r = root ?: return
        r.removeAllViews()
        sliders.clear()
        appSliders.clear()
        val pal = Pal.of(Prefs.dark(ctx), Prefs.bar(ctx))
        val am = Aud.am(ctx)
        lastRinger = am.ringerMode
        val route = Aud.route(ctx)
        lastRoute = route.title()
        r.layoutDirection = View.LAYOUT_DIRECTION_LTR
        val primary = Aud.primaryStream(ctx)
        val scale = Prefs.float(ctx, "bar_size", 1f).coerceIn(0.5f, 2.5f)
        val sh = minOf(dp((110f * scale).roundToInt()), (ctx.resources.displayMetrics.heightPixels * 0.28f).toInt())

        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.setPadding(dp(6), dp(8), dp(6), dp(6))

        val cols = LinearLayout(ctx)
        cols.orientation = LinearLayout.HORIZONTAL

        fun addCol(sl: VSlider) {
            val lp = LinearLayout.LayoutParams(dp((32f * scale).roundToInt()), sh)
            lp.marginStart = dp(2)
            lp.marginEnd = dp(2)
            cols.addView(sl, lp)
        }

        for (s in Aud.STREAMS.sortedBy { if (it.id == primary) 0 else 1 }) {
            if (s.id != primary && !moreOpen) continue
            val muted = s.id == AudioManager.STREAM_NOTIFICATION && am.ringerMode != AudioManager.RINGER_MODE_NORMAL
            val sl = VSlider(ctx)
            sl.pal = pal
            sl.isEnabled = !muted
            sl.setIconRes(Aud.iconRes(s, am.ringerMode))
            sl.value = Aud.fraction(ctx, s.id)
            sl.onChange = { v, done ->
                Aud.setFraction(ctx, s.id, v)
                schedule()
                if (done && s.id == AudioManager.STREAM_RING) h.post { render() }
            }
            sliders[s.id] = sl
            addCol(sl)
            if (s.id == primary && s.id == AudioManager.STREAM_MUSIC) addApps({ addCol(it) }, pal)
        }
        col.addView(cols)

        fun btn(res: Int, click: () -> Unit): View {
            val b = iconButton(res, pal.track, pal.onTrack, 32, 16, click)
            return b
        }
        val bar = LinearLayout(ctx)
        bar.gravity = Gravity.CENTER
        bar.setPadding(0, dp(8), 0, 0)
        fun addBtn(v: View) {
            val lp = LinearLayout.LayoutParams(dp(32), dp(32))
            lp.marginStart = dp(3)
            lp.marginEnd = dp(3)
            bar.addView(v, lp)
        }
        addBtn(btn(if (moreOpen) R.drawable.ic_chevron_up else R.drawable.ic_more) {
            moreOpen = !moreOpen
            schedule()
            render()
        })
        if (moreOpen) {
            addBtn(btn(R.drawable.ic_devices) { Out.switcher(ctx); dismiss() })
            addBtn(btn(R.drawable.ic_tune) { Out.sound(ctx); dismiss() })
            addBtn(btn(R.drawable.ic_info) { Out.app(ctx); dismiss() })
        }
        col.addView(bar)

        val sheet = FrameLayout(ctx)
        val sheetBg = GradientDrawable()
        sheetBg.cornerRadius = dp(22).toFloat()
        sheetBg.setColor(pal.sheet)
        sheet.background = sheetBg
        sheet.isClickable = true
        sheet.addView(col)
        r.addView(sheet, FrameLayout.LayoutParams(WC, WC))
    }

    // Per-app sliders, placed right after the Media slider (up to two apps).
    private fun addApps(add: (VSlider) -> Unit, pal: Pal.P) {
        for (a in apps.take(2)) {
            val sl = VSlider(ctx)
            sl.pal = pal
            sl.setAppIcon(try { ctx.packageManager.getApplicationIcon(a.pkg) } catch (_: Throwable) { null })
            sl.value = PerApp.saved(ctx, a.pkg)
            var last = 0L
            sl.onChange = { v, done ->
                val now = System.currentTimeMillis()
                if (done || now - last > 60) {
                    last = now
                    Bg.io.execute { PerApp.setVolume(ctx, a.pkg, v) }
                }
                if (done) PerApp.save(ctx, a.pkg, v)
                schedule()
            }
            appSliders.add(sl)
            add(sl)
        }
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

    fun reload() {
        main.post { panel?.reload() }
    }
}
