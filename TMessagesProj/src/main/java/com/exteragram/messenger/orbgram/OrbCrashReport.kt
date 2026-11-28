/*
 OrbGram: crash report. When the app falls with an error, the error text is kept
 on the phone. At the next start the user is asked whether to send it to the
 OrbGram support chat; the message is only put into the input field, the user
 presses "send" there. Native crashes and freezes (ANR) are not caught.
*/

package com.exteragram.messenger.orbgram

import android.content.Context
import android.os.Build
import android.util.Log
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.BuildVars
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.BaseFragment

object OrbCrashReport {

    private const val PREFS = "orbgram_crash"
    private const val P_REPORT = "report"
    /** The whole message has to fit into one Telegram message (4096). */
    private const val MAX_TRACE = 3000

    private var installed = false

    private fun prefs() = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @JvmStatic
    fun install() {
        if (installed) return
        installed = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                save(error)
            } catch (ignored: Throwable) {
                // never get in the way of the system handler
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun save(error: Throwable) {
        val trace = Log.getStackTraceString(error)
        // the root cause is at the end: keep both the start and the end
        val short = if (trace.length <= MAX_TRACE) trace
            else trace.take(MAX_TRACE / 2) + "\n...\n" + trace.takeLast(MAX_TRACE / 2)
        val report = "#crash OrbGram\n\n" +
            "${BuildVars.BUILD_VERSION_STRING} (${BuildVars.BUILD_VERSION})\n" +
            "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n\n" +
            short
        // commit, not apply: the process is about to die
        prefs().edit().putString(P_REPORT, report).commit()
    }

    /** Asks about the last crash, once. @return true if the question was shown. */
    fun offer(fragment: BaseFragment): Boolean {
        val report = prefs().getString(P_REPORT, null) ?: return false
        val context = fragment.parentActivity ?: return false
        val dialog = AlertDialog.Builder(context, fragment.resourceProvider).apply {
            setTitle(getString(R.string.OrbCrashTitle))
            setMessage(getString(R.string.OrbCrashText))
            setPositiveButton(getString(R.string.OrbCrashSend)) { _, _ ->
                OrbBugReport.openSupportChat(fragment, report)
            }
            setNegativeButton(getString(R.string.Cancel), null)
        }.create()
        if (fragment.showDialog(dialog) == null) return false
        prefs().edit().remove(P_REPORT).apply()
        return true
    }
}
