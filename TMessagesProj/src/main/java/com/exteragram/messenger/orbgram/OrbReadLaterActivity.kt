/*
 OrbGram: the "Read later" screen. Tap opens the message, long tap removes it
 from the list (the message itself is not touched).
*/

package com.exteragram.messenger.orbgram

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

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        entries = OrbReadLater.list(currentAccount)
        entries.forEachIndexed { i, e ->
            val preview = when {
                OrbChatLock.isLocked(currentAccount, e.dialogId) -> getString(R.string.OrbChatLockedPreview)
                e.preview.isEmpty() -> getString(R.string.OrbReadLaterNoPreview)
                else -> e.preview
            }
            items.add(uButton(i + 1, e.title, R.drawable.msg_saved,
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
}
