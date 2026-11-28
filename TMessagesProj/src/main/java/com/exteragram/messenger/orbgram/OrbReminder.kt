/*
 OrbGram: "Remind me" for a message - a forward to Saved Messages scheduled for
 the chosen time. Telegram itself sends the reminder notification, and the
 forwarded copy keeps the arrow back to the original.
*/

package com.exteragram.messenger.orbgram

import org.telegram.messenger.LocaleController
import org.telegram.messenger.LocaleController.formatString
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.MessageObject
import org.telegram.messenger.R
import org.telegram.messenger.SendMessagesHelper
import org.telegram.messenger.UserConfig
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.Components.AlertsCreator
import org.telegram.ui.Components.BulletinFactory
import java.util.Calendar

object OrbReminder {

    private const val EVENING_HOUR = 19
    private const val MORNING_HOUR = 9
    private const val HOUR_MS = 60 * 60 * 1000L

    @JvmStatic
    fun show(fragment: BaseFragment, messages: ArrayList<MessageObject>) {
        val context = fragment.parentActivity ?: return
        if (messages.isEmpty()) return
        val now = System.currentTimeMillis()

        val titles = ArrayList<CharSequence>()
        val actions = ArrayList<() -> Unit>()
        fun option(title: String, atMs: Long) {
            titles.add(title)
            actions.add { schedule(fragment, messages, (atMs / 1000).toInt()) }
        }

        option(getString(R.string.OrbRemindHour), now + HOUR_MS)
        val evening = at(0, EVENING_HOUR)
        // "this evening" only while the evening is still ahead
        if (evening > now + HOUR_MS) option(getString(R.string.OrbRemindEvening), evening)
        option(getString(R.string.OrbRemindTomorrow), at(1, MORNING_HOUR))
        titles.add(getString(R.string.OrbRemindPick))
        actions.add {
            val self = UserConfig.getInstance(fragment.currentAccount).getClientUserId()
            val picker = AlertsCreator.createScheduleDatePickerDialog(context, self, AlertsCreator.ScheduleDatePickerDelegate { _, date, _ ->
                schedule(fragment, messages, date)
            }, fragment.resourceProvider)
            fragment.showDialog(picker.create())
        }

        val dialog = AlertDialog.Builder(context, fragment.resourceProvider)
            .setTitle(getString(R.string.OrbRemind))
            .setItems(titles.toTypedArray()) { _, which -> actions[which]() }
            .create()
        fragment.showDialog(dialog)
    }

    private fun at(daysAhead: Int, hour: Int): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, daysAhead)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun schedule(fragment: BaseFragment, messages: ArrayList<MessageObject>, date: Int) {
        val account = fragment.currentAccount
        val self = UserConfig.getInstance(account).getClientUserId()
        val error = SendMessagesHelper.getInstance(account).sendMessage(messages, self, false, false, true, date, 0L)
        if (error != 0) {
            BulletinFactory.of(fragment).createSimpleBulletin(R.raw.error, getString(R.string.OrbRemindFailed)).show()
            return
        }
        val time = LocaleController.formatDateTime(date.toLong(), true)
        BulletinFactory.of(fragment).createSimpleBulletin(R.raw.done, formatString(R.string.OrbRemindSet, time)).show()
    }
}
