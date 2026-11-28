/*
 OrbGram: the common look of "What's new" and the welcome screen -
 a bottom sheet with a gradient banner, feature cards with animated demos
 and buttons under the scrolling content.
*/

package com.exteragram.messenger.orbgram

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.ui.ActionBar.BottomSheet
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.LayoutHelper

object OrbSheet {

    /** Not taller than this part of the screen. */
    private const val MAX_HEIGHT = 0.85f

    class Built(val sheet: BottomSheet, val content: LinearLayout, val buttons: LinearLayout)

    fun create(context: Context, rp: Theme.ResourcesProvider?): Built {
        val sheet = BottomSheet(context, false, rp)
        sheet.fixNavigationBar()
        sheet.setCanDismissWithSwipe(false) // the content scrolls

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(16f), dp(16f), dp(8f))
        }
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(content)
        }
        val buttons = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        val maxH = (AndroidUtilities.displaySize.y * MAX_HEIGHT).toInt()
        val root = object : LinearLayout(context) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST))
            }
        }
        root.orientation = LinearLayout.VERTICAL
        root.addView(scroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 1f))
        root.addView(buttons, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))

        sheet.setCustomView(root)
        return Built(sheet, content, buttons)
    }

    /** Gradient banner in the theme's accent color. */
    fun banner(context: Context, rp: Theme.ResourcesProvider?, title: CharSequence, subtitle: CharSequence): View {
        val accent = Theme.getColor(Theme.key_featuredStickers_addButton, rp)
        val onAccent = Theme.getColor(Theme.key_featuredStickers_buttonText, rp)
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20f), dp(24f), dp(20f), dp(24f))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(accent, Theme.blendOver(accent, 0x55000000))
            ).apply { cornerRadius = dp(22f).toFloat() }
            addView(text(context, title, 24f, onAccent, bold = true, centered = true))
            addView(text(context, subtitle, 14f, onAccent, centered = true).apply { alpha = 0.85f },
                LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 6f, 0f, 0f))
        }
    }

    /** One feature: the animated demo, a title and a short explanation. */
    fun card(context: Context, rp: Theme.ResourcesProvider?, demo: OrbDemoView.Kind, title: CharSequence, body: CharSequence): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18f).toFloat()
                setColor(Theme.getColor(Theme.key_windowBackgroundGray, rp))
            }
            setPadding(dp(14f), dp(14f), dp(14f), dp(14f))
            addView(OrbDemoView(context, demo, rp), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 128))
            addView(text(context, title, 17f, Theme.getColor(Theme.key_dialogTextBlack, rp), bold = true),
                LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 10f, 0f, 3f))
            addView(text(context, body, 14f, Theme.getColor(Theme.key_dialogTextGray2, rp)))
        }

    fun text(context: Context, s: CharSequence, sizeDp: Float, color: Int, bold: Boolean = false, centered: Boolean = false) =
        TextView(context).apply {
            text = s
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp)
            setLineSpacing(dp(2f).toFloat(), 1f)
            setTextColor(color)
            if (bold) typeface = AndroidUtilities.bold()
            if (centered) gravity = Gravity.CENTER_HORIZONTAL
        }

    fun cardParams(): LinearLayout.LayoutParams =
        LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 12f, 0f, 0f)
}
