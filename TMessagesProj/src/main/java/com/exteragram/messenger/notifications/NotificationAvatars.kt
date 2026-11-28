/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.notifications

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.app.Person
import androidx.core.graphics.drawable.IconCompat
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.FileLoader
import org.telegram.messenger.ImageLocation
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.NotificationsController
import org.telegram.messenger.UserObject
import org.telegram.tgnet.TLObject
import org.telegram.ui.Components.AvatarDrawable
import java.io.File

object NotificationAvatars {

    // OrbGram: avatars that are being downloaded for notifications ("account_fileName")
    private val pendingDownloads = HashSet<String>()

    @JvmStatic
    fun loadAvatar(currentAccount: Int, dialogId: Long, avatar: File?, peer: TLObject?, personBuilder: Person.Builder) {
        if (dialogId == UserObject.OAUTH || avatar?.exists() == true) {
            NotificationsController.loadRoundAvatar(dialogId, avatar, personBuilder)
            return
        }

        if (peer == null) {
            return
        }

        // OrbGram: the photo is not cached yet - download it and refresh the notification
        requestAvatarDownload(currentAccount, peer)

        val size = AndroidUtilities.dp(64f)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)

        val avatarDrawable = AvatarDrawable()
        avatarDrawable.setInfo(currentAccount, peer)
        avatarDrawable.setBounds(0, 0, size, size)
        avatarDrawable.draw(Canvas(bitmap))

        personBuilder.setIcon(IconCompat.createWithBitmap(bitmap))
    }

    private fun requestAvatarDownload(currentAccount: Int, peer: TLObject) {
        val imageLocation = ImageLocation.getForUserOrChat(peer, ImageLocation.TYPE_SMALL) ?: return
        val fileLocation = imageLocation.location ?: return
        val fileName = FileLoader.getAttachFileName(fileLocation)
        if (fileName.isNullOrEmpty()) {
            return
        }
        val key = "${currentAccount}_$fileName"
        synchronized(pendingDownloads) {
            if (!pendingDownloads.add(key)) {
                return
            }
        }

        AndroidUtilities.runOnUIThread {
            val center = NotificationCenter.getInstance(currentAccount)
            val observer = object : NotificationCenter.NotificationCenterDelegate {
                override fun didReceivedNotification(id: Int, account: Int, vararg args: Any?) {
                    if (args.isEmpty() || args[0] != fileName) {
                        return
                    }
                    center.removeObserver(this, NotificationCenter.fileLoaded)
                    center.removeObserver(this, NotificationCenter.fileLoadFailed)
                    synchronized(pendingDownloads) {
                        pendingDownloads.remove(key)
                    }
                    if (id == NotificationCenter.fileLoaded) {
                        // silent update: the shown notification gets the real photo
                        NotificationsController.getInstance(currentAccount).showNotifications()
                    }
                }
            }
            center.addObserver(observer, NotificationCenter.fileLoaded)
            center.addObserver(observer, NotificationCenter.fileLoadFailed)
            FileLoader.getInstance(currentAccount).loadFile(imageLocation, peer, null, FileLoader.PRIORITY_HIGH, 1)
        }
    }
}
