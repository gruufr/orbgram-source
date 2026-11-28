/*
 OrbGram: a short welcome (three screens) after a clean install:
 what the app is, where its settings are, where to write for help.
 Can be opened again from OrbGram Settings.
*/

package com.exteragram.messenger.orbgram

import android.content.Context
import android.view.Gravity
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Stories.recorder.ButtonWithCounterView

object OrbWelcome {

    private const val PREFS = "orbgram_welcome"
    private const val P_SHOWN = "shown"

    private class Page(val demo: OrbDemoView.Kind, val title: Int, val text: Int)

    private val PAGES = listOf(
        Page(OrbDemoView.Kind.HELLO, R.string.OrbWelcomeAboutTitle, R.string.OrbWelcomeAboutText),
        Page(OrbDemoView.Kind.SETTINGS, R.string.OrbWelcomeSettingsTitle, R.string.OrbWelcomeSettingsText),
        Page(OrbDemoView.Kind.IDEA, R.string.OrbWelcomeHelpTitle, R.string.OrbWelcomeHelpText),
    )

    private fun prefs() = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Never shown yet and the app was installed, not updated. */
    fun isPending(): Boolean {
        if (prefs().getBoolean(P_SHOWN, false)) return false
        return try {
            val context = ApplicationLoader.applicationContext
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.firstInstallTime == info.lastUpdateTime
        } catch (e: Exception) {
            FileLog.e(e)
            false
        }
    }

    /** @return false if the sheet could not be shown now. */
    fun show(fragment: BaseFragment): Boolean {
        val context = fragment.parentActivity ?: return false
        val rp = fragment.resourceProvider
        val built = OrbSheet.create(context, rp)
        val button = ButtonWithCounterView(context, rp)
        var index = 0

        fun showPage() {
            val page = PAGES[index]
            built.content.removeAllViews()
            built.content.addView(OrbSheet.banner(context, rp, getString(R.string.OrbWelcomeTitle), "${index + 1} / ${PAGES.size}"))
            built.content.addView(OrbSheet.card(context, rp, page.demo, getString(page.title), getString(page.text)), OrbSheet.cardParams())
            button.setText(getString(if (index == PAGES.lastIndex) R.string.OrbWelcomeStart else R.string.OrbReportBugNext), false)
        }

        button.setOnClickListener {
            if (index == PAGES.lastIndex) {
                built.sheet.dismiss()
            } else {
                index++
                showPage()
            }
        }
        built.buttons.addView(button, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, Gravity.CENTER, 16, 10, 16, 12))
        showPage()

        if (fragment.showDialog(built.sheet) == null) return false
        prefs().edit().putBoolean(P_SHOWN, true).apply()
        return true
    }
}
