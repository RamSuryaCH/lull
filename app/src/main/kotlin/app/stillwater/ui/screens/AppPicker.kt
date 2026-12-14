package app.stillwater.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.stillwater.data.usage.InstalledApp
import app.stillwater.ui.components.AppIcon
import app.stillwater.ui.components.GroupedCard
import app.stillwater.ui.components.ListRow
import app.stillwater.ui.components.RowDivider
import app.stillwater.ui.components.SheetHeader
import app.stillwater.ui.theme.ContinuousShape

/**
 * The app chooser as plain content, so it can fill a sheet by itself or replace the content of a sheet
 * that is already open (only one sheet is shown at a time). Chosen apps float to the top.
 */
@Composable
fun AppPickerContent(
    apps: List<InstalledApp>,
    initial: Set<String>,
    multi: Boolean,
    title: String,
    exclude: Set<String> = emptySet(),
    onCancel: () -> Unit,
    onDone: (Set<String>) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(initial) }
    val shown = remember(apps, query, exclude) {
        apps.filter { it.pkg !in exclude && it.label.contains(query, ignoreCase = true) }.sortedByDescending { it.pkg in initial }
    }
    Column(Modifier.fillMaxHeight(0.92f)) {
        SheetHeader(
            title = title, onCancel = onCancel,
            actionLabel = if (multi) "Done" else "Choose", actionEnabled = multi || selected.isNotEmpty(),
            onAction = { onDone(selected) },
        )
        TextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text("Search") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            shape = ContinuousShape(12.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent, unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            item {
                GroupedCard {
                    shown.forEachIndexed { i, app ->
                        val on = app.pkg in selected
                        ListRow(
                            title = app.label,
                            leading = { AppIcon(app.pkg, 36.dp) },
                            trailing = { if (on) Icon(Icons.Filled.Check, "Selected", tint = MaterialTheme.colorScheme.primary) },
                            onClick = { selected = if (multi) (if (on) selected - app.pkg else selected + app.pkg) else setOf(app.pkg) },
                        )
                        if (i < shown.lastIndex) RowDivider(startInset = 66.dp)
                    }
                    if (shown.isEmpty()) ListRow(title = "No apps match “$query”")
                }
            }
        }
    }
}

/** The picker presented as its own sheet, for screens that have no sheet open. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerSheet(
    apps: List<InstalledApp>, initial: Set<String>, multi: Boolean, title: String,
    exclude: Set<String> = emptySet(), onDone: (Set<String>) -> Unit, onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
        AppPickerContent(apps, initial, multi, title, exclude, onCancel = onDismiss, onDone = onDone)
    }
}
