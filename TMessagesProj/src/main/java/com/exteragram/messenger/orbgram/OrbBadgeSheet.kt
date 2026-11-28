/*
 OrbGram: a sheet that explains a status badge (Beta / Support / official support account)
 when someone taps it in a profile or a chat.
*/

package com.exteragram.messenger.orbgram

import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.exteragram.messenger.badges.OrbStatusBadgeDrawable
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController.formatString
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.messenger.UserObject
import org.telegram.tgnet.TLRPC
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ActionBar.BottomSheet
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Stories.recorder.ButtonWithCounterView

object OrbBadgeSheet {

    @JvmStatic
    fun show(fragment: BaseFragment, kind: Int, user: TLRPC.User?, resourcesProvider: Theme.ResourcesProvider?) {
        val context = fragment.parentActivity ?: return
        val name = user?.let { UserObject.getFirstName(it) } ?: ""

        val title: String
        val text: String
        val isStaff = kind == OrbStatusBadgeDrawable.STAFF
        when (kind) {
            OrbStatusBadgeDrawable.STAFF -> {
                title = getString(R.string.OrbBadgeStaffTitle)
                text = getString(R.string.OrbBadgeStaffText)
            }
            OrbStatusBadgeDrawable.OFFICIAL -> {
                title = getString(R.string.OrbBadgeOfficialTitle)
                text = getString(R.string.OrbBadgeOfficialText)
            }
            OrbStatusBadgeDrawable.SUPPORT -> {
                title = getString(R.string.OrbBadgeSupportTitle)
                text = formatString(R.string.OrbBadgeSupportText, name)
            }
            else -> {
                title = getString(R.string.OrbBadgeBetaTitle)
                text = formatString(R.string.OrbBadgeBetaText, name)
            }
        }

        val sheet = BottomSheet(context, false, resourcesProvider)
        sheet.fixNavigationBar()

        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(AndroidUtilities.dp(24f), AndroidUtilities.dp(28f), AndroidUtilities.dp(24f), AndroidUtilities.dp(16f))
        }

        val icon = ImageView(context).apply {
            setImageDrawable(OrbStatusBadgeDrawable(kind))
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        layout.addView(icon, LayoutHelper.createLinear(84, 84, Gravity.CENTER_HORIZONTAL, 0, 0, 0, 18))

        val titleView = TextView(context).apply {
            setText(title)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20f)
            typeface = AndroidUtilities.bold()
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider))
        }
        layout.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 0f, 0f, 10f))

        val textView = TextView(context).apply {
            setText(text)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f)
            setLineSpacing(AndroidUtilities.dp(2f).toFloat(), 1f)
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider))
        }
        layout.addView(textView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 8f, 0f, 8f, 22f))

        val button = ButtonWithCounterView(context, resourcesProvider).apply {
            setText(getString(if (isStaff) R.string.OrbBadgeWriteSupport else R.string.OrbBadgeOk), false)
            setOnClickListener {
                sheet.dismiss()
                if (isStaff) OrbBugReport.openSupportChat(fragment, null)
            }
        }
        layout.addView(button, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48))

        sheet.setCustomView(layout)
        fragment.showDialog(sheet)
    }
}
