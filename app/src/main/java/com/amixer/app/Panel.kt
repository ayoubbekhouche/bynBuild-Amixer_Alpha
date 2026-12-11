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
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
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

// Volume panel drawn over every app, styled like the Android 17 volume sheet.
class Panel(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val h = Handler(Looper.getMainLooper())
    private var root: FrameLayout? = null
    private var moreOpen = false
    private var apps: List<AppAudio> = emptyList()
    private var playing: String? = null
    private val sliders = LinkedHashMap<Int, HSlider>()
    private val appSliders = ArrayList<HSlider>()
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
        r.animate().alpha(0f).translationY(dp(80).toFloat()).setDuration(160).withEndAction {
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
            MP, WC,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM
        if (Build.VERSION.SDK_INT >= 31) {
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            lp.blurBehindRadius = dp(28)
        }
        try {
            wm.addView(r, lp)
        } catch (_: Throwable) {
            root = null
            return
        }
        r.alpha = 0f
        r.translationY = dp(120).toFloat()
        r.animate().alpha(1f).translationY(0f).setDuration(200).start()
    }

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
        b.setPadding(dp(size / 3), dp(size / 3), dp(size / 3), dp(size / 3))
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
        val rtl = Str.isAr
        val am = Aud.am(ctx)
        lastRinger = am.ringerMode
        val route = Aud.route(ctx)
        lastRoute = route.title()
        r.layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR

        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(16), dp(16), dp(10) + navBar())

        // Header: what is playing and where, plus the output switcher button.
        val head = LinearLayout(ctx)
        head.gravity = Gravity.CENTER_VERTICAL
        val texts = LinearLayout(ctx)
        texts.orientation = LinearLayout.VERTICAL
        val p = playing
        texts.addView(tv(if (p != null) Str.t("playing_on").replace("%1", p) else Str.t("audio_output"), 12f, pal.muted))
        val devTitle = tv(route.title(), 15f, pal.label, true)
        devTitle.setPaddingRelative(0, dp(2), 0, 0)
        texts.addView(devTitle)
        head.addView(texts, LinearLayout.LayoutParams(0, WC, 1f))
        head.addView(
            iconButton(if (route.isPhone) R.drawable.ic_speaker else R.drawable.ic_headphones, pal.fill, pal.onFill, 40, 14) {
                Out.switcher(ctx); dismiss()
            }, LinearLayout.LayoutParams(dp(40), dp(40)))
        col.addView(head)

        val primary = Aud.primaryStream(ctx)
        for (s in Aud.STREAMS) {
            if (s.id != primary && !moreOpen) continue
            val label = tv(Str.t(s.key), 13f, pal.label)
            label.setPaddingRelative(dp(2), dp(10), 0, dp(2))
            col.addView(label)
            val muted = s.id == AudioManager.STREAM_NOTIFICATION && am.ringerMode != AudioManager.RINGER_MODE_NORMAL
            val row = LinearLayout(ctx)
            row.gravity = Gravity.CENTER_VERTICAL
            val sl = HSlider(ctx)
            sl.pal = pal
            sl.rtl = rtl
            sl.isEnabled = !muted
            sl.setIconRes(Aud.iconRes(s, am.ringerMode))
            sl.value = Aud.fraction(ctx, s.id)
            sl.onChange = { v, done ->
                Aud.setFraction(ctx, s.id, v)
                schedule()
                if (done && s.id == AudioManager.STREAM_RING) h.post { render() }
            }
            sliders[s.id] = sl
            row.addView(sl, LinearLayout.LayoutParams(0, dp(36), 1f))
            if (s.id == primary) {
                val lp = LinearLayout.LayoutParams(dp(36), dp(36))
                lp.marginStart = dp(8)
                row.addView(
                    iconButton(if (moreOpen) R.drawable.ic_chevron_up else R.drawable.ic_more, pal.track, pal.onTrack, 36, 12) {
                        moreOpen = !moreOpen
                        schedule()
                        render()
                    }, lp)
            }
            col.addView(row)
            if (s.id == AudioManager.STREAM_MUSIC && s.id == primary) addApps(col, pal, rtl)
            if (muted) {
                val info = LinearLayout(ctx)
                info.gravity = Gravity.CENTER_VERTICAL
                info.setPaddingRelative(dp(4), dp(6), 0, 0)
                val ic = ImageView(ctx)
                ic.setImageResource(R.drawable.ic_info)
                ic.setColorFilter(pal.muted)
                info.addView(ic, LinearLayout.LayoutParams(dp(16), dp(16)))
                val msg = tv(Str.t("ring_muted"), 12f, pal.muted)
                msg.setPaddingRelative(dp(6), 0, 0, 0)
                info.addView(msg)
                col.addView(info)
            }
        }

        // Quick actions.
        fun pill(res: Int, label: String, click: () -> Unit): View {
            val c = LinearLayout(ctx)
            c.orientation = LinearLayout.VERTICAL
            val b = ImageView(ctx)
            b.setImageResource(res)
            b.setColorFilter(pal.onTrack)
            b.scaleType = ImageView.ScaleType.CENTER_INSIDE
            b.setPadding(0, dp(10), 0, dp(10))
            b.background = bg(pal.track, dp(22))
            b.setOnClickListener { click() }
            c.addView(b, LinearLayout.LayoutParams(MP, dp(44)))
            val t = tv(label, 11f, pal.muted)
            t.gravity = Gravity.CENTER
            t.setPadding(0, dp(4), 0, 0)
            c.addView(t, LinearLayout.LayoutParams(MP, WC))
            return c
        }
        val pills = LinearLayout(ctx)
        pills.setPadding(0, dp(14), 0, 0)
        val lp1 = LinearLayout.LayoutParams(0, WC, 1f)
        lp1.marginEnd = dp(6)
        pills.addView(pill(R.drawable.ic_devices, Str.t("out_switch")) { Out.switcher(ctx); dismiss() }, lp1)
        val lp2 = LinearLayout.LayoutParams(0, WC, 1f)
        lp2.marginStart = dp(6)
        pills.addView(pill(R.drawable.ic_tune, Str.t("sound_settings")) { Out.sound(ctx); dismiss() }, lp2)
        col.addView(pills)

        // Settings / Done.
        val bottom = LinearLayout(ctx)
        bottom.gravity = Gravity.CENTER_VERTICAL
        bottom.setPadding(0, dp(14), 0, 0)
        val st = tv(Str.t("settings"), 14f, pal.fill, true)
        st.gravity = Gravity.CENTER
        st.setPadding(dp(18), dp(8), dp(18), dp(8))
        val stroke = GradientDrawable()
        stroke.cornerRadius = dp(18).toFloat()
        stroke.setColor(Color.TRANSPARENT)
        stroke.setStroke(dp(1), pal.fill)
        st.background = stroke
        st.setOnClickListener { Out.app(ctx); dismiss() }
        val dn = tv(Str.t("done"), 14f, pal.onFill, true)
        dn.gravity = Gravity.CENTER
        dn.setPadding(dp(22), dp(8), dp(22), dp(8))
        dn.background = bg(pal.fill, dp(18))
        dn.setOnClickListener { dismiss() }
        bottom.addView(st)
        bottom.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        bottom.addView(dn)
        col.addView(bottom)

        val scroll = ScrollView(ctx)
        scroll.isVerticalScrollBarEnabled = false
        scroll.addView(col)
        val sheet = FrameLayout(ctx)
        val rad = dp(28).toFloat()
        val sheetBg = GradientDrawable()
        sheetBg.cornerRadii = floatArrayOf(rad, rad, rad, rad, 0f, 0f, 0f, 0f)
        sheetBg.setColor(pal.sheet)
        sheet.background = sheetBg
        sheet.isClickable = true
        sheet.addView(scroll)
        val sw = minOf(ctx.resources.displayMetrics.widthPixels, dp(340))
        r.addView(sheet, FrameLayout.LayoutParams(sw, WC, Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM))
    }

    // Per-app sliders, shown under Media when the arrow is opened.
    private fun addApps(col: LinearLayout, pal: Pal.P, rtl: Boolean) {
        if (apps.isEmpty()) {
            if (!moreOpen) return
            val t = tv(Str.t(if (Sh.ready()) "no_apps" else "apps_need_shizuku"), 12f, pal.muted)
            t.setPaddingRelative(dp(4), dp(6), 0, dp(2))
            col.addView(t)
            return
        }
        for (a in apps) {
            val name = tv(a.label, 12f, pal.muted)
            name.maxLines = 1
            name.ellipsize = TextUtils.TruncateAt.END
            name.setPaddingRelative(dp(4), dp(8), 0, dp(2))
            col.addView(name)
            val sl = HSlider(ctx)
            sl.pal = pal
            sl.rtl = rtl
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
            col.addView(sl, LinearLayout.LayoutParams(MP, dp(32)))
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
