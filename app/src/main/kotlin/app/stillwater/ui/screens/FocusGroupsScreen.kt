package app.stillwater.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.stillwater.data.db.FocusGroup
import app.stillwater.data.repo.FocusGroupRepository
import app.stillwater.data.usage.InstalledApp
import app.stillwater.ui.components.AppIcon
import app.stillwater.ui.components.EmptyState
import app.stillwater.ui.components.Glyphs
import app.stillwater.ui.components.GroupedCard
import app.stillwater.ui.components.IconTile
import app.stillwater.ui.components.ListRow
import app.stillwater.ui.components.RowDivider
import app.stillwater.ui.components.SecondaryButton
import app.stillwater.ui.components.SectionFooter
import app.stillwater.ui.components.SheetHeader
import app.stillwater.ui.components.pressable
import app.stillwater.ui.components.rememberHaptics
import app.stillwater.ui.theme.ContinuousShape
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FocusGroupsViewModel @Inject constructor(private val repo: FocusGroupRepository) : ViewModel() {
    val groups: StateFlow<List<FocusGroup>?> = repo.groups.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun save(id: String?, name: String, icon: String, packages: List<String>) = viewModelScope.launch { repo.save(id, name, icon, packages) }
    val removed = MutableSharedFlow<FocusGroup>(extraBufferCapacity = 1)
    fun delete(g: FocusGroup) = viewModelScope.launch { repo.delete(g.id); removed.tryEmit(g) }
    fun undo(g: FocusGroup) = viewModelScope.launch { repo.restore(g) }
}

@Composable
fun FocusGroupsScreen(apps: List<InstalledApp>, onBack: () -> Unit, vm: FocusGroupsViewModel = hiltViewModel()) {
    val groups by vm.groups.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<FocusGroup?>(null) }
    var creating by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) {
        vm.removed.collect { gone ->
            val r = snackbar.showSnackbar("${gone.name} removed", actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) { haptics.tick(); vm.undo(gone) }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                Text("Focus groups", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(onClick = { creating = true }) { Icon(Icons.Outlined.Add, "New group") }
            }
            val list = groups
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                when {
                    list == null -> Unit
                    list.isEmpty() -> EmptyState(Icons.Outlined.Layers, "No focus groups", "Save a set of apps you often block together, like Social or Games, then start a session with one tap.") {
                        SecondaryButton("New group", { creating = true }, Modifier.width(200.dp))
                    }
                    else -> {
                        GroupedCard {
                            list.forEachIndexed { i, g ->
                                Row(Modifier.pressable { editing = g }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconTile(Glyphs.of(g.emoji))
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(g.name, style = MaterialTheme.typography.bodyLarge)
                                        Text("${g.packages.size} app${if (g.packages.size == 1) "" else "s"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) { g.packages.take(4).forEach { AppIcon(it, 26.dp) } }
                                }
                                if (i < list.lastIndex) RowDivider(startInset = 66.dp)
                            }
                        }
                        SectionFooter("Groups appear on Today so a session starts in one tap.")
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
    }
    if (creating) GroupSheet(null, apps, { n, e, p -> vm.save(null, n, e, p); creating = false }, null) { creating = false }
    editing?.let { g -> GroupSheet(g, apps, { n, e, p -> vm.save(g.id, n, e, p); editing = null }, { vm.delete(g); editing = null }) { editing = null } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupSheet(existing: FocusGroup?, apps: List<InstalledApp>, onSave: (String, String, List<String>) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var icon by remember { mutableStateOf(existing?.emoji ?: "phone") }
    var pkgs by remember { mutableStateOf(existing?.packages?.toSet() ?: emptySet()) }
    var picking by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
        if (picking) {
            AppPickerContent(apps, pkgs, true, "Apps in group", onCancel = { picking = false }, onDone = { pkgs = it; picking = false })
        } else Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetHeader(
                if (existing == null) "New group" else "Edit group", onCancel = onDismiss,
                actionLabel = if (existing == null) "Add" else "Save", actionEnabled = pkgs.isNotEmpty(), onAction = { onSave(name, icon, pkgs.toList()) },
            )
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GroupedCard {
                    TextField(
                        name, { name = it.take(app.stillwater.domain.InputLimits.NAME_MAX) }, singleLine = true, placeholder = { Text("Name") }, modifier = Modifier.fillMaxWidth(),
                        colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                    )
                    RowDivider()
                    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(Glyphs.all, key = { it.first }) { (key, vector) ->
                            val on = key == icon
                            Box(
                                Modifier.size(44.dp).clip(ContinuousShape(12.dp)).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .toggleable(on, role = Role.RadioButton, onValueChange = { icon = key }).semantics { contentDescription = key },
                                contentAlignment = Alignment.Center,
                            ) { Icon(vector, null, tint = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
                GroupedCard {
                    ListRow(
                        "Apps", chevron = true, onClick = { picking = true },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                pkgs.take(3).forEach { AppIcon(it, 24.dp) }
                                Spacer(Modifier.width(10.dp))
                                Text(if (pkgs.isEmpty()) "None" else "${pkgs.size}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                            }
                        },
                    )
                }
                if (onDelete != null) GroupedCard { ListRow("Delete group", destructive = true, onClick = onDelete) }
            }
        }
    }
}
