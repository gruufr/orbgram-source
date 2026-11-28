/*
 OrbGram: lock separate chats with the fingerprint / face / screen lock.
 Off by default; turned on per chat in its profile (menu "Lock chat").
 The list of locked chats is stored only on this phone.
 A chat stays unlocked until the app goes to the background.
 Needs Android 10+ (system BiometricPrompt) and a screen lock on the phone.
*/

package com.exteragram.messenger.orbgram

import android.app.Activity
import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.DialogObject
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.messenger.UserConfig
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ChatActivity
import org.telegram.ui.Components.BulletinFactory

object OrbChatLock {

    private const val PREFS = "orbgram_chat_lock"

    /** Chats unlocked in this session (cleared when the app goes to the background). */
    private val unlocked = HashSet<String>()
    private var startedActivities = 0
    private var callbacksRegistered = false
    private var authInProgress = false

    private fun prefs() = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(account: Int, dialogId: Long): String =
        "${UserConfig.getInstance(account).getClientUserId()}_$dialogId"

    @JvmStatic
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= 29

    @JvmStatic
    fun isLocked(account: Int, dialogId: Long): Boolean =
        dialogId != 0L && prefs().getBoolean(key(account, dialogId), false)

    /** Dialog id of a ChatActivity before it is created (from its arguments). */
    @JvmStatic
    fun dialogIdOf(fragment: ChatActivity): Long {
        val args: Bundle = fragment.arguments ?: return 0
        val chatId = args.getLong("chat_id", 0)
        val userId = args.getLong("user_id", 0)
        val encId = args.getInt("enc_id", 0)
        return when {
            encId != 0 -> DialogObject.makeEncryptedDialogId(encId.toLong())
            chatId != 0L -> -chatId
            userId != 0L -> userId
            else -> 0
        }
    }

    /**
     * Called before a chat is shown. Returns true if the chat is locked and must not be
     * shown now: then a fingerprint prompt is shown and [onUnlocked] runs after success.
     * [preview] (long press in the chat list) is just refused for a locked chat.
     */
    @JvmStatic
    fun interceptOpen(fragment: ChatActivity, preview: Boolean, onUnlocked: Runnable): Boolean {
        if (!isSupported()) return false
        val account = fragment.currentAccount
        val dialogId = dialogIdOf(fragment)
        if (!isLocked(account, dialogId)) return false
        ensureCallbacks()
        if (unlocked.contains(key(account, dialogId))) return false
        if (preview) return true
        val activity = fragment.parentActivity ?: org.telegram.ui.LaunchActivity.instance ?: return true
        authenticate(activity, getString(R.string.OrbChatLockOpenTitle)) {
            unlocked.add(key(account, dialogId))
            onUnlocked.run()
        }
        return true
    }

    /** Profile menu item: lock or unlock a chat (both confirmed with the fingerprint). */
    @JvmStatic
    fun toggle(fragment: BaseFragment, dialogId: Long, onChanged: Runnable?) {
        val activity = fragment.parentActivity ?: return
        val account = fragment.currentAccount
        if (!isSupported()) return
        val keyguard = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguard == null || !keyguard.isDeviceSecure) {
            fragment.showDialog(
                AlertDialog.Builder(activity, fragment.resourceProvider)
                    .setTitle(getString(R.string.OrbChatLock))
                    .setMessage(getString(R.string.OrbChatLockNeedScreenLock))
                    .setPositiveButton(getString(R.string.OK), null)
                    .create()
            )
            return
        }
        val lock = !isLocked(account, dialogId)
        authenticate(activity, getString(if (lock) R.string.OrbChatLock else R.string.OrbChatUnlock)) {
            prefs().edit().apply {
                if (lock) putBoolean(key(account, dialogId), true) else remove(key(account, dialogId))
            }.apply()
            // the chat is open right now (we came from it), keep it available
            unlocked.add(key(account, dialogId))
            ensureCallbacks()
            BulletinFactory.of(fragment).createSimpleBulletin(
                if (lock) R.raw.passcode_lock_close else R.raw.unlock_icon,
                getString(if (lock) R.string.OrbChatLockedInfo else R.string.OrbChatUnlockedInfo)
            ).show()
            // redraw the chat list (the last message is hidden / shown again)
            org.telegram.messenger.NotificationCenter.getInstance(account).postNotificationName(
                org.telegram.messenger.NotificationCenter.dialogsNeedReload)
            onChanged?.run()
        }
    }

    private fun authenticate(activity: Activity, title: String, onSuccess: () -> Unit) {
        if (Build.VERSION.SDK_INT < 29 || authInProgress) return
        try {
            val builder = BiometricPrompt.Builder(activity).setTitle(title)
            if (Build.VERSION.SDK_INT >= 30) {
                builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }
            authInProgress = true
            builder.build().authenticate(CancellationSignal(), activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    authInProgress = false
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    authInProgress = false
                }
            })
        } catch (e: Exception) {
            authInProgress = false
            FileLog.e(e)
        }
    }

    /** Forget unlocked chats when the app goes to the background. */
    private fun ensureCallbacks() {
        if (callbacksRegistered) return
        val app = ApplicationLoader.applicationContext as? Application ?: return
        callbacksRegistered = true
        startedActivities = 1 // we are called from a visible screen
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivities++
            }

            override fun onActivityStopped(activity: Activity) {
                startedActivities--
                if (startedActivities <= 0) {
                    startedActivities = 0
                    if (!authInProgress) unlocked.clear()
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
