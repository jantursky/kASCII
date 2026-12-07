package com.jantursky.kascii.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type

/** Which arrow keys move inside a group: only Left and Right, or Up and Down as well. */
internal enum class GroupKeys { Horizontal, Both }

/**
 * The option a key moves to in a group of [count] options with [index] active, or null when the key does nothing.
 * Movement stops at the ends, so Right on the last option stays on it.
 */
internal fun groupKeyTarget(
    key: Key,
    index: Int,
    count: Int,
    keys: GroupKeys,
): Int? {
    if (count <= 0) return null
    val both = keys == GroupKeys.Both
    val target =
        when {
            key == Key.DirectionRight || (both && key == Key.DirectionDown) -> index + 1
            key == Key.DirectionLeft || (both && key == Key.DirectionUp) -> index - 1
            key == Key.MoveHome -> 0
            key == Key.MoveEnd -> count - 1
            else -> return null
        }
    return target.coerceIn(0, count - 1)
}

/**
 * Makes a row or column of options one keyboard stop. The group takes focus, the arrow keys call [onSelect] with the
 * next option, and Tab leaves the group. [source] reports the group's focus.
 */
internal fun Modifier.focusGroup(
    source: MutableInteractionSource,
    count: Int,
    index: Int,
    enabled: Boolean,
    keys: GroupKeys,
    onSelect: (Int) -> Unit,
): Modifier =
    onKeyEvent { event ->
        val target =
            if (enabled &&
                event.type == KeyEventType.KeyDown
            ) {
                groupKeyTarget(event.key, index, count, keys)
            } else {
                null
            }
        target?.let { if (it != index) onSelect(it) } != null
    }.focusable(enabled, source)

/** An option inside a group: it is reached through the group, so it takes no focus of its own. */
internal fun Modifier.groupItem(): Modifier = focusProperties { canFocus = false }
