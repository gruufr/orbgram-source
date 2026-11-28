/*
 OrbGram: the "Read later" screen. Tap opens the message, long tap removes it
 from the list (the message itself is not touched).
*/

package com.exteragram.messenger.orbgram

import android.content.Context
import android.os.Bundle
import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.LocaleController
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.MessagesStorage
import org.telegram.messenger.R
import org.telegram.ui.ChatActivity
import org.telegram.ui.Components.Forum.ForumUtilities
import org.telegram.ui.Components.ItemOptions
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter

class OrbReadLaterActivity : BasePreferencesActivity() {

    private var entries: List<OrbReadLater.Entry> = emptyList()

    override fun getTitle(): String = getString(R.string.OrbReadLater)

    override fun onResume() {
        super.onResume()
        listView.adapter?.update(true)
    }

    override fun createView(context: Context): View {
        val view = super.createView(context)
        // OrbGram: the bottom-menu switch lives in ⋮, not in the list (so it does not get in the way)
        actionBar.createMenu().addItem(0, R.drawable.ic_ab_other).apply {
            contentDescription = getString(R.string.AccDescrMoreOptions)
            setOnClickListener { v -> showMenu(v) }
        }
        OrbReadLaterSwipe.attach(listView, ::isEntryAt, ::removeAt)
        return view
    }

    private fun showMenu(anchor: View) {
        val shown = com.exteragram.messenger.orbReadLaterTab
        ItemOptions.makeOptions(this, anchor)
            .add(if (shown) R.drawable.msg_cancel else R.drawable.menu_feature_hourglass,
                getString(if (shown) R.string.OrbReadLaterTabRemove else R.string.OrbReadLaterTabAdd)) {
                setTabShown(!shown)
            }
            .show()
    }

    /** Removes the list entry shown at this adapter position (swipe). */
    private fun removeAt(position: Int): Boolean {
        if (!isEntryAt(position)) return false
        val item = listView.adapter?.getItem(position) ?: return false
        val e = entries.getOrNull(item.id - 1) ?: return false
        OrbReadLater.remove(currentAccount, e.dialogId, e.messageId)
        listView.adapter?.update(true)
        return true
    }

    /** true for rows that are list entries (only they can be swiped away). */
    fun isEntryAt(position: Int): Boolean {
        if (position < 0) return false
        val item = listView.adapter?.getItem(position) ?: return false
        return item.id in 1..entries.size
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        entries = OrbReadLater.list(currentAccount)
        entries.forEachIndexed { i, e ->
            val preview = when {
                OrbChatLock.isLocked(currentAccount, e.dialogId) -> getString(R.string.OrbChatLockedPreview)
                e.preview.isEmpty() -> getString(R.string.OrbReadLaterNoPreview)
                else -> e.preview
            }
            items.add(uButton(i + 1, e.title, R.drawable.menu_feature_hourglass,
                value = LocaleController.formatDateAudio(e.added / 1000, false),
                subtext = preview, showDivider = i != entries.lastIndex))
        }
        items.add(UItem.asShadow(getString(if (entries.isEmpty()) R.string.OrbReadLaterEmpty else R.string.OrbReadLaterHint)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        val e = entries.getOrNull(item.id - 1) ?: return
        val args = Bundle()
        if (e.dialogId > 0) args.putLong("user_id", e.dialogId) else args.putLong("chat_id", -e.dialogId)
        args.putInt("message_id", e.messageId)
        if (!messagesController.checkCanOpenChat(args, this)) return
        val chat = ChatActivity(args)
        if (e.topicId != 0L) ForumUtilities.applyTopic(chat, MessagesStorage.TopicKey.of(e.dialogId, e.topicId))
        presentFragment(chat)
    }

    override fun onLongClick(item: UItem, view: View, position: Int, x: Float, y: Float): Boolean {
        val e = entries.getOrNull(item.id - 1) ?: return false
        ItemOptions.makeOptions(this, view)
            .add(R.drawable.msg_delete, getString(R.string.OrbReadLaterRemove), true) {
                OrbReadLater.remove(currentAccount, e.dialogId, e.messageId)
                listView.adapter?.update(true)
            }
            .show()
        return true
    }

    companion object {
        /** Shows/hides the "Read later" button in the bottom menu (applied when the main screen resumes). */
        @JvmStatic
        fun setTabShown(shown: Boolean) {
            com.exteragram.messenger.orbReadLaterTab = shown
        }
    }
}
