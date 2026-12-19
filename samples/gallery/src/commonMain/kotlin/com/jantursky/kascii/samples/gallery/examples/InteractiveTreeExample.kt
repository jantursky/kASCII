package com.jantursky.kascii.samples.gallery.examples

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.jantursky.kascii.components.AsciiTree
import com.jantursky.kascii.components.AsciiTreeNode

private val Modules =
    AsciiTreeNode(
        "kascii",
        listOf(
            AsciiTreeNode("core", listOf(AsciiTreeNode("Grid.kt"), AsciiTreeNode("Fields.kt"))),
            AsciiTreeNode("compose", listOf(AsciiTreeNode("AsciiViews.kt"))),
            AsciiTreeNode("README.md"),
        ),
    )

// The caller holds the open folders and the selection. A click only reports the row, so the tree changes when the
// state does. Click a folder to open it, or use Tab and Enter.
@Composable
fun InteractiveTreeExample(modifier: Modifier = Modifier) {
    var expandedFolders by remember { mutableStateOf(setOf(listOf("kascii"))) }
    var selectedPath by remember { mutableStateOf<List<String>?>(null) }
    AsciiTree(
        root = Modules,
        modifier = modifier,
        expanded = expandedFolders,
        selected = selectedPath,
        onToggle = { path ->
            expandedFolders =
                if (path in expandedFolders) expandedFolders - setOf(path) else expandedFolders + setOf(path)
        },
        onSelect = { selectedPath = it },
    )
}
