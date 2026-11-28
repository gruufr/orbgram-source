/*
 OrbGram: mini demos for "What's new" and the welcome screen - short looped
 animations drawn in the theme colors (no video files, no extra APK weight).
 A new feature gets a new [Kind] and its draw function.
*/

package com.exteragram.messenger.orbgram

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme

class OrbDemoView(context: Context, private val kind: Kind, private val rp: Theme.ResourcesProvider?) : View(context) {

    enum class Kind { READ_LATER, REMIND, SCREENSHOT, IDEA, HELLO, SETTINGS, PRIVACY, LOCK, NOTE, FOLDERS, FABS, SPEECH }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val start = SystemClock.uptimeMillis()

    private val accent get() = Theme.getColor(Theme.key_featuredStickers_addButton, rp)
    private val onAccent get() = Theme.getColor(Theme.key_featuredStickers_buttonText, rp)
    private val surface get() = Theme.getColor(Theme.key_dialogBackground, rp)
    private val ink get() = Theme.getColor(Theme.key_dialogTextBlack, rp)
    private val faint get() = Theme.multAlpha(ink, 0.14f)

    override fun onDraw(canvas: Canvas) {
        val t = ((SystemClock.uptimeMillis() - start) % LOOP_MS) / LOOP_MS.toFloat()
        when (kind) {
            Kind.READ_LATER -> drawReadLater(canvas, t)
            Kind.REMIND -> drawRemind(canvas, t)
            Kind.SCREENSHOT -> drawScreenshot(canvas, t)
            Kind.IDEA -> drawIdea(canvas, t)
            Kind.HELLO -> drawHello(canvas, t)
            Kind.SETTINGS -> drawSettings(canvas, t)
            Kind.PRIVACY -> drawPrivacy(canvas, t)
            Kind.LOCK -> drawLock(canvas, t)
            Kind.NOTE -> drawNote(canvas, t)
            Kind.FOLDERS -> drawFolders(canvas, t)
            Kind.FABS -> drawFabs(canvas, t)
            Kind.SPEECH -> drawSpeech(canvas, t)
        }
        postInvalidateOnAnimation()
    }

    /** 0 before [from], 1 after [to], smooth in between. */
    private fun phase(t: Float, from: Float, to: Float): Float {
        val x = ((t - from) / (to - from)).coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun box(canvas: Canvas, l: Float, top: Float, w: Float, h: Float, color: Int, radius: Float = dp(12f).toFloat()) {
        paint.style = Paint.Style.FILL
        paint.color = color
        rect.set(l, top, l + w, top + h)
        canvas.drawRoundRect(rect, radius, radius, paint)
    }

    private fun label(canvas: Canvas, s: String, x: Float, y: Float, color: Int, size: Float = 13f, center: Boolean = false) {
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.textSize = dp(size).toFloat()
        paint.typeface = AndroidUtilities.bold()
        paint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
        canvas.drawText(s, x, y, paint)
    }

    /** A chat bubble with two grey "text lines". */
    private fun bubble(canvas: Canvas, x: Float, y: Float, w: Float, color: Int = surface, line: Int = faint) {
        box(canvas, x, y, w, dp(44f).toFloat(), color)
        box(canvas, x + dp(12f), y + dp(12f), w * 0.72f, dp(7f).toFloat(), line, dp(4f).toFloat())
        box(canvas, x + dp(12f), y + dp(26f), w * 0.48f, dp(7f).toFloat(), line, dp(4f).toFloat())
    }

    private fun chip(canvas: Canvas, s: String, cx: Float, y: Float, alpha: Float) {
        if (alpha <= 0f) return
        paint.textSize = dp(13f).toFloat()
        paint.typeface = AndroidUtilities.bold()
        val w = paint.measureText(s) + dp(24f)
        box(canvas, cx - w / 2, y, w, dp(28f).toFloat(), Theme.multAlpha(accent, alpha), dp(14f).toFloat())
        label(canvas, s, cx, y + dp(19f), Theme.multAlpha(onAccent, alpha), center = true)
    }

    // a message flies into the "Read later" list
    private fun drawReadLater(canvas: Canvas, t: Float) {
        val w = width.toFloat()
        val move = phase(t, 0.25f, 0.65f)
        val listX = w * 0.56f
        box(canvas, listX, dp(8f).toFloat(), w * 0.44f, height - dp(16f).toFloat(), Theme.multAlpha(accent, 0.14f))
        label(canvas, getString(R.string.OrbReadLater), listX + dp(10f), dp(30f).toFloat(), accent, 12f)
        bubble(canvas, listX + dp(8f), dp(40f).toFloat(), w * 0.44f - dp(16f))
        val fromY = dp(42f).toFloat()
        val x = dp(4f) + (listX + dp(8f) - dp(4f)) * move
        val y = fromY + (dp(88f) - fromY) * move
        bubble(canvas, x, y, w * 0.44f - dp(16f))
        chip(canvas, getString(R.string.OrbReadLater), w * 0.22f, dp(96f).toFloat(), phase(t, 0.08f, 0.18f) * (1f - phase(t, 0.3f, 0.4f)))
    }

    // a clock turns, then the reminder arrives
    private fun drawRemind(canvas: Canvas, t: Float) {
        val w = width.toFloat()
        val cx = w * 0.18f
        val cy = height / 2f
        val r = dp(36f).toFloat()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(4f).toFloat()
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = accent
        canvas.drawCircle(cx, cy, r, paint)
        val angle = Math.toRadians((phase(t, 0.1f, 0.55f) * 360f - 90f).toDouble())
        canvas.drawLine(cx, cy, cx + (Math.cos(angle) * r * 0.68f).toFloat(), cy + (Math.sin(angle) * r * 0.68f).toFloat(), paint)
        canvas.drawLine(cx, cy, cx + r * 0.42f, cy, paint)
        val show = phase(t, 0.55f, 0.7f)
        val x = w * 0.38f + (1f - show) * w * 0.7f
        bubble(canvas, x, cy - dp(22f), w * 0.58f, accent, Theme.multAlpha(onAccent, 0.75f))
        chip(canvas, getString(R.string.OrbRemindTomorrow), w * 0.67f, dp(96f).toFloat(), phase(t, 0.05f, 0.15f) * (1f - phase(t, 0.5f, 0.6f)))
    }

    // a picture drops into the message with the report
    private fun drawScreenshot(canvas: Canvas, t: Float) {
        val w = width.toFloat()
        val drop = phase(t, 0.2f, 0.55f)
        val bx = w * 0.2f
        val bw = w * 0.6f
        box(canvas, bx, dp(8f).toFloat(), bw, dp(112f).toFloat(), surface)
        box(canvas, bx + dp(12f), dp(94f).toFloat(), bw * 0.7f, dp(7f).toFloat(), faint)
        box(canvas, bx + dp(12f), dp(108f).toFloat(), bw * 0.45f, dp(7f).toFloat(), faint)
        val py = dp(-80f) + (dp(94f)) * drop
        val ph = dp(70f).toFloat()
        box(canvas, bx + dp(10f), py, bw - dp(20f), ph, Theme.multAlpha(accent, 0.22f * drop + 0.1f))
        paint.style = Paint.Style.FILL
        paint.color = Theme.multAlpha(accent, drop)
        canvas.drawCircle(bx + dp(34f), py + dp(22f), dp(9f).toFloat(), paint)
        box(canvas, bx + dp(24f), py + ph - dp(24f), bw - dp(48f), dp(14f).toFloat(), Theme.multAlpha(accent, drop), dp(7f).toFloat())
        chip(canvas, "✓", bx + bw, dp(10f).toFloat(), phase(t, 0.65f, 0.75f))
    }

    // a light bulb lights up
    private fun drawIdea(canvas: Canvas, t: Float) {
        val cx = width / 2f
        val on = phase(t, 0.25f, 0.45f) * (1f - phase(t, 0.9f, 1f))
        paint.style = Paint.Style.FILL
        paint.color = Theme.multAlpha(accent, 0.18f * on)
        canvas.drawCircle(cx, dp(50f).toFloat(), dp(30f) + dp(18f) * on, paint)
        paint.color = if (on > 0.5f) accent else Theme.multAlpha(ink, 0.25f)
        canvas.drawCircle(cx, dp(50f).toFloat(), dp(26f).toFloat(), paint)
        box(canvas, cx - dp(13f), dp(70f).toFloat(), dp(26f).toFloat(), dp(18f).toFloat(), Theme.multAlpha(ink, 0.35f), dp(5f).toFloat())
        chip(canvas, "#idea", cx, dp(96f).toFloat(), phase(t, 0.5f, 0.65f) * (1f - phase(t, 0.9f, 1f)))
    }

    // a settings list, the OrbGram row gets picked
    private fun drawSettings(canvas: Canvas, t: Float) {
        val w = width.toFloat()
        val x = w * 0.15f
        val rowW = w * 0.7f
        val pick = phase(t, 0.25f, 0.45f) * (1f - phase(t, 0.88f, 1f))
        for (i in 0..2) {
            val y = dp(10f) + i * dp(38f).toFloat()
            val picked = i == 1
            box(canvas, x, y, rowW, dp(32f).toFloat(), surface)
            if (picked) box(canvas, x, y, rowW * pick, dp(32f).toFloat(), accent)
            paint.style = Paint.Style.FILL
            paint.color = if (picked && pick > 0.5f) onAccent else faint
            canvas.drawCircle(x + dp(18f), y + dp(16f), dp(7f).toFloat(), paint)
            if (picked) {
                label(canvas, "OrbGram", x + dp(34f), y + dp(21f), if (pick > 0.5f) onAccent else ink)
            } else {
                box(canvas, x + dp(34f), y + dp(12f), rowW * 0.45f, dp(8f).toFloat(), faint, dp(4f).toFloat())
            }
        }
    }

    // the OrbGram "orbit"
    private fun drawHello(canvas: Canvas, t: Float) {
        val cx = width / 2f
        val cy = height / 2f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(2f).toFloat()
        paint.color = Theme.multAlpha(accent, 0.35f)
        canvas.drawCircle(cx, cy, dp(50f).toFloat(), paint)
        paint.style = Paint.Style.FILL
        paint.color = accent
        canvas.drawCircle(cx, cy, dp(30f).toFloat(), paint)
        label(canvas, "G", cx, cy + dp(11f), onAccent, 30f, center = true)
        val a = t * 2.0 * Math.PI
        paint.color = accent
        canvas.drawCircle(cx + (Math.cos(a) * dp(50f)).toFloat(), cy + (Math.sin(a) * dp(50f)).toFloat(), dp(8f).toFloat(), paint)
    }

    // requests to outside servers stop at a shield
    private fun drawPrivacy(canvas: Canvas, t: Float) {
        val cx = width / 2f
        val cy = height / 2f
        paint.style = Paint.Style.FILL
        paint.color = Theme.multAlpha(accent, 0.18f)
        canvas.drawCircle(cx, cy, dp(46f).toFloat(), paint)
        paint.color = accent
        canvas.drawCircle(cx, cy, dp(30f).toFloat(), paint)
        label(canvas, "✓", cx, cy + dp(10f), onAccent, 28f, center = true)
        val move = phase(t, 0.1f, 0.5f)
        val fade = 1f - phase(t, 0.5f, 0.65f)
        paint.color = Theme.multAlpha(ink, 0.35f * fade)
        for (i in -1..1) {
            val x = dp(12f) + (cx - dp(66f)) * move
            canvas.drawCircle(x, cy + i * dp(30f) * (1f - move * 0.5f), dp(7f).toFloat(), paint)
        }
    }

    // a lock closes over a chat
    private fun drawLock(canvas: Canvas, t: Float) {
        val w = width.toFloat()
        val closed = phase(t, 0.25f, 0.45f) * (1f - phase(t, 0.88f, 1f))
        bubble(canvas, w * 0.2f, dp(74f).toFloat(), w * 0.6f)
        val cx = w / 2f
        val lift = dp(10f) * (1f - closed)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(6f).toFloat()
        paint.color = accent
        rect.set(cx - dp(14f), dp(14f) - lift, cx + dp(14f), dp(50f) - lift)
        canvas.drawArc(rect, 180f, 180f, false, paint)
        box(canvas, cx - dp(23f), dp(30f).toFloat(), dp(46f).toFloat(), dp(34f).toFloat(), accent, dp(8f).toFloat())
    }

    // a note is written in a profile
    private fun drawNote(canvas: Canvas, t: Float) {
        val w = width.toFloat()
        val x = w * 0.18f
        val bw = w * 0.64f
        box(canvas, x, dp(8f).toFloat(), bw, dp(112f).toFloat(), surface)
        paint.style = Paint.Style.FILL
        paint.color = accent
        canvas.drawCircle(x + dp(28f), dp(36f).toFloat(), dp(16f).toFloat(), paint)
        box(canvas, x + dp(54f), dp(28f).toFloat(), bw * 0.45f, dp(8f).toFloat(), faint, dp(4f).toFloat())
        box(canvas, x + dp(54f), dp(42f).toFloat(), bw * 0.3f, dp(8f).toFloat(), faint, dp(4f).toFloat())
        val write = phase(t, 0.2f, 0.7f)
        box(canvas, x + dp(12f), dp(66f).toFloat(), bw - dp(24f), dp(42f).toFloat(), Theme.multAlpha(accent, 0.16f))
        box(canvas, x + dp(24f), dp(76f).toFloat(), (bw - dp(48f)) * write, dp(7f).toFloat(), accent, dp(4f).toFloat())
        box(canvas, x + dp(24f), dp(92f).toFloat(), (bw - dp(48f)) * 0.6f * write, dp(7f).toFloat(), accent, dp(4f).toFloat())
    }

    // the first tab is dragged to the middle of the folder strip
    private fun drawFolders(canvas: Canvas, t: Float) {
        val w = width.toFloat()
        val tabW = w * 0.28f
        val gap = w * 0.03f
        val y = height / 2f - dp(18f)
        val move = phase(t, 0.25f, 0.65f) * (1f - phase(t, 0.9f, 1f))
        val lift = dp(32f) * move * (1f - move)
        fun slot(i: Float) = w * 0.05f + i * (tabW + gap)
        box(canvas, slot(1f - move), y, tabW, dp(36f).toFloat(), surface)
        box(canvas, slot(2f), y, tabW, dp(36f).toFloat(), surface)
        val x = slot(move)
        box(canvas, x, y - lift, tabW, dp(36f).toFloat(), accent)
        label(canvas, getString(R.string.OrbNewFoldersTab), x + tabW / 2, y + dp(23f) - lift, onAccent, center = true)
    }

    // a chat list with two round buttons, the camera one is hidden after a long press
    private fun drawFabs(canvas: Canvas, t: Float) {
        val w = width.toFloat()
        val listX = w * 0.12f
        val listW = w * 0.76f
        for (i in 0..2) {
            val y = dp(10f) + i * dp(38f).toFloat()
            box(canvas, listX, y, listW, dp(32f).toFloat(), surface)
            paint.style = Paint.Style.FILL
            paint.color = faint
            canvas.drawCircle(listX + dp(18f), y + dp(16f), dp(9f).toFloat(), paint)
            box(canvas, listX + dp(36f), y + dp(12f), listW * 0.4f, dp(8f).toFloat(), faint, dp(4f).toFloat())
        }
        val cx = listX + listW - dp(26f)
        val hide = phase(t, 0.42f, 0.56f) * (1f - phase(t, 0.88f, 1f))
        val press = phase(t, 0.12f, 0.22f) * (1f - phase(t, 0.42f, 0.5f))
        // camera button (small, on top)
        val camR = dp(15f) * (1f - hide) * (1f - press * 0.12f)
        if (camR > 0.5f) {
            paint.style = Paint.Style.FILL
            paint.color = Theme.multAlpha(accent, 0.9f)
            canvas.drawCircle(cx, dp(52f).toFloat(), camR, paint)
            box(canvas, cx - camR * 0.45f, dp(52f) - camR * 0.3f, camR * 0.9f, camR * 0.6f, onAccent, camR * 0.15f)
        }
        // "new chat" button (big, below)
        paint.style = Paint.Style.FILL
        paint.color = accent
        canvas.drawCircle(cx, dp(98f).toFloat(), dp(21f).toFloat(), paint)
        label(canvas, "✎", cx, dp(105f).toFloat(), onAccent, 18f, center = true)
        chip(canvas, getString(R.string.OrbFabHide), cx - dp(70f), dp(38f).toFloat(), phase(t, 0.2f, 0.28f) * (1f - phase(t, 0.42f, 0.5f)))
    }

    // a voice message turns into text
    private fun drawSpeech(canvas: Canvas, t: Float) {
        val w = width.toFloat()
        val x = w * 0.1f
        val bw = w * 0.8f
        val write = phase(t, 0.3f, 0.75f) * (1f - phase(t, 0.92f, 1f))
        val bh = dp(52f) + dp(46f) * write
        box(canvas, x, dp(10f).toFloat(), bw, bh, surface, dp(16f).toFloat())
        // play button
        paint.style = Paint.Style.FILL
        paint.color = accent
        canvas.drawCircle(x + dp(28f), dp(36f).toFloat(), dp(16f).toFloat(), paint)
        label(canvas, "▶", x + dp(29f), dp(41f).toFloat(), onAccent, 13f, center = true)
        // waveform
        val heights = floatArrayOf(6f, 12f, 18f, 10f, 22f, 14f, 8f, 16f, 20f, 9f, 13f, 6f, 17f, 11f, 7f)
        val waveX = x + dp(54f)
        val step = (bw - dp(54f) - dp(56f)) / heights.size
        for (i in heights.indices) {
            val h = dp(heights[i]).toFloat()
            box(canvas, waveX + i * step, dp(36f) - h / 2, step * 0.55f, h, Theme.multAlpha(accent, 0.75f), dp(2f).toFloat())
        }
        // transcribe button
        val tap = phase(t, 0.12f, 0.2f) * (1f - phase(t, 0.26f, 0.32f))
        box(canvas, x + bw - dp(46f), dp(22f).toFloat(), dp(34f).toFloat(), dp(28f).toFloat(), Theme.multAlpha(accent, 0.16f + 0.5f * tap), dp(9f).toFloat())
        label(canvas, "→A", x + bw - dp(29f), dp(41f).toFloat(), accent, 12f, center = true)
        // the text appears
        if (write > 0f) {
            val lineW = bw - dp(32f)
            box(canvas, x + dp(16f), dp(66f).toFloat(), lineW * write, dp(7f).toFloat(), Theme.multAlpha(ink, 0.45f * write), dp(4f).toFloat())
            box(canvas, x + dp(16f), dp(80f).toFloat(), lineW * 0.8f * write, dp(7f).toFloat(), Theme.multAlpha(ink, 0.45f * write), dp(4f).toFloat())
            box(canvas, x + dp(16f), dp(94f).toFloat(), lineW * 0.5f * write, dp(7f).toFloat(), Theme.multAlpha(ink, 0.45f * write), dp(4f).toFloat())
        }
    }

    private companion object {
        const val LOOP_MS = 3600L
    }
}
