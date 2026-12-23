package com.openword.app.ui.components

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

/**
 * Stops the keyboard from rewriting what is typed in [content]. A keyboard set to English would turn a
 * right answer such as "Guten" into "Gluten", and turning auto-correct off alone does not prevent that.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PlainTextInput(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { request, next ->
            next.startInputMethod(
                object : PlatformTextInputMethodRequest {
                    override fun createInputConnection(outAttributes: EditorInfo) =
                        request.createInputConnection(outAttributes).also {
                            outAttributes.inputType = outAttributes.inputType or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                        }
                },
            )
        },
        content = content,
    )
}
