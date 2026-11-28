/*
 OrbGram: "What's new" - feature cards with mini demos ([HIGHLIGHTS], update them
 for every release) and the release history built into the APK
 (assets/orbgram_changelog.md, written by release-orbgram.ps1 before each build).
 It is always an item in OrbGram Settings. It pops up by itself only after an
 update to a release (a version name without "beta"); betas never show it, except
 the one-time test in the first beta with this screen.
*/

package com.exteragram.messenger.orbgram

import android.content.Context
import android.content.DialogInterface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.BuildVars
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.messenger.SharedConfig
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.LaunchActivity
import org.telegram.ui.Stories.recorder.ButtonWithCounterView

object OrbWhatsNew {

    private const val PREFS = "orbgram_whatsnew"
    private const val P_SEEN = "seen_code"
    private const val P_AUTO = "auto_code"
    private const val P_TEST = "test_popup_shown"
    private const val MAX_VERSIONS = 15
    private const val AUTO_DELAY_MS = 1200L

    /** One-time test of the pop-up in the first beta builds with this screen (1.2 beta is code 7319). */
    private val TEST_CODES = 7320..7322

    private class Highlight(val demo: OrbDemoView.Kind, val title: Int, val text: Int)

    // the first release: an overview of what makes OrbGram different
    private val HIGHLIGHTS = listOf(
        Highlight(OrbDemoView.Kind.PRIVACY, R.string.OrbNewPrivacyTitle, R.string.OrbNewPrivacyText),
        Highlight(OrbDemoView.Kind.LOCK, R.string.OrbNewLockTitle, R.string.OrbNewLockText),
        Highlight(OrbDemoView.Kind.NOTE, R.string.OrbNewNoteTitle, R.string.OrbNewNoteText),
        Highlight(OrbDemoView.Kind.READ_LATER, R.string.OrbReadLater, R.string.OrbNewReadLaterText),
        Highlight(OrbDemoView.Kind.REMIND, R.string.OrbRemind, R.string.OrbNewRemindText),
        Highlight(OrbDemoView.Kind.FABS, R.string.OrbNewFabsTitle, R.string.OrbNewFabsText),
        Highlight(OrbDemoView.Kind.IDEA, R.string.OrbNewSupportTitle, R.string.OrbNewSupportText),
    )

    /** Shown only to "Support" accounts: offline voice transcription and the movable "All chats" tab. */
    private val SUPPORT_HINTS = listOf(
        Highlight(OrbDemoView.Kind.SPEECH, R.string.OrbNewSpeechTitle, R.string.OrbNewSpeechText),
        Highlight(OrbDemoView.Kind.FOLDERS, R.string.OrbNewFoldersTitle, R.string.OrbNewFoldersText),
    )

    class Release(val title: String, val date: String, val items: List<String>)

    private fun prefs() = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** true until "What's new" was opened in this version. */
    @JvmStatic
    fun hasUnseen(): Boolean = prefs().getInt(P_SEEN, 0) != BuildVars.BUILD_VERSION

    private fun markSeen() = prefs().edit().putInt(P_SEEN, BuildVars.BUILD_VERSION).apply()

    /** Called when the chat list comes to the screen: the welcome screen or the pop-up, if it is time. */
    @JvmStatic
    fun onMainScreen() {
        AndroidUtilities.runOnUIThread({ autoShow() }, AUTO_DELAY_MS)
    }

    private fun autoShow() {
        if (SharedConfig.appLocked) return
        val fragment = LaunchActivity.getSafeLastFragment() ?: return
        if (fragment.visibleDialog != null) return
        if (OrbCrashReport.offer(fragment)) return
        val code = BuildVars.BUILD_VERSION
        if (OrbWelcome.isPending()) {
            // a clean install: greet instead of listing changes
            if (OrbWelcome.show(fragment)) prefs().edit().putInt(P_AUTO, code).apply()
            return
        }
        if (prefs().getInt(P_AUTO, 0) == code) return
        val release = !BuildVars.BUILD_VERSION_STRING.contains("beta", ignoreCase = true)
        val test = code in TEST_CODES && !prefs().getBoolean(P_TEST, false)
        if (!release && !test) return
        if (show(fragment, null)) {
            prefs().edit().putInt(P_AUTO, code).putBoolean(P_TEST, test || prefs().getBoolean(P_TEST, false)).apply()
        }
    }

    @JvmStatic
    fun load(): List<Release> {
        val text = try {
            ApplicationLoader.applicationContext.assets.open("orbgram_changelog.md").bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Exception) {
            FileLog.e(e)
            return emptyList()
        }
        val out = ArrayList<Release>()
        var title: String? = null
        var date = ""
        var items = ArrayList<String>()
        fun flush() {
            title?.let { out.add(Release(it, date, items)) }
        }
        for (raw in text.lines()) {
            val line = raw.trim()
            if (line.startsWith("## ")) {
                flush()
                // "## 1.0 beta (14) - 2026-11-26 12:56"
                val head = line.removePrefix("## ")
                val dash = head.lastIndexOf(" - ")
                title = if (dash > 0) head.substring(0, dash) else head
                date = if (dash > 0) head.substring(dash + 3).substringBefore(' ') else ""
                items = ArrayList()
            } else if (line.startsWith("- ") && title != null) {
                items.add(line.removePrefix("- "))
            }
        }
        flush()
        return out.take(MAX_VERSIONS)
    }

    /** @return false if the sheet could not be shown now. */
    @JvmStatic
    fun show(fragment: BaseFragment, onClosed: Runnable?): Boolean {
        val context = fragment.parentActivity ?: return false
        val rp = fragment.resourceProvider
        val built = OrbSheet.create(context, rp)
        built.sheet.setOnDismissListener(DialogInterface.OnDismissListener { onClosed?.run() })

        built.content.addView(OrbSheet.banner(context, rp, getString(R.string.OrbWhatsNew), "OrbGram ${BuildVars.BUILD_VERSION_STRING}"))
        val cards = if (OrbSupport.isActive()) HIGHLIGHTS + SUPPORT_HINTS else HIGHLIGHTS
        for (h in cards) {
            built.content.addView(OrbSheet.card(context, rp, h.demo, getString(h.title), getString(h.text)), OrbSheet.cardParams())
        }
        addHistory(context, rp, built.content)

        val button = ButtonWithCounterView(context, rp).apply {
            setText(getString(R.string.OrbBadgeOk), false)
            setOnClickListener { built.sheet.dismiss() }
        }
        built.buttons.addView(button, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, Gravity.CENTER, 16, 10, 16, 12))

        if (fragment.showDialog(built.sheet) == null) return false
        markSeen()
        return true
    }

    /** The release history, folded under a button. */
    private fun addHistory(context: Context, rp: Theme.ResourcesProvider?, content: LinearLayout) {
        val releases = load()
        val black = Theme.getColor(Theme.key_dialogTextBlack, rp)
        val blue = Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader, rp)
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(AndroidUtilities.dp(6f), 0, AndroidUtilities.dp(6f), 0)
            visibility = View.GONE
        }
        if (releases.isEmpty()) {
            list.addView(OrbSheet.text(context, getString(R.string.OrbWhatsNewEmpty), 14f, black))
        }
        for (r in releases) {
            val head = if (r.date.isNotEmpty()) "${r.title} · ${r.date}" else r.title
            list.addView(OrbSheet.text(context, head, 15f, blue, bold = true),
                LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 14f, 0f, 4f))
            for (item in r.items) {
                list.addView(OrbSheet.text(context, "•  $item", 14f, black),
                    LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 0f, 0f, 3f))
            }
        }
        val toggle = OrbSheet.text(context, getString(R.string.OrbWhatsNewHistory), 15f, blue, bold = true, centered = true).apply {
            setPadding(0, AndroidUtilities.dp(14f), 0, AndroidUtilities.dp(10f))
            setOnClickListener {
                list.visibility = View.VISIBLE
                visibility = View.GONE
            }
        }
        content.addView(toggle, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
        content.addView(list, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
    }
}
