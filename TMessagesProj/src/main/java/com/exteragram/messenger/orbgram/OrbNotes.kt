/*
 OrbGram: private notes about people ("Sasha's brother").
 Stored only on this phone (SharedPreferences "orbgram_notes", key "u<userId>"),
 never sent anywhere. Included in the settings backup file.
*/

package com.exteragram.messenger.orbgram

import android.content.Context
import android.view.View
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.ItemOptions

object OrbNotes {

    const val CONFIG_NAME = "orbgram_notes"
    const val MAX_LENGTH = 2000
    private val KEY_PATTERN = Regex("^u\\d{1,20}$")

    @JvmStatic
    fun isNoteKey(key: String?): Boolean = key != null && KEY_PATTERN.matches(key)

    @JvmStatic
    fun isValidNote(value: String?): Boolean = !value.isNullOrBlank() && value.length <= MAX_LENGTH

    private fun prefs() = ApplicationLoader.applicationContext.getSharedPreferences(CONFIG_NAME, Context.MODE_PRIVATE)

    @JvmStatic
    fun get(userId: Long): String? = prefs().getString("u$userId", null)?.takeIf { it.isNotBlank() }

    @JvmStatic
    fun has(userId: Long): Boolean = userId > 0 && get(userId) != null

    @JvmStatic
    fun set(userId: Long, text: String?) {
        val value = text?.trim()
        prefs().edit().apply {
            if (value.isNullOrEmpty()) remove("u$userId") else putString("u$userId", value.take(MAX_LENGTH))
        }.apply()
    }

    /** Add / edit dialog. [onChanged] runs after the note was saved or removed. */
    @JvmStatic
    fun showEditDialog(fragment: BaseFragment, userId: Long, onChanged: Runnable?) {
        val current = get(userId)
        OrbInputDialog.show(
            fragment,
            title = getString(if (current == null) R.string.OrbNoteAdd else R.string.OrbNoteEdit),
            hint = getString(R.string.OrbNoteHint),
            initial = current,
            maxLength = MAX_LENGTH,
            positiveText = getString(R.string.Save),
            allowEmpty = true,
            message = getString(R.string.OrbNoteInfo)
        ) { text ->
            set(userId, text)
            onChanged?.run()
        }
    }

    /** Copy / edit / delete menu for the note row in a profile. */
    @JvmStatic
    fun showOptions(fragment: BaseFragment, view: View, userId: Long, onChanged: Runnable?) {
        val note = get(userId) ?: return
        ItemOptions.makeOptions(fragment, view)
            .setLongPressSelectionEnabled(false)
            .add(R.drawable.msg_copy, getString(R.string.Copy)) {
                AndroidUtilities.addToClipboard(note)
                BulletinFactory.of(fragment).createCopyBulletin(getString(R.string.TextCopied)).show()
            }
            .add(R.drawable.msg_edit, getString(R.string.Edit)) { showEditDialog(fragment, userId, onChanged) }
            .add(R.drawable.msg_delete, getString(R.string.Delete), true) {
                val context = fragment.context ?: return@add
                AlertDialog.Builder(context, fragment.resourceProvider)
                    .setTitle(getString(R.string.OrbNoteRemoveTitle))
                    .setMessage(getString(R.string.OrbNoteRemoveText))
                    .setPositiveButton(getString(R.string.Delete)) { _, _ ->
                        set(userId, null)
                        onChanged?.run()
                    }
                    .setNegativeButton(getString(R.string.Cancel), null)
                    .makeRed(AlertDialog.BUTTON_POSITIVE)
                    .let { fragment.showDialog(it.create()) }
            }
            .show()
    }
}
