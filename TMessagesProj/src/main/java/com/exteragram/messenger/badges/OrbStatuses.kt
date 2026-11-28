package com.exteragram.messenger.badges

import android.content.Context
import android.util.Base64
import com.exteragram.messenger.utils.backgroundScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/**
 * OrbGram statuses «Бета» and «Саппорт».
 *
 * The owner gives them in the «Панель» app; panel.gruu.net publishes the whole list signed with its key
 * (ECDSA P-256). Every OrbGram downloads the full list, so the app never tells the server who it is.
 * A list whose signature does not match [PUBLIC_KEY], or that is older than the one we already have, is ignored.
 * The last good list is kept on the phone, so statuses work offline.
 */
object OrbStatuses {

    const val BETA = 1
    const val SUPPORT = 2
    const val ALL = BETA or SUPPORT

    // OrbGram's own site first; the old panel address stays as a fallback (and for 0.9 beta, which only knows it)
    private val URLS = listOf("https://orbgram.gruu.net/statuses", "https://panel.gruu.net/orb/statuses")
    // public half of /etc/panel/orb-status.pem on the panel server (app.py orb-status-key)
    private const val PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE6oOLDruEqvn51xlFNAjEJcqBhiVbgeaQ9QmQnTubc7yQiziwEjLpgSI3GW0qI3qDimHjm5LpqmK9/o71mnbVvA=="

    private const val PREFS = "orbgram_statuses"
    private const val P_PAYLOAD = "payload"
    private const val P_SIG = "sig"
    private const val REFRESH_MS = 3 * 60 * 60 * 1000L     // every 3 hours while the app runs
    private const val RETRY_MS = 10 * 60 * 1000L           // after a failed download
    private const val FOREGROUND_MIN_MS = 60 * 1000L       // back to the app: refresh at most once a minute

    private val scope = backgroundScope()

    @Volatile private var users: Map<Long, Int> = emptyMap()
    @Volatile private var issued = 0L
    @Volatile private var started = false
    @Volatile private var lastAttempt = 0L
    private val downloadLock = Any()

    /** Called when the list changed (on the UI thread). */
    var onChanged: (() -> Unit)? = null

    fun flags(userId: Long): Int = if (userId == BadgesController.G_BADGE_USER_ID) ALL else users[userId] ?: 0

    fun isBeta(userId: Long): Boolean = flags(userId) and BETA != 0

    fun isSupport(userId: Long): Boolean = flags(userId) and SUPPORT != 0

    /** true once a signed list was loaded (from the phone or the server). */
    val isLoaded: Boolean get() = issued != 0L

    /** Loads the saved list and starts refreshing it in the background. Safe to call many times. */
    @Synchronized
    fun start() {
        if (started) return
        started = true
        scope.launch {
            val p = prefs()
            val payload = p.getString(P_PAYLOAD, null)
            val sig = p.getString(P_SIG, null)
            if (payload != null && sig != null) accept(payload, sig, save = false)
            while (true) {
                delay(if (safeDownload()) REFRESH_MS else RETRY_MS)
            }
        }
    }

    /** Downloads the list right now; [onDone] gets true if a good list came (called on the UI thread). */
    fun refreshNow(onDone: ((Boolean) -> Unit)? = null) {
        scope.launch {
            val ok = safeDownload()
            if (onDone != null) AndroidUtilities.runOnUIThread { onDone(ok) }
        }
    }

    /** The app came back to the screen: refresh, but not more often than once a minute. */
    fun onForeground() {
        if (!started) return
        if (System.currentTimeMillis() - lastAttempt < FOREGROUND_MIN_MS) return
        refreshNow()
    }

    private fun safeDownload(): Boolean = synchronized(downloadLock) {
        lastAttempt = System.currentTimeMillis()
        try {
            download()
        } catch (e: Exception) {
            FileLog.e(e)
            false
        }
    }

    private fun prefs() = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun download(): Boolean {
        var last: Exception? = null
        for (url in URLS) {
            try {
                if (downloadFrom(url)) return true
            } catch (e: Exception) {
                last = e
            }
        }
        if (last != null) throw last
        return false
    }

    private fun downloadFrom(url: String): Boolean {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000
            c.readTimeout = 30000
            c.useCaches = false
            if (c.responseCode != 200) return false
            val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            return accept(j.getString("payload"), j.getString("sig"), save = true)
        } finally {
            c.disconnect()
        }
    }

    /** Checks the signature and takes the list. Returns false for a forged or broken list. */
    private fun accept(payloadB64: String, sigB64: String, save: Boolean): Boolean {
        val payload = Base64.decode(payloadB64, Base64.DEFAULT)
        val sig = Base64.decode(sigB64, Base64.DEFAULT)
        if (!verify(payload, sig)) {
            FileLog.e("OrbStatuses: bad signature, list ignored")
            return false
        }
        val j = JSONObject(String(payload, Charsets.UTF_8))
        if (j.optInt("v") != 1) return false
        val newIssued = j.optLong("issued")
        if (newIssued < issued) return true      // older than what we have: keep ours
        val map = HashMap<Long, Int>()
        val u = j.optJSONObject("users")
        if (u != null) {
            for (key in u.keys()) {
                val id = key.toLongOrNull() ?: continue
                val arr = u.optJSONArray(key) ?: continue
                var f = 0
                for (i in 0 until arr.length()) {
                    when (arr.optString(i)) {
                        "beta" -> f = f or BETA
                        "support" -> f = f or SUPPORT
                    }
                }
                if (f != 0) map[id] = f
            }
        }
        val changed = map != users
        users = map
        issued = newIssued
        if (save) prefs().edit().putString(P_PAYLOAD, payloadB64).putString(P_SIG, sigB64).apply()
        if (changed) AndroidUtilities.runOnUIThread { onChanged?.invoke() }
        return true
    }

    private fun verify(payload: ByteArray, sig: ByteArray): Boolean = try {
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.decode(PUBLIC_KEY, Base64.DEFAULT)))
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(payload)
            verify(sig)
        }
    } catch (e: Exception) {
        FileLog.e(e)
        false
    }
}
