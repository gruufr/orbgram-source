/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.badges

import android.content.Context
import android.widget.FrameLayout
import com.exteragram.messenger.api.ApiController
import com.exteragram.messenger.api.db.ExteraDatabase
import com.exteragram.messenger.api.dto.BadgeDTO
import com.exteragram.messenger.api.dto.ProfileDTO
import com.exteragram.messenger.api.model.ProfileStatus
import com.exteragram.messenger.badges.source.ApiBadgeSource
import com.exteragram.messenger.components.SupporterBottomSheet
import com.exteragram.messenger.components.supporter.SupporterEnterFrom
import com.exteragram.messenger.utils.backgroundScope
import com.exteragram.messenger.utils.chats.ChatUtils
import com.exteragram.messenger.utils.network.RemoteUtils
import com.exteragram.messenger.utils.text.LocaleUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.R
import org.telegram.messenger.UserConfig
import org.telegram.messenger.UserObject
import org.telegram.tgnet.TLObject
import org.telegram.tgnet.TLRPC
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.AnimatedEmojiDrawable
import org.telegram.ui.Components.BulletinFactory
import java.util.function.Consumer

object BadgesController {

    private val scope = backgroundScope()
    private val apiBadgeSource: ApiBadgeSource

    private val trustedPluginsCache = CachedRemoteSet(RemoteUtils.TRUSTED_PLUGINS, setOf(2562664432L))

    private const val NAME_PLACEHOLDER = "{name}"

    val DEV_BADGE = BadgeDTO(5359407509327085568L, null)
    val SUPPORTER_BADGE = BadgeDTO(5391059537102927631L, null)
    val TRUSTED_BADGE = BadgeDTO(5452008215409629764L, null) // TODO: update emoji

    // Local "G" badge: a fake document id, drawn by GBadgeDrawable (see AnimatedEmojiDrawable)
    const val G_BADGE_DOC_ID = 6917842770000001L
    const val G_BADGE_USER_ID = 691784277L
    val G_BADGE = BadgeDTO(G_BADGE_DOC_ID, null)

    // OrbGram statuses: fake document ids, drawn by OrbStatusBadgeDrawable (see AnimatedEmojiDrawable)
    const val BETA_BADGE_DOC_ID = 6917842770000002L
    const val SUPPORT_BADGE_DOC_ID = 6917842770000003L
    val BETA_STATUS_BADGE = BadgeDTO(BETA_BADGE_DOC_ID, null)
    val SUPPORT_STATUS_BADGE = BadgeDTO(SUPPORT_BADGE_DOC_ID, null)

    // OrbGram: the official support account (@orbgram_support)
    const val STAFF_BADGE_DOC_ID = 6917842770000004L
    val STAFF_BADGE = BadgeDTO(STAFF_BADGE_DOC_ID, null)

    // OrbGram: the official project channel
    const val OFFICIAL_BADGE_DOC_ID = 6917842770000005L
    const val OFFICIAL_CHANNEL_ID = 5704464905L
    val OFFICIAL_BADGE = BadgeDTO(OFFICIAL_BADGE_DOC_ID, null)

    @JvmStatic
    fun isOfficialChannel(chatId: Long): Boolean = chatId == OFFICIAL_CHANNEL_ID

    /** OrbStatusBadgeDrawable kind for a fake badge document id, 0 for a normal emoji. */
    @JvmStatic
    fun orbStatusBadgeKind(documentId: Long): Int = when (documentId) {
        BETA_BADGE_DOC_ID -> OrbStatusBadgeDrawable.BETA
        SUPPORT_BADGE_DOC_ID -> OrbStatusBadgeDrawable.SUPPORT
        STAFF_BADGE_DOC_ID -> OrbStatusBadgeDrawable.STAFF
        OFFICIAL_BADGE_DOC_ID -> OrbStatusBadgeDrawable.OFFICIAL
        else -> 0
    }

    /** Status badge of a (non-owner) user: «Саппорт» wins over «Бета». */
    private fun statusBadge(userId: Long): BadgeDTO? = when {
        userId == com.exteragram.messenger.orbgram.OrbBugReport.SUPPORT_USER_ID -> STAFF_BADGE
        OrbStatuses.isSupport(userId) -> SUPPORT_STATUS_BADGE
        OrbStatuses.isBeta(userId) -> BETA_STATUS_BADGE
        else -> null
    }

    init {
        val profileDao = ExteraDatabase.getInstance().profileDao()
        apiBadgeSource = ApiBadgeSource(profileDao)

        OrbStatuses.onChanged = {
            notifyBadgesChanged()
            com.exteragram.messenger.orbgram.OrbFolders.reapplyAll()
        }
        OrbStatuses.start()

        scope.launch {
            try {
                com.exteragram.messenger.api.db.DatabaseHelper.purgeOtherUsers(G_BADGE_USER_ID)
                apiBadgeSource.loadToCache()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                FileLog.e(t)
            }
            val schemaStale = ApiController.isProfilesSchemaStale()
            AndroidUtilities.runOnUIThread {
                notifyBadgesChanged()
                if (!schemaStale) SupporterWelcomeController.check()
            }
        }
    }

    fun onProfilesSynced(profiles: List<ProfileDTO>) {
        apiBadgeSource.applySync(profiles)
        AndroidUtilities.runOnUIThread {
            notifyBadgesChanged()
            SupporterWelcomeController.check()
        }
    }

    private fun notifyBadgesChanged() {
        for (account in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
            if (UserConfig.getInstance(account).isClientActivated) {
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_EMOJI_STATUS)
            }
        }
    }

    @JvmOverloads
    fun getBadge(obj: TLObject? = UserConfig.getInstance(UserConfig.selectedAccount).currentUser): BadgeDTO? {
        try {
            val (id, isUser) = when (obj) {
                is TLRPC.User -> obj.id to true
                is TLRPC.Chat -> obj.id to false
                else -> return null
            }
            // OrbGram: у владельца — выбранный им значок (по умолчанию значок разработчика); у остальных значков нет
            if (isUser && id == G_BADGE_USER_ID) {
                return getOwnerBadge()
            }
            // OrbGram: остальным — значок статуса «Саппорт» / «Бета» (список с panel.gruu.net)
            if (isUser) {
                return statusBadge(id)
            }
            // OrbGram: значок официального канала проекта
            if (isOfficialChannel(id)) {
                return OFFICIAL_BADGE
            }
        } catch (e: Exception) {
            FileLog.e(e)
        }

        return null
    }

    @JvmOverloads
    fun hasBadge(obj: TLObject = UserConfig.getInstance(UserConfig.selectedAccount).currentUser): Boolean {
        // OrbGram: бонусы значка (без рекламы, «Сейчас играет» и т.д.) — только у владельца, значки статусов их не дают
        return peerId(obj)?.let { isOwner(it) } == true
    }

    // OrbGram: владелец считается разработчиком, остальные — без статуса
    private fun isOwner(id: Long): Boolean = id == G_BADGE_USER_ID

    fun isSupporter(id: Long): Boolean {
        return isOwner(id)
    }

    fun getNumber(id: Long): Int? {
        return if (isOwner(id)) 1 else null // OrbGram: у владельца всегда #1, у остальных номера нет
    }

    @JvmStatic
    fun getNumber(peer: TLObject?): Int? {
        return peerId(peer)?.let { getNumber(it) }
    }

    @JvmStatic
    fun formatNumber(number: Int): String {
        return "#$number"
    }

    fun isTrusted(id: Long): Boolean {
        return trustedPluginsCache.contains(id)
    }

    fun isExtera(id: Long): Boolean {
        return false // OrbGram: каналы exteraGram не помечаем как официальные
    }

    fun isExtera(chat: TLRPC.Chat?): Boolean {
        return chat?.let { isExtera(it.id) } == true
    }

    fun getDefaultBadge(peer: TLObject?): BadgeDTO? {
        val id = peerId(peer) ?: return null
        return if (isOwner(id)) DEV_BADGE else SUPPORTER_BADGE
    }

    fun getCustomBadgeId(peer: TLObject?): Long {
        val badge = getBadge(peer ?: return 0) ?: return 0
        val defaultBadge = getDefaultBadge(peer) ?: return 0
        return if (badge.documentId != defaultBadge.documentId) badge.documentId else 0
    }

    fun shouldUseSecondaryBadgeSlot(user: TLRPC.User?, badge: BadgeDTO? = getBadge(user)): Boolean {
        user ?: return false
        badge ?: return false
        return canChangeBadge(user) && (badge != getDefaultBadge(user) || isDeveloper(user))
    }

    fun getSecondaryBadge(user: TLRPC.User?): BadgeDTO? {
        val badge = getBadge(user) ?: return null
        return badge.takeIf { shouldUseSecondaryBadgeSlot(user, it) }
    }

    @JvmOverloads
    fun canChangeBadge(user: TLRPC.User = UserConfig.getInstance(UserConfig.selectedAccount).currentUser): Boolean {
        return isOwner(user.id) // OrbGram: менять значок может только владелец
    }

    fun canChangeBadge(id: Long): Boolean {
        return isOwner(id)
    }

    // OrbGram: значок владельца хранится только на этом телефоне (без бота и сервера exteraGram)
    private const val OWNER_BADGE_PREFS = "orbgram_badge"
    private const val OWNER_BADGE_ID = "document_id"
    private const val OWNER_BADGE_TEXT = "text"

    private fun ownerBadgePrefs() = ApplicationLoader.applicationContext
        .getSharedPreferences(OWNER_BADGE_PREFS, Context.MODE_PRIVATE)

    @Volatile
    private var ownerBadge: BadgeDTO? = null

    private fun getOwnerBadge(): BadgeDTO {
        ownerBadge?.let { return it }
        val prefs = ownerBadgePrefs()
        val documentId = prefs.getLong(OWNER_BADGE_ID, 0L)
        val badge = if (documentId != 0L) BadgeDTO(documentId, prefs.getString(OWNER_BADGE_TEXT, null)) else DEV_BADGE
        ownerBadge = badge
        return badge
    }

    fun updateBadge(badge: BadgeDTO?, callback: Consumer<String?>) {
        if (!canChangeBadge()) {
            callback.accept(null)
            return
        }
        val newBadge = badge ?: DEV_BADGE
        val editor = ownerBadgePrefs().edit()
        if (newBadge == DEV_BADGE) {
            editor.remove(OWNER_BADGE_ID).remove(OWNER_BADGE_TEXT)
        } else {
            editor.putLong(OWNER_BADGE_ID, newBadge.documentId).putString(OWNER_BADGE_TEXT, newBadge.text)
        }
        editor.apply()
        ownerBadge = newBadge
        AndroidUtilities.runOnUIThread { notifyBadgesChanged() }
        callback.accept("ok")
    }

    @JvmOverloads
    fun isDeveloper(user: TLRPC.User = UserConfig.getInstance(UserConfig.selectedAccount).currentUser): Boolean {
        return isOwner(user.id)
    }

    fun hasCustomBadge(peer: TLObject?): Boolean {
        val id = peerId(peer) ?: return false
        return !isOwner(id) && (!isSupporter(id) || getCustomBadgeId(peer) != 0L)
    }

    private fun peerId(peer: TLObject?): Long? = when (peer) {
        is TLRPC.User -> peer.id
        is TLRPC.Chat -> peer.id
        else -> null
    }

    @JvmOverloads
    fun openProfileBadge(
        fragment: BaseFragment,
        user: TLRPC.User?,
        resourcesProvider: Theme.ResourcesProvider?,
        enterFrom: SupporterEnterFrom? = null
    ) {
        user ?: return
        if (getBadge(user) === G_BADGE) return
        if (!isOwner(user.id)) {
            // OrbGram: значок статуса — окно с описанием, кто это
            val badge = statusBadge(user.id) ?: return
            com.exteragram.messenger.orbgram.OrbBadgeSheet.show(fragment, orbStatusBadgeKind(badge.documentId), user, resourcesProvider)
            return
        }
        val isDev = isDeveloper(user)
        if (!isDev && user.id == UserConfig.getInstance(fragment.currentAccount).clientUserId && isSupporter(user.id)) {
            SupporterBottomSheet.showAlert(fragment, null, resourcesProvider, enterFrom)
        } else if (isDev || hasCustomBadge(user)) {
            val badge = getBadge(user) ?: return
            val fallbackText = LocaleController.formatString(if (isDev) R.string.Developer else R.string.Supporter, user.first_name)
            showBadgeBulletin(fragment, badge, formatBadgeText(badge, UserObject.getUserName(user), fallbackText), resourcesProvider, fragment.currentAccount, null, if (isDev) {
                null
            } else {
                Runnable { SupporterBottomSheet.showAlert(fragment, user, resourcesProvider) }
            })
        } else {
            SupporterBottomSheet.showAlert(fragment, user, resourcesProvider, enterFrom)
        }
    }

    @JvmOverloads
    fun showBadgeBulletin(
        fragment: BaseFragment,
        chat: TLRPC.Chat?,
        resourcesProvider: Theme.ResourcesProvider? = fragment.getResourceProvider(),
        account: Int = fragment.getCurrentAccount(),
        containerLayout: FrameLayout? = null,
        showButton: Boolean? = null
    ) {
        chat ?: return
        val badge = getBadge(chat) ?: return
        showBadgeBulletin(fragment, badge, chat, resourcesProvider, account, containerLayout, showButton)
    }

    @JvmOverloads
    fun showBadgeBulletin(
        fragment: BaseFragment,
        badge: BadgeDTO,
        chat: TLRPC.Chat?,
        resourcesProvider: Theme.ResourcesProvider? = fragment.getResourceProvider(),
        account: Int = fragment.getCurrentAccount(),
        containerLayout: FrameLayout? = null,
        showButton: Boolean? = null
    ) {
        chat ?: return
        if (isOfficialChannel(chat.id)) {
            // OrbGram: окно с пояснением, что это настоящий канал
            com.exteragram.messenger.orbgram.OrbBadgeSheet.show(fragment, OrbStatusBadgeDrawable.OFFICIAL, null, resourcesProvider)
            return
        }
        val isExtera = isExtera(chat)
        val isTrusted = isTrusted(chat.id)
        val fallbackText = if (isExtera) {
            LocaleController.formatString(R.string.OfficialChannel, chat.title)
        } else if (isTrusted) {
            LocaleController.getString(R.string.PluginSourceTrustedInfo)
        } else {
            LocaleController.formatString(R.string.Supporter, chat.title)
        }
        val text = formatBadgeText(badge, chat.title, fallbackText)
        val btn = showButton ?: !(isExtera || isTrusted)
        showBadgeBulletin(fragment, badge, text, resourcesProvider, account, containerLayout, if (btn) {
            Runnable { SupporterBottomSheet.showAlert(fragment, chat, resourcesProvider) }
        } else {
            null
        })
    }

    private fun showBadgeBulletin(
        fragment: BaseFragment,
        badge: BadgeDTO,
        text: CharSequence,
        resourcesProvider: Theme.ResourcesProvider?,
        account: Int,
        containerLayout: FrameLayout?,
        onButton: Runnable?
    ) {
        val bulletinFactory = if (containerLayout != null) {
            BulletinFactory.of(containerLayout, resourcesProvider)
        } else {
            BulletinFactory.of(fragment)
        }
        val bulletin = bulletinFactory.createEmojiBulletin(
            AnimatedEmojiDrawable.findDocument(account, badge.documentId),
            text,
            if (onButton != null) LocaleController.getString(R.string.FragmentUsernameOpen) else null,
            onButton
        )
        if (onButton == null) {
            bulletin.wrapContent()
        }
        bulletin.show()
    }

    @JvmStatic
    fun formatBadgeCaption(text: String, name: String?, fragment: BaseFragment? = null, onClick: Runnable? = null): CharSequence {
        return LocaleUtils.fullyFormatText(text.replace(NAME_PLACEHOLDER, name.orEmpty()), fragment, onClick)
    }

    private fun formatBadgeText(badge: BadgeDTO, name: String?, fallbackText: CharSequence): CharSequence {
        return badge.text?.let { formatBadgeCaption(it, name) } ?: fallbackText
    }
}