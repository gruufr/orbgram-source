/*
 OrbGram: "Report a bug" - the user writes a few words, then a chat with the
 OrbGram support account opens with a ready message (text + app version +
 phone model + Android version). The user sends it themselves.
 A screenshot can be added: the picture opens in the support chat with the
 message as its caption, and the user presses "send" there.
*/

package com.exteragram.messenger.orbgram

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.BuildVars
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController.formatString
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.MessagesController
import org.telegram.messenger.R
import org.telegram.messenger.SendMessagesHelper
import org.telegram.messenger.UserConfig
import org.telegram.messenger.browser.Browser
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ChatActivity
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.LaunchActivity

object OrbBugReport {

    /** Telegram ID of the OrbGram support account. */
    const val SUPPORT_USER_ID = 7583663020L

    /**
     * Username of the support account (without @). Used when the app does not
     * know the account yet (a chat can be opened by ID only if Telegram has
     * already shown this account to the user). Empty = not set.
     */
    const val SUPPORT_USERNAME = "orbgram_support"

    private const val PICK_REQUEST = 21777
    /** Telegram's limit for a photo caption without Premium. */
    private const val MAX_CAPTION = 1024

    /** The message waiting for the picked screenshot. */
    private var pendingCaption: String? = null

    @JvmStatic
    fun start(fragment: BaseFragment) {
        OrbInputDialog.show(
            fragment,
            title = getString(R.string.OrbReportBug),
            hint = getString(R.string.OrbReportBugHint),
            initial = null,
            maxLength = 2000,
            positiveText = getString(R.string.OrbReportBugNext),
            allowEmpty = false,
            message = getString(R.string.OrbReportBugInfo),
            neutralText = getString(R.string.OrbAddScreenshot),
            onNeutral = { text -> pickScreenshot(fragment, buildMessage(text)) }
        ) { text -> openSupportChat(fragment, buildMessage(text)) }
    }

    /** Opens the system picture picker. @return false if it could not be opened or the text does not fit under a picture. */
    fun pickScreenshot(fragment: BaseFragment, message: String): Boolean {
        if (message.length > MAX_CAPTION) {
            BulletinFactory.of(fragment).createSimpleBulletin(R.raw.error, getString(R.string.OrbScreenshotTooLong)).show()
            return false
        }
        val activity = fragment.parentActivity ?: return false
        return try {
            activity.startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), PICK_REQUEST)
            pendingCaption = message
            true
        } catch (e: Exception) {
            FileLog.e(e)
            false
        }
    }

    /** Called by LaunchActivity. @return true if the result was ours. */
    @JvmStatic
    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != PICK_REQUEST) return false
        val caption = pendingCaption ?: return true
        pendingCaption = null
        val uri = data?.data
        if (resultCode != Activity.RESULT_OK || uri == null) return true
        // give the activity a moment to come back to the screen
        AndroidUtilities.runOnUIThread({ openWithScreenshot(uri, caption) }, 300)
        return true
    }

    private fun openWithScreenshot(uri: Uri, caption: String) {
        val fragment = LaunchActivity.getSafeLastFragment() ?: return
        val controller = MessagesController.getInstance(UserConfig.selectedAccount)
        fun open() {
            val chat = ChatActivity(Bundle().apply { putLong("user_id", SUPPORT_USER_ID) })
            if (!fragment.presentFragment(chat)) return
            val photo = SendMessagesHelper.SendingMediaInfo()
            photo.uri = uri
            AndroidUtilities.runOnUIThread({ chat.openPhotosEditor(arrayListOf(photo), caption) }, 500)
        }
        if (controller.getUser(SUPPORT_USER_ID) != null) {
            open()
            return
        }
        controller.userNameResolver.resolve(SUPPORT_USERNAME) { id ->
            if (id == SUPPORT_USER_ID) {
                open()
            } else {
                BulletinFactory.of(fragment).createSimpleBulletin(R.raw.error, getString(R.string.OrbScreenshotFailed)).show()
            }
        }
    }

    @JvmStatic
    fun buildMessage(text: String): String {
        val device = listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { !it.isNullOrBlank() }
            .joinToString(" ")
            .let { s -> s.replaceFirstChar { it.uppercase() } }
        return buildString {
            append("#bug OrbGram\n\n")
            append(text)
            append("\n\n")
            append(formatString(R.string.OrbReportBugVersion, BuildVars.BUILD_VERSION_STRING, BuildVars.BUILD_VERSION)).append('\n')
            append(formatString(R.string.OrbReportBugDevice, device)).append('\n')
            append(formatString(R.string.OrbReportBugAndroid, Build.VERSION.RELEASE, Build.VERSION.SDK_INT))
        }
    }

    /** Opens the chat with the support account; [message] (if any) is put into the input field. */
    @JvmStatic
    fun openSupportChat(fragment: BaseFragment, message: String?) {
        val user = MessagesController.getInstance(UserConfig.selectedAccount).getUser(SUPPORT_USER_ID)
        when {
            user != null -> {
                val args = Bundle().apply {
                    putLong("user_id", SUPPORT_USER_ID)
                    if (message != null) putString("start_text", message)
                }
                fragment.presentFragment(ChatActivity(args))
            }
            SUPPORT_USERNAME.isNotEmpty() -> {
                val context = fragment.parentActivity ?: return
                Browser.openUrl(context, "https://t.me/$SUPPORT_USERNAME" + (if (message != null) "?text=" + Uri.encode(message) else ""))
            }
            message != null -> {
                // The support account is unknown to this app and has no username:
                // copy the report so the user can paste it.
                AndroidUtilities.addToClipboard(message)
                BulletinFactory.of(fragment).createSimpleBulletin(R.raw.error, getString(R.string.OrbReportBugCopied)).show()
            }
        }
    }
}
