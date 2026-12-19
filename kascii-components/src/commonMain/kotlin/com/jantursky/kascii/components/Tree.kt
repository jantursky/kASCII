package com.jantursky.kascii.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.jantursky.kascii.compose.LocalKasciiTheme
import com.jantursky.kascii.core.Grid
import com.jantursky.kascii.core.KasciiTheme

/**
 * One node of an [AsciiTree]. A node with [children] is drawn as a folder, with a trailing slash.
 *
 * @property label Name of the file or folder.
 * @property children Entries inside a folder, empty for a file.
 */
public class AsciiTreeNode(
    public val label: String,
    public val children: List<AsciiTreeNode> = emptyList(),
)

/**
 * A file tree drawn with `├──` and `└──` branches. A screen reader gets the nesting as text.
 *
 * With only [root] the tree draws every folder open, as a picture. Passing any of the state parameters makes it
 * interactive: each row becomes its own accessible item, folders show `▾` when open and `▸` when closed, and the
 * tree is drawn from the state you hold. Nothing inside the tree changes on its own; each callback reports a row
 * and you update the set or the selection.
 *
 * Identity is the path of labels from the root, so `["project", "src", "App.kt"]` names one row. A path is not
 * unique when two siblings share a label: both rows then open and select together. Give such nodes distinct
 * labels.
 *
 * @param expanded The folders that are open, each as its label path from the root (the root included, as
 * `listOf(root.label)`). `null` draws every folder open.
 * @param selected The label path of the selected row, drawn in the accent colour.
 * @param onToggle Called with a folder's path when its row is clicked, or activated with Enter or Space.
 * @param onSelect Called with a row's path when the row is clicked, or activated with Enter or Space. A folder
 * reports both: first the selection, then the toggle.
 */
@Composable
public fun AsciiTree(
    root: AsciiTreeNode,
    modifier: Modifier = Modifier,
    expanded: Set<List<String>>? = null,
    selected: List<String>? = null,
    onToggle: ((List<String>) -> Unit)? = null,
    onSelect: ((List<String>) -> Unit)? = null,
) {
    val interactive = expanded != null || selected != null || onToggle != null || onSelect != null
    if (!interactive) {
        GridSurface(gridOfLines(renderTree(root)), modifier, describeTree(root))
        return
    }
    val strings = LocalAsciiStrings.current
    val theme = LocalKasciiTheme.current
    val rows = treeRows(root, expanded, markers = true)
    var focusedRow by remember { mutableStateOf<Int?>(null) }
    val grid = renderTreeGrid(rows, selected, focusedRow, theme)
    CellOverlay(grid.cols, grid.rows, modifier) {
        GridSurface(grid, theme = theme)
        rows.forEachIndexed { index, row ->
            val open = isOpen(row.path, expanded)
            val isSelected = row.path == selected
            val interaction = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .gridCell(0, index, grid.cols)
                    .onFocusChanged {
                        if (it.isFocused) {
                            focusedRow = index
                        } else if (focusedRow == index) {
                            focusedRow = null
                        }
                    }.semantics {
                        contentDescription = row.node.label
                        this.selected = isSelected
                        if (row.folder) stateDescription = if (open) strings.expanded else strings.collapsed
                        collectionItemInfo = CollectionItemInfo(index, 1, row.depth, 1)
                    }.clickable(interactionSource = interaction, indication = null) {
                        onSelect?.invoke(row.path)
                        if (row.folder) onToggle?.invoke(row.path)
                    },
            )
        }
    }
}

/** One drawn row of a tree: its label path, depth, node and text as it appears in the grid. */
internal class TreeRow(
    val path: List<String>,
    val depth: Int,
    val node: AsciiTreeNode,
    val text: String,
) {
    val folder: Boolean get() = node.children.isNotEmpty()
}

internal fun renderTree(root: AsciiTreeNode): List<String> = treeRows(root, null, markers = false).map { it.text }

/**
 * The rows of [root] in drawing order. A folder missing from [expanded] has its children left out; `null` opens
 * every folder. [markers] adds `▾` and `▸` in front of folder names.
 */
internal fun treeRows(
    root: AsciiTreeNode,
    expanded: Set<List<String>>?,
    markers: Boolean,
): List<TreeRow> {
    val rootPath = listOf(root.label)
    val rows = mutableListOf(TreeRow(rootPath, 0, root, nameOf(root, rootPath, expanded, markers)))
    addBranches(root, rootPath, "", expanded, markers, rows)
    return rows
}

private fun addBranches(
    node: AsciiTreeNode,
    path: List<String>,
    prefix: String,
    expanded: Set<List<String>>?,
    markers: Boolean,
    rows: MutableList<TreeRow>,
) {
    if (!isOpen(path, expanded)) return
    node.children.forEachIndexed { i, child ->
        val last = i == node.children.lastIndex
        val childPath = path + child.label
        val text = prefix + (if (last) "└── " else "├── ") + nameOf(child, childPath, expanded, markers)
        rows += TreeRow(childPath, childPath.size - 1, child, text)
        addBranches(child, childPath, prefix + if (last) "    " else "│   ", expanded, markers, rows)
    }
}

private fun isOpen(
    path: List<String>,
    expanded: Set<List<String>>?,
): Boolean = expanded == null || path in expanded

private fun nameOf(
    node: AsciiTreeNode,
    path: List<String>,
    expanded: Set<List<String>>?,
    markers: Boolean,
): String =
    when {
        node.children.isEmpty() -> node.label
        !markers -> "${node.label}/"
        isOpen(path, expanded) -> "▾ ${node.label}/"
        else -> "▸ ${node.label}/"
    }

/**
 * Draws interactive [rows] in a grid one column wider than the longest row on each side, so the focus marks fit
 * beside the text. The row at [focusedRow] gets `>` and `<`, and the selected row is drawn in the accent colour.
 */
internal fun renderTreeGrid(
    rows: List<TreeRow>,
    selected: List<String>?,
    focusedRow: Int?,
    theme: KasciiTheme,
): Grid {
    val width = rows.maxOf { it.text.length } + 2
    val grid = Grid(width, rows.size)
    rows.forEachIndexed { i, row ->
        grid.write(1, i, row.text, if (row.path == selected) theme.accent else null)
        if (i == focusedRow) {
            grid.put(0, i, '>', theme.accent)
            grid.put(width - 1, i, '<', theme.accent)
        }
    }
    return grid
}

internal fun describeTree(node: AsciiTreeNode): String =
    if (node.children.isEmpty()) node.label else "${node.label} (${node.children.joinToString { describeTree(it) }})"
