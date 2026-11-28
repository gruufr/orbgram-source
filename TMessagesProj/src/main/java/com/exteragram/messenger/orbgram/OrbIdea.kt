/*
 OrbGram: "Suggest an idea" - the user describes the idea, then a chat with the
 OrbGram support account opens with a ready message (#idea + text + app version).
 The user sends it themselves. Works like OrbBugReport.
*/

package com.exteragram.messenger.orbgram

import org.telegram.messenger.BuildVars
import org.telegram.messenger.LocaleController.formatString
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.BaseFragment

object OrbIdea {

    @JvmStatic
    fun start(fragment: BaseFragment) {
        OrbInputDialog.show(
            fragment,
            title = getString(R.string.OrbSuggestIdea),
            hint = getString(R.string.OrbSuggestIdeaHint),
            initial = null,
            maxLength = 2000,
            positiveText = getString(R.string.OrbReportBugNext),
            allowEmpty = false,
            message = getString(R.string.OrbSuggestIdeaInfo),
            neutralText = getString(R.string.OrbAddScreenshot),
            onNeutral = { text -> OrbBugReport.pickScreenshot(fragment, buildMessage(text)) }
        ) { text -> OrbBugReport.openSupportChat(fragment, buildMessage(text)) }
    }

    @JvmStatic
    fun buildMessage(text: String): String = buildString {
        append("#idea OrbGram\n\n")
        append(text)
        append("\n\n")
        append(formatString(R.string.OrbReportBugVersion, BuildVars.BUILD_VERSION_STRING, BuildVars.BUILD_VERSION))
    }
}
