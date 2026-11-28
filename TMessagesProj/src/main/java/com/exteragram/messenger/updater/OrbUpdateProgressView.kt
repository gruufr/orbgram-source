/*
 OrbGram: the "Downloading update" row in Preferences - a title, the percent
 and a rounded bar that fills from left to right (animated between steps).
*/

package com.exteragram.messenger.updater

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import android.view.View
import android.view.animation.DecelerateInterpolator
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.LocaleController.formatString
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme

class OrbUpdateProgressView(context: Context, private val rp: Theme.ResourcesProvider?) : View(context) {

    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = dp(16f).toFloat()
        typeface = AndroidUtilities.bold()
    }
    private val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = dp(14f).toFloat()
        textAlign = Paint.Align.RIGHT
    }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    private var versionName = ""
    private var target = 0f      // 0..1, the real progress
    private var shown = 0f       // 0..1, what is drawn now
    private var animator: ValueAnimator? = null

    fun setProgress(version: String, percent: Int) {
        versionName = version
        val t = (percent.coerceIn(0, 100)) / 100f
        if (t == target) return
        if (t < target) shown = t // a new download started
        target = t
        animator?.cancel()
        animator = ValueAnimator.ofFloat(shown, target).apply {
            duration = 250
            interpolator = DecelerateInterpolator()
            addUpdateListener { shown = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(72f), MeasureSpec.EXACTLY))
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Theme.getColor(Theme.key_windowBackgroundWhite, rp))
        val accent = Theme.getColor(Theme.key_featuredStickers_addButton, rp)
        val l = dp(21f).toFloat()
        val r = width - dp(21f).toFloat()

        titlePaint.color = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, rp)
        val title = if (versionName.isNotEmpty()) formatString(R.string.OrbDownloadingVersion, versionName) else getString(R.string.OrbDownloadingTitle)
        canvas.drawText(title, l, dp(30f).toFloat(), titlePaint)

        valuePaint.color = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, rp)
        canvas.drawText("${(target * 100).toInt()}%", r, dp(30f).toFloat(), valuePaint)

        // the track and the filled part
        val top = dp(46f).toFloat()
        val h = dp(6f).toFloat()
        rect.set(l, top, r, top + h)
        barPaint.color = Theme.multAlpha(accent, 0.18f)
        canvas.drawRoundRect(rect, h / 2, h / 2, barPaint)
        if (shown > 0f) {
            rect.set(l, top, l + maxOf(h, (r - l) * shown), top + h)
            barPaint.color = accent
            canvas.drawRoundRect(rect, h / 2, h / 2, barPaint)
        }
    }
}
