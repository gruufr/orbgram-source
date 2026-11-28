package com.exteragram.messenger.updater

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.pm.PackageInfoCompat
import com.exteragram.messenger.badges.OrbStatuses
import com.exteragram.messenger.preferences.MainPreferencesActivity
import org.json.JSONObject
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController.formatString
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.messenger.UserConfig
import org.telegram.messenger.Utilities
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.LaunchActivity
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * OrbGram: in-app updates from panel.gruu.net.
 * Two channels: "beta" (the newest build, also what the panel app offers) for users with the Beta status
 * who keep [betaEnabled] on, and "release" for everyone else. The server answers only with the key below (X-Orb-Key).
 * The app checks by itself every few hours and shows a bulletin once per new version.
 */
object OrbUpdater {

    // OrbGram's own site first, the old panel address as a fallback
    private val BASES = listOf("https://orbgram.gruu.net/update/", "https://panel.gruu.net/orb/")
    private const val KEY = "" // the real key is not published; without it only the public release channel works

    private const val PREFS = "orbgram_updates"
    private const val P_BETA = "beta"
    private const val P_NOTIFIED = "notified_code"
    private const val AUTO_CHECK_MS = 6 * 60 * 60 * 1000L   // background check at most every 6 hours
    private const val AUTO_CHECK_DELAY_MS = 5000L           // let the saved status list load first

    enum class State { IDLE, CHECKING, LATEST, AVAILABLE, DOWNLOADING, ERROR }

    data class Info(val versionCode: Long, val versionName: String, val sha256: String, val size: Long, val notes: String)

    @Volatile var state = State.IDLE; private set
    @Volatile var latest: Info? = null; private set
    @Volatile var progress = 0; private set
    @Volatile var error: String? = null; private set
    @Volatile private var latestChannel = "release"
    @Volatile private var latestBase = BASES[0]
    @Volatile private var lastAutoCheck = 0L

    /** Called on the UI thread whenever the state changes. */
    var listener: (() -> Unit)? = null

    /** Everyone gets updates (releases); betas need the Beta status, see [channel]. */
    fun isAllowed(): Boolean = true

    private fun prefs() = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** One of the logged-in accounts has the Beta status (the owner has every status). */
    fun canGetBeta(): Boolean = (0 until UserConfig.MAX_ACCOUNT_COUNT).any {
        val uc = UserConfig.getInstance(it)
        uc.isClientActivated && OrbStatuses.isBeta(uc.clientUserId)
    }

    /** The Beta user's switch "Get beta versions" (on by default). */
    var betaEnabled: Boolean
        get() = prefs().getBoolean(P_BETA, true)
        set(value) {
            prefs().edit().putBoolean(P_BETA, value).apply()
            latest = null
            set(State.IDLE)
            check()
        }

    fun channel(): String = if (canGetBeta() && betaEnabled) "beta" else "release"

    /** Called when the app comes to the screen: checks quietly every few hours, tells about a new version once. */
    fun autoCheck() {
        val now = System.currentTimeMillis()
        if (now - lastAutoCheck < AUTO_CHECK_MS) return
        lastAutoCheck = now
        Utilities.globalQueue.postRunnable({ check(notify = true) }, AUTO_CHECK_DELAY_MS)
    }

    private fun notifyIfNew(info: Info) {
        val p = prefs()
        if (info.versionCode <= p.getLong(P_NOTIFIED, 0L)) return
        p.edit().putLong(P_NOTIFIED, info.versionCode).apply()
        AndroidUtilities.runOnUIThread {
            try {
                BulletinFactory.global()?.createSimpleBulletin(
                    R.raw.ic_download, formatString(R.string.OrbUpdateAvailable, info.versionName),
                    getString(R.string.OrbUpdateButton)
                ) {
                    LaunchActivity.getSafeLastFragment()?.presentFragment(MainPreferencesActivity())
                }?.show()
            } catch (e: Exception) {
                FileLog.e(e)
            }
        }
    }

    fun installedCode(): Long = try {
        val ctx = ApplicationLoader.applicationContext
        PackageInfoCompat.getLongVersionCode(ctx.packageManager.getPackageInfo(ctx.packageName, 0))
    } catch (e: Exception) { 0L }

    private fun set(s: State, err: String? = null) {
        state = s
        error = err
        AndroidUtilities.runOnUIThread { listener?.invoke() }
    }

    private fun open(base: String, path: String, channel: String): HttpURLConnection =
        (URL("$base$path?ch=$channel").openConnection() as HttpURLConnection).apply {
            setRequestProperty("X-Orb-Key", KEY)
            connectTimeout = 15000
            readTimeout = 30000
            useCaches = false
        }

    fun check(notify: Boolean = false) {
        if (state == State.CHECKING || state == State.DOWNLOADING) return
        set(State.CHECKING)
        val channel = channel()
        Utilities.globalQueue.postRunnable {
            try {
                var j: JSONObject? = null
                var base = BASES[0]
                var last: Exception? = null
                for (b in BASES) {
                    try {
                        val c = open(b, "version", channel)
                        try {
                            if (c.responseCode != 200) throw Exception("HTTP " + c.responseCode)
                            j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                        } finally {
                            c.disconnect()
                        }
                        base = b
                        break
                    } catch (e: Exception) {
                        last = e
                    }
                }
                if (j == null) throw last ?: Exception("no answer")
                val info = Info(
                    j.optLong("versionCode"), j.optString("versionName"), j.optString("sha256").lowercase(),
                    j.optLong("size"), j.optString("notes")
                )
                latest = info
                latestChannel = channel
                latestBase = base
                val newer = info.versionCode > installedCode()
                set(if (newer) State.AVAILABLE else State.LATEST)
                if (newer && notify) notifyIfNew(info)
            } catch (e: Exception) {
                FileLog.e(e)
                set(State.ERROR, getString(R.string.OrbCheckFailed))
            }
        }
    }

    /** Downloads the new build, checks SHA-256 and hands it to the system installer. */
    fun downloadAndInstall(activity: Activity) {
        val info = latest ?: return
        if (state == State.DOWNLOADING) return
        if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
            set(State.AVAILABLE, getString(R.string.OrbAllowInstall))
            try {
                activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + activity.packageName)))
            } catch (e: Exception) { FileLog.e(e) }
            return
        }
        progress = 0
        set(State.DOWNLOADING)
        Utilities.globalQueue.postRunnable {
            val dir = File(ApplicationLoader.applicationContext.cacheDir, "orb_update").apply { mkdirs() }
            val apk = File(dir, "OrbGram.apk")
            try {
                val c = open(latestBase, "download", latestChannel)
                if (c.responseCode != 200) throw Exception("HTTP " + c.responseCode)
                val total = if (info.size > 0) info.size else c.contentLengthLong
                val md = MessageDigest.getInstance("SHA-256")
                c.inputStream.use { input ->
                    apk.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        var lastPct = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            md.update(buf, 0, n)
                            done += n
                            val pct = if (total > 0) (done * 100 / total).toInt() else 0
                            if (pct != lastPct) { lastPct = pct; progress = pct; AndroidUtilities.runOnUIThread { listener?.invoke() } }
                        }
                    }
                }
                val sha = md.digest().joinToString("") { "%02x".format(it) }
                if (info.sha256.isNotEmpty() && sha != info.sha256) {
                    apk.delete()
                    set(State.AVAILABLE, getString(R.string.OrbDownloadDamaged))
                    return@postRunnable
                }
                set(State.AVAILABLE)
                AndroidUtilities.runOnUIThread { UpdaterUtils.installApkFile(activity, apk) }
            } catch (e: Exception) {
                FileLog.e(e)
                apk.delete()
                set(State.AVAILABLE, getString(R.string.OrbDownloadFailed))
            }
        }
    }
}
