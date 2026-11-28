/*
 OrbGram: "Read later" - a personal list of messages from different chats,
 stored only on this phone (SharedPreferences "orbgram_read_later", one JSON
 array per account). An entry is a pointer to the message plus a short preview.
*/

package com.exteragram.messenger.orbgram

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.UserConfig

object OrbReadLater {

    private const val PREFS = "orbgram_read_later"
    private const val MAX_PREVIEW = 160

    class Entry(
        val dialogId: Long,
        val messageId: Int,
        val topicId: Long,
        val title: String,
        val preview: String,
        val added: Long
    )

    private fun prefs() = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(account: Int) = "u${UserConfig.getInstance(account).getClientUserId()}"

    /** Newest first. */
    fun list(account: Int): List<Entry> = try {
        val array = JSONArray(prefs().getString(key(account), "[]"))
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Entry(o.getLong("d"), o.getInt("m"), o.optLong("t"), o.optString("title"), o.optString("preview"), o.optLong("at"))
        }
    } catch (e: Exception) {
        FileLog.e(e)
        emptyList()
    }

    @JvmStatic
    fun contains(account: Int, dialogId: Long, messageId: Int): Boolean =
        list(account).any { it.dialogId == dialogId && it.messageId == messageId }

    /** [preview] is empty for protected content. */
    @JvmStatic
    fun add(account: Int, dialogId: Long, messageId: Int, topicId: Long, title: String, preview: String) {
        val entry = Entry(dialogId, messageId, topicId, title, preview.replace('\n', ' ').take(MAX_PREVIEW), System.currentTimeMillis())
        save(account, listOf(entry) + list(account).filterNot { it.dialogId == dialogId && it.messageId == messageId })
    }

    @JvmStatic
    fun remove(account: Int, dialogId: Long, messageId: Int) {
        save(account, list(account).filterNot { it.dialogId == dialogId && it.messageId == messageId })
    }

    private fun save(account: Int, entries: List<Entry>) {
        val array = JSONArray()
        for (e in entries) {
            array.put(JSONObject()
                .put("d", e.dialogId).put("m", e.messageId).put("t", e.topicId)
                .put("title", e.title).put("preview", e.preview).put("at", e.added))
        }
        prefs().edit().putString(key(account), array.toString()).apply()
    }
}
