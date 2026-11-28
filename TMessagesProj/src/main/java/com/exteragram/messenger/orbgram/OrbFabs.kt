/*
 OrbGram: long-press on the chat-list buttons (camera and "new chat") offers
 "Hide". The choice is the same switch as in Settings -> Appearance, and the
 bulletin after hiding has Undo.
*/

package com.exteragram.messenger.orbgram

import android.view.View
import androidx.core.content.ContextCompat
import com.exteragram.messenger.hideFloatingButton
import com.exteragram.messenger.hideStoryFab
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.ItemOptions

object OrbFabs {

    /** [camera] = true for the camera button, false for "new chat". [refresh] re-applies visibility. */
    @JvmStatic
    fun showHideMenu(fragment: BaseFragment, anchor: View, camera: Boolean, refresh: Runnable): Boolean {
        ItemOptions.makeOptions(fragment, anchor)
            .add(R.drawable.msg_cancel, getString(R.string.OrbFabHide)) {
                set(camera, true)
                refresh.run()
                val icon = ContextCompat.getDrawable(ApplicationLoader.applicationContext, R.drawable.msg_cancel)
                BulletinFactory.of(fragment).createSimpleBulletin(
                    icon,
                    getString(if (camera) R.string.OrbFabHiddenCamera else R.string.OrbFabHiddenCompose),
                    getString(R.string.OrbFabHiddenHint),
                    getString(R.string.Undo)
                ) {
                    set(camera, false)
                    refresh.run()
                }.show()
            }
            .show()
        return true
    }

    private fun set(camera: Boolean, hidden: Boolean) {
        if (camera) hideStoryFab = hidden else hideFloatingButton = hidden
    }
}
