/*
 OrbGram: a simple multi-line text input dialog (used by notes and bug reports).
*/

package com.exteragram.messenger.orbgram

import android.text.InputFilter
import android.text.InputType
import android.util.TypedValue
import android.widget.LinearLayout
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.EditTextBoldCursor
import org.telegram.ui.Components.LayoutHelper

object OrbInputDialog {

    /**
     * Shows a dialog with a multi-line text field.
     * [onDone] gets the trimmed text; it is not called for an empty text unless [allowEmpty].
     */
    @JvmStatic
    fun show(
        fragment: BaseFragment,
        title: String,
        hint: String,
        initial: String?,
        maxLength: Int,
        positiveText: String,
        allowEmpty: Boolean,
        message: String? = null,
        neutralText: String? = null,
        onNeutral: ((String) -> Boolean)? = null,
        onDone: (String) -> Unit
    ) {
        val context = fragment.context ?: fragment.parentActivity ?: return
        val rp = fragment.resourceProvider
        val editText = EditTextBoldCursor(context).apply {
            lineYFix = true
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17f)
            setText(initial ?: "")
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack, rp))
            setHintColor(Theme.getColor(Theme.key_groupcreate_hintText, rp))
            setHintText(hint)
            isFocusable = true
            isSingleLine = false
            maxLines = 8
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            filters = arrayOf(InputFilter.LengthFilter(maxLength))
            background = null
            setLineColors(
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, rp),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, rp),
                Theme.getColor(Theme.key_text_RedRegular, rp)
            )
            setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, rp))
            setPadding(0, AndroidUtilities.dp(6f), 0, AndroidUtilities.dp(6f))
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(editText, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24f, 0f, 24f, 10f))
        }

        val builder = AlertDialog.Builder(context, rp).apply {
            setTitle(title)
            if (!message.isNullOrEmpty()) setMessage(message)
            makeCustomMaxHeight()
            setView(container)
            setWidth(AndroidUtilities.dp(292f))
            setPositiveButton(positiveText) { dialog, _ ->
                val value = editText.text?.toString()?.trim() ?: ""
                if (value.isEmpty() && !allowEmpty) {
                    AndroidUtilities.shakeView(editText)
                    return@setPositiveButton
                }
                onDone(value)
                dialog.dismiss()
            }
            setNegativeButton(getString(R.string.Cancel)) { dialog, _ -> dialog.dismiss() }
            if (neutralText != null && onNeutral != null) {
                setNeutralButton(neutralText) { dialog, _ ->
                    val value = editText.text?.toString()?.trim() ?: ""
                    // the dialog stays open if the text was not accepted
                    if (value.isEmpty() || !onNeutral(value)) {
                        AndroidUtilities.shakeView(editText)
                        return@setNeutralButton
                    }
                    dialog.dismiss()
                }
            }
        }
        val dialog = builder.create().apply {
            setOnDismissListener { AndroidUtilities.hideKeyboard(editText) }
            setOnShowListener {
                editText.requestFocus()
                editText.setSelection(editText.length())
                AndroidUtilities.showKeyboard(editText)
            }
            // keep the dialog open when the text is empty (shake instead)
            setDismissDialogByButtons(false)
        }
        fragment.showDialog(dialog)
    }
}
