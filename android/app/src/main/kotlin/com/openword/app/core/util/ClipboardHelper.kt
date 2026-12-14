package com.openword.app.core.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.openword.app.ui.components.OpenWordToastController

object ClipboardHelper {
    fun copy(
        context: Context,
        label: String,
        text: String,
        toastController: OpenWordToastController? = null,
        feedbackMessage: String = "Copied to clipboard",
    ) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        toastController?.showSuccess(feedbackMessage)
    }
}
