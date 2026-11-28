/*
 OrbGram: the "All chats" tab can be moved among folders without Telegram Premium.
 Available for the Support status (and the owner). The position is stored only on
 this phone; the server keeps the usual order ("All chats" first), because
 Telegram saves another order only for Premium users.
*/

package com.exteragram.messenger.orbgram

import android.content.Context
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.UserConfig

object OrbFolders {

    private const val PREFS = "orbgram_folders"

    private fun prefs() = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun posKey(userId: Long) = "all_pos_$userId"

    /** Can this account move "All chats" locally? (Support status) */
    @JvmStatic
    fun isAllowed(account: Int): Boolean = OrbSupport.isActive(account)

    /** Saves where "All chats" is now (after the user dragged it in the folders settings). */
    @JvmStatic
    fun savePosition(account: Int, filters: List<MessagesController.DialogFilter>) {
        val index = filters.indexOfFirst { it.isDefault }
        if (index < 0) return
        val userId = UserConfig.getInstance(account).getClientUserId()
        prefs().edit().putInt(posKey(userId), index).apply()
    }

    /**
     * Puts "All chats" to the saved place (or first, if moving is not allowed).
     * Does nothing for Premium. Returns true if the list changed.
     */
    @JvmStatic
    fun apply(account: Int, filters: ArrayList<MessagesController.DialogFilter>, premium: Boolean): Boolean {
        if (premium || filters.isEmpty()) return false
        val current = filters.indexOfFirst { it.isDefault }
        if (current < 0) return false
        val target = if (isAllowed(account)) {
            val userId = UserConfig.getInstance(account).getClientUserId()
            prefs().getInt(posKey(userId), 0).coerceIn(0, filters.size - 1)
        } else 0
        if (current == target) return false
        filters.add(target, filters.removeAt(current))
        return true
    }

    /** Order for the server: without Premium "All chats" (id 0) must stay first. */
    @JvmStatic
    fun serverOrder(filters: List<MessagesController.DialogFilter>, premium: Boolean): ArrayList<Int> {
        val order = ArrayList<Int>(filters.size)
        if (!premium) {
            filters.firstOrNull { it.isDefault }?.let { order.add(it.id) }
        }
        for (f in filters) {
            if (!premium && f.isDefault) continue
            order.add(f.id)
        }
        return order
    }

    /** Statuses changed: move "All chats" in every logged-in account. */
    @JvmStatic
    fun reapplyAll() {
        for (account in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
            val uc = UserConfig.getInstance(account)
            if (!uc.isClientActivated) continue
            val mc = MessagesController.getInstance(account)
            if (apply(account, mc.dialogFilters, uc.isPremium)) {
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogFiltersUpdated)
            }
        }
    }
}
