/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.preferences

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import com.exteragram.messenger.plugins.PluginsController
import com.exteragram.messenger.plugins.ui.PluginsActivity
import com.exteragram.messenger.preferences.appearance.AppearancePreferencesActivity
import com.exteragram.messenger.preferences.chats.ChatsPreferencesActivity
import com.exteragram.messenger.badges.OrbStatuses
import com.exteragram.messenger.orbgram.OrbBugReport
import com.exteragram.messenger.orbgram.OrbWhatsNew
import com.exteragram.messenger.preferences.components.HeaderSettingsCell
import com.exteragram.messenger.updater.OrbUpdater
import com.exteragram.messenger.updater.OrbUpdateProgressView
import com.exteragram.messenger.useSystemIconShape
import com.exteragram.messenger.utils.addIf
import com.exteragram.messenger.utils.system.VibratorUtils
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.BuildVars
import org.telegram.messenger.LocaleController.formatString
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.messenger.browser.Browser
import org.telegram.ui.ActionBar.ActionBar
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import org.telegram.ui.LaunchActivity
import java.util.ArrayList

private const val EXTERAGRAM_URL = "https://github.com/exteraSquad/exteraGram"

class MainPreferencesActivity : BasePreferencesActivity() {

    enum class PreferenceItem {
        HEADER_CELL,
        GENERAL_CATEGORY,
        APPEARANCE_CATEGORY,
        CHATS_CATEGORY,
        PLUGINS_CATEGORY,
        OTHER_CATEGORY,
        ORB_UPDATE,
        ORB_BETA,
        ORB_STATUSES,
        ORB_REPORT_BUG,
        ORB_WHATS_NEW,
        ORB_IDEA,
        ORB_READ_LATER,
        ORB_WELCOME,
        ORB_READ_LATER_TAB;

        val id: Int = ordinal + 1
    }

    private lateinit var headerSettingsCell: HeaderSettingsCell
    private var progressView: OrbUpdateProgressView? = null

    override fun getTitle(): String = getString(R.string.Preferences)
    override fun needHideTitle(): Boolean = true

    override fun onFragmentDestroy() {
        OrbUpdater.listener = null
        super.onFragmentDestroy()
    }

    override fun createView(context: Context): View {
        headerSettingsCell = HeaderSettingsCell(context)
        fragmentView = super.createView(context)
        if (parentLayout?.isRightLayout == true) actionBar.setBackButtonImage(R.drawable.ic_ab_close)
        if (OrbUpdater.isAllowed()) {
            OrbUpdater.listener = { listView.adapter?.update(true) }
            if (OrbUpdater.state == OrbUpdater.State.IDLE || OrbUpdater.state == OrbUpdater.State.ERROR) OrbUpdater.check()
        }
        return fragmentView
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asCustomShadow(headerSettingsCell, 198).setId(PreferenceItem.HEADER_CELL.id))

        items.add(UItem.asHeader(getString(R.string.Categories)))
        items.add(uButton(PreferenceItem.GENERAL_CATEGORY, getString(R.string.General), R.drawable.msg_media, linkAlias = "general"))
        items.add(uButton(PreferenceItem.APPEARANCE_CATEGORY, getString(R.string.Appearance), R.drawable.msg_theme, linkAlias = "appearance"))
        items.add(uButton(PreferenceItem.CHATS_CATEGORY, getString(R.string.SearchAllChatsShort), R.drawable.msg_discussion, linkAlias = "chats"))
        items.addIf(PluginsController.isPluginEngineSupported(), uButton(PreferenceItem.PLUGINS_CATEGORY, getString(R.string.Plugins), R.drawable.msg_plugins, linkAlias = "plugins"))
        items.add(uButton(PreferenceItem.OTHER_CATEGORY, getString(R.string.LocalOther), R.drawable.msg_fave, linkAlias = "other"))
        items.add(UItem.asShadow())

        // OrbGram: in-app updates (betas for the Beta status) and the status list
        if (OrbUpdater.isAllowed()) {
            items.add(UItem.asHeader(getString(R.string.OrbUpdates)))
            items.add(orbUpdateItem())
            if (OrbUpdater.canGetBeta()) {
                items.add(uCheck(PreferenceItem.ORB_BETA, getString(R.string.OrbBetaUpdates), OrbUpdater.betaEnabled,
                    subtext = getString(R.string.OrbBetaUpdatesInfo), searchable = false))
            }
            items.add(uButton(PreferenceItem.ORB_STATUSES, getString(R.string.OrbRefreshStatuses), R.drawable.msg_reactions2, searchable = false, showDivider = false))
            items.add(UItem.asShadow())
        }

        // OrbGram: what's new (marked until opened in this version) and a bug report to the support account
        items.add(UItem.asHeader("OrbGram"))
        items.add(uButton(PreferenceItem.ORB_WHATS_NEW, getString(R.string.OrbWhatsNew), R.drawable.msg_info,
            subtext = if (OrbWhatsNew.hasUnseen()) getString(R.string.OrbWhatsNewUnseen) else null,
            value = BuildVars.BUILD_VERSION_STRING, accent = OrbWhatsNew.hasUnseen(), searchable = false))
        items.add(uButton(PreferenceItem.ORB_READ_LATER, getString(R.string.OrbReadLater), R.drawable.menu_feature_hourglass, searchable = false))
        items.add(uCheck(PreferenceItem.ORB_READ_LATER_TAB, getString(R.string.OrbReadLaterTabSetting), com.exteragram.messenger.orbReadLaterTab, searchable = false))
        items.add(uButton(PreferenceItem.ORB_WELCOME, getString(R.string.OrbWelcomeShow), R.drawable.msg_info, searchable = false))
        items.add(uButton(PreferenceItem.ORB_IDEA, getString(R.string.OrbSuggestIdea), R.drawable.menu_lightbulb,
            subtext = getString(R.string.OrbSuggestIdeaInfoShort), searchable = false))
        items.add(uButton(PreferenceItem.ORB_REPORT_BUG, getString(R.string.OrbReportBug), R.drawable.msg_report,
            subtext = getString(R.string.OrbReportBugInfoShort), searchable = false, showDivider = false))
        // OrbGram: about - unofficial client + required credit to exteraGram (ADDITIONAL_TERMS.md, section 1)
        items.add(UItem.asShadow(aboutText()))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > PreferenceItem.entries.size) return
        val clickedItem = PreferenceItem.entries[item.id - 1]
        when (clickedItem) {
            PreferenceItem.HEADER_CELL -> if (!BuildVars.PM_BUILD) (parentActivity as? LaunchActivity)?.checkAppUpdate(true)
            PreferenceItem.GENERAL_CATEGORY -> presentFragment(GeneralPreferencesActivity())
            PreferenceItem.APPEARANCE_CATEGORY -> presentFragment(AppearancePreferencesActivity())
            PreferenceItem.CHATS_CATEGORY -> presentFragment(ChatsPreferencesActivity())
            PreferenceItem.PLUGINS_CATEGORY -> presentFragment(PluginsActivity())
            PreferenceItem.OTHER_CATEGORY -> presentFragment(OtherPreferencesActivity())
            PreferenceItem.ORB_UPDATE -> when (OrbUpdater.state) {
                OrbUpdater.State.AVAILABLE -> parentActivity?.let { OrbUpdater.downloadAndInstall(it) }
                OrbUpdater.State.CHECKING, OrbUpdater.State.DOWNLOADING -> {}
                else -> OrbUpdater.check()
            }
            PreferenceItem.ORB_BETA -> {
                OrbUpdater.betaEnabled = !OrbUpdater.betaEnabled
                listView.adapter?.update(true)
            }
            PreferenceItem.ORB_STATUSES -> OrbStatuses.refreshNow { ok ->
                if (fragmentView == null) return@refreshNow
                BulletinFactory.of(this).createSimpleBulletin(
                    if (ok) R.raw.done else R.raw.error,
                    getString(if (ok) R.string.OrbStatusesUpdated else R.string.OrbStatusesFailed)
                ).show()
                listView.adapter?.update(true)
            }
            PreferenceItem.ORB_REPORT_BUG -> OrbBugReport.start(this)
            PreferenceItem.ORB_WHATS_NEW -> OrbWhatsNew.show(this) { listView.adapter?.update(true) }
            PreferenceItem.ORB_IDEA -> com.exteragram.messenger.orbgram.OrbIdea.start(this)
            PreferenceItem.ORB_READ_LATER -> presentFragment(com.exteragram.messenger.orbgram.OrbReadLaterActivity())
            PreferenceItem.ORB_WELCOME -> com.exteragram.messenger.orbgram.OrbWelcome.show(this)
            PreferenceItem.ORB_READ_LATER_TAB -> toggleBooleanSettingAndRefresh(item) {
                com.exteragram.messenger.orbgram.OrbReadLaterActivity.setTabShown(it)
            }
        }
    }

    override fun onLongClick(item: UItem, view: View, position: Int, x: Float, y: Float): Boolean {
        if (item.id <= 0 || item.id > PreferenceItem.entries.size) return false
        val clickedItem = PreferenceItem.entries[item.id - 1]
        if (clickedItem == PreferenceItem.HEADER_CELL) {
            useSystemIconShape = !useSystemIconShape
            view.performHapticFeedback(VibratorUtils.getType(HapticFeedbackConstants.KEYBOARD_TAP), HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
            view.invalidate()
            return true
        }
        return super.onLongClick(item, view, position, x, y)
    }

    private fun aboutText(): CharSequence = AndroidUtilities.replaceSingleTag(
        formatString(R.string.OrbAbout, BuildVars.BUILD_VERSION_STRING),
        Theme.key_windowBackgroundWhiteBlueText4, AndroidUtilities.REPLACING_TAG_TYPE_LINK
    ) { parentActivity?.let { Browser.openUrl(it, EXTERAGRAM_URL) } }

    private fun orbUpdateItem(): UItem {
        val current = BuildVars.BUILD_VERSION_STRING
        val info = OrbUpdater.latest
        val err = OrbUpdater.error
        return when (OrbUpdater.state) {
            OrbUpdater.State.CHECKING -> uButton(PreferenceItem.ORB_UPDATE, getString(R.string.OrbChecking), R.drawable.msg_retry, value = current, searchable = false)
            OrbUpdater.State.DOWNLOADING -> {
                // OrbGram: a bar that fills from left to right instead of a bare percent
                val v = progressView ?: OrbUpdateProgressView(listView.context, resourceProvider).also { progressView = it }
                v.setProgress(info?.versionName ?: "", OrbUpdater.progress)
                UItem.asCustom(PreferenceItem.ORB_UPDATE.id, v)
            }
            OrbUpdater.State.AVAILABLE -> uButton(
                PreferenceItem.ORB_UPDATE, formatString(R.string.OrbUpdateTo, info?.versionName ?: ""), R.drawable.msg_download,
                subtext = err ?: info?.notes?.takeIf { it.isNotBlank() } ?: getString(R.string.OrbTapToInstall),
                searchable = false, accent = true
            )
            OrbUpdater.State.LATEST -> uButton(PreferenceItem.ORB_UPDATE, getString(R.string.OrbCheckUpdates), R.drawable.msg_retry, subtext = formatString(R.string.OrbLatest, current), searchable = false)
            OrbUpdater.State.ERROR -> uButton(PreferenceItem.ORB_UPDATE, getString(R.string.OrbCheckUpdates), R.drawable.msg_retry, subtext = err ?: getString(R.string.OrbCheckFailed), searchable = false)
            OrbUpdater.State.IDLE -> uButton(PreferenceItem.ORB_UPDATE, getString(R.string.OrbCheckUpdates), R.drawable.msg_retry, value = current, searchable = false)
        }
    }

    override fun getListTopPadding(topInset: Int): Int =
        topInset + ActionBar.getCurrentActionBarHeight() - AndroidUtilities.dp(20f)
}
