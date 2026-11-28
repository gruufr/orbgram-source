/*
 OrbGram: does the account have the Support status (the owner always does)?
 The signed status list loads a few seconds after start, so the last known
 answer is remembered on the phone and used until the list is loaded.
*/

package com.exteragram.messenger.orbgram

import android.content.Context
import com.exteragram.messenger.badges.OrbStatuses
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.UserConfig

object OrbSupport {

    private const val PREFS = "orbgram_support"

    private fun prefs() = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @JvmStatic
    fun isActive(): Boolean = isActive(UserConfig.selectedAccount)

    @JvmStatic
    fun isActive(account: Int): Boolean {
        val uc = UserConfig.getInstance(account)
        if (!uc.isClientActivated) return false
        val userId = uc.getClientUserId()
        val key = "support_$userId"
        if (OrbStatuses.isLoaded) {
            val active = OrbStatuses.isSupport(userId)
            if (prefs().getBoolean(key, false) != active) {
                prefs().edit().putBoolean(key, active).apply()
            }
            return active
        }
        return OrbStatuses.isSupport(userId) || prefs().getBoolean(key, false)
    }

    /**
     * Once per install: if no speech language was chosen yet, pick Russian so the
     * transcribe button is visible right away. A later "none" by the user stays.
     */
    @JvmStatic
    fun applySpeechDefault() {
        val p = prefs()
        if (p.getBoolean("speech_default_applied", false)) return
        p.edit().putBoolean("speech_default_applied", true).apply()
        if (com.exteragram.messenger.recognitionLanguage == "none") {
            com.exteragram.messenger.recognitionLanguage = "ru"
        }
    }
}
