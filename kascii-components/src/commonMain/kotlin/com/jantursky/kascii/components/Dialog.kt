package com.jantursky.kascii.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import com.jantursky.kascii.compose.LocalKasciiTheme
import com.jantursky.kascii.core.BoxStyle

/**
 * A modal dialog: a double-framed card with [title] and [message], and a confirm button, plus a dismiss button
 * when [dismissLabel] is set. Escape or a tap outside calls [onDismissRequest]. When it opens, keyboard focus moves
 * to its first button, so a keyboard user can act at once.
 */
@Composable
public fun AsciiDialog(
    title: String,
    message: String,
    onDismissRequest: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String? = null,
    cols: Int = 40,
) {
    val first = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismissRequest) {
        LaunchedEffect(Unit) { first.requestFocus() }
        Column(
            modifier.background(Color(LocalKasciiTheme.current.paper.argb)).semantics { paneTitle = title },
            horizontalAlignment = Alignment.End,
        ) {
            AsciiCard(message, title = title, cols = cols, border = BoxStyle.Double)
            Row {
                if (dismissLabel != null) {
                    AsciiButton(dismissLabel, onClick = onDismissRequest, modifier = Modifier.focusRequester(first))
                    AsciiButton(confirmLabel, onClick = onConfirm)
                } else {
                    AsciiButton(confirmLabel, onClick = onConfirm, modifier = Modifier.focusRequester(first))
                }
            }
        }
    }
}
