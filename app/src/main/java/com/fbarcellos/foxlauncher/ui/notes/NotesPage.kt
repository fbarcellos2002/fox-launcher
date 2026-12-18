package com.fbarcellos.foxlauncher.ui.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.NoteExportFormat
import com.fbarcellos.foxlauncher.data.model.QuickNote
import com.fbarcellos.foxlauncher.data.model.TaskList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SidePanelTab { NOTES, TASKS }

/**
 * Painel esquerdo separado em duas abas totalmente independentes:
 * - Notas: Hub rápido de notas, editor livre sem limite de caracteres, exportar (.txt/.doc/.pdf) e imprimir.
 * - Tarefas: Hub rápido de listas de tarefas independentes (apagar notas nunca apaga tarefas!),
 *   checkboxes, contador, limpar concluídas, exportar (.txt/.doc/.pdf) e imprimir.
 */
@Composable
fun NotesSidePage(
    notes: List<QuickNote>,
    taskLists: List<TaskList>,
    onCreateNote: (onCreated: (String) -> Unit) -> Unit,
    onUpdateNote: (id: String, title: String, content: String) -> Unit,
    onToggleNotePin: (id: String) -> Unit,
    onDeleteNote: (id: String) -> Unit,
    onRestoreNote: (QuickNote) -> Unit,
    onCreateTaskList: (onCreated: (String) -> Unit) -> Unit,
    onRenameTaskList: (listId: String, title: String) -> Unit,
    onToggleTaskListPin: (listId: String) -> Unit,
    onDeleteTaskList: (listId: String) -> Unit,
    onRestoreTaskList: (TaskList) -> Unit,
    onAddTaskToList: (listId: String?, text: String, onListResolved: (String) -> Unit) -> Unit,
    onToggleTaskInList: (listId: String, taskId: String) -> Unit,
    onDeleteTaskInList: (listId: String, taskId: String) -> Unit,
    onClearCompletedTasksInList: (listId: String) -> Unit,
    onExportNote: (QuickNote, NoteExportFormat) -> Unit,
    onPrintNote: (QuickNote) -> Unit,
    onShareNote: (QuickNote) -> Unit,
    externalSelectionRequest: Pair<Boolean, String>? = null,
    onExternalSelectionConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(SidePanelTab.NOTES) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var undoNote by remember { mutableStateOf<QuickNote?>(null) }
    var undoTaskList by remember { mutableStateOf<TaskList?>(null) }

    val sortedNotes = remember(notes) {
        notes.sortedWith(compareByDescending<QuickNote> { it.pinned }.thenByDescending { it.updatedAt })
    }
    val sortedTaskLists = remember(taskLists) {
        taskLists.sortedWith(compareByDescending<TaskList> { it.pinned }.thenByDescending { it.updatedAt })
    }

    val trimmedSearch = searchQuery.trim()
    val displayedNotes = remember(sortedNotes, trimmedSearch) {
        if (trimmedSearch.isEmpty()) {
            sortedNotes
        } else {
            sortedNotes.filter {
                it.title.contains(trimmedSearch, ignoreCase = true) ||
                    it.content.contains(trimmedSearch, ignoreCase = true)
            }
        }
    }
    val displayedTaskLists = remember(sortedTaskLists, trimmedSearch) {
        if (trimmedSearch.isEmpty()) {
            sortedTaskLists
        } else {
            sortedTaskLists.filter { list ->
                list.title.contains(trimmedSearch, ignoreCase = true) ||
                    list.tasks.any { it.text.contains(trimmedSearch, ignoreCase = true) }
            }
        }
    }

    var selectedNoteId by remember { mutableStateOf<String?>(null) }
    var selectedTaskListId by remember { mutableStateOf<String?>(null) }

    // Seleciona aba/nota/lista automaticamente quando aberto pela Busca da Gaveta ou pelo Widget
    LaunchedEffect(externalSelectionRequest) {
        val req = externalSelectionRequest ?: return@LaunchedEffect
        val (isTasks, targetId) = req
        showSearchBar = false
        searchQuery = ""
        activeTab = if (isTasks) SidePanelTab.TASKS else SidePanelTab.NOTES
        if (targetId.isNotBlank()) {
            if (isTasks) selectedTaskListId = targetId else selectedNoteId = targetId
        }
        onExternalSelectionConsumed()
    }

    LaunchedEffect(undoNote?.id, undoTaskList?.id) {
        if (undoNote != null || undoTaskList != null) {
            delay(5_000L)
            undoNote = null
            undoTaskList = null
        }
    }

    val activeNote = remember(displayedNotes, selectedNoteId) {
        displayedNotes.firstOrNull { it.id == selectedNoteId } ?: displayedNotes.firstOrNull()
    }
    LaunchedEffect(activeNote?.id) {
        if (activeNote != null && selectedNoteId != activeNote.id) {
            selectedNoteId = activeNote.id
        }
    }

    val activeTaskList = remember(displayedTaskLists, selectedTaskListId) {
        displayedTaskLists.firstOrNull { it.id == selectedTaskListId } ?: displayedTaskLists.firstOrNull()
    }
    LaunchedEffect(activeTaskList?.id) {
        if (activeTaskList != null && selectedTaskListId != activeTaskList.id) {
            selectedTaskListId = activeTaskList.id
        }
    }

    val notesHubState = rememberLazyListState()
    val tasksHubState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var titleDraft by remember(activeNote?.id) { mutableStateOf(activeNote?.title.orEmpty()) }
    var contentDraft by remember(activeNote?.id) { mutableStateOf(activeNote?.content.orEmpty()) }

    var taskListTitleDraft by remember(activeTaskList?.id) { mutableStateOf(activeTaskList?.title.orEmpty()) }
    var newTaskDraft by remember(activeTaskList?.id) { mutableStateOf("") }

    val dateFormatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR")) }

    fun flushNoteDraft() {
        val current = activeNote ?: return
        if (titleDraft != current.title || contentDraft != current.content) {
            onUpdateNote(current.id, titleDraft, contentDraft)
        }
    }

    fun flushTaskTitleDraft() {
        val current = activeTaskList ?: return
        if (taskListTitleDraft != current.title) {
            onRenameTaskList(current.id, taskListTitleDraft)
        }
    }

    val createAndSelectNote = {
        flushNoteDraft()
        activeTab = SidePanelTab.NOTES
        onCreateNote { newId ->
            selectedNoteId = newId
            coroutineScope.launch { notesHubState.animateScrollToItem(0) }
        }
    }

    val createAndSelectTaskList = {
        flushTaskTitleDraft()
        activeTab = SidePanelTab.TASKS
        onCreateTaskList { newId ->
            selectedTaskListId = newId
            coroutineScope.launch { tasksHubState.animateScrollToItem(0) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
    ) {
        // Cabeçalho com seletor independente Notas | Tarefas + botão criar do tipo ativo
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Abas Notas | Tarefas
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TabPillButton(
                        label = "Notas",
                        count = sortedNotes.size,
                        selected = activeTab == SidePanelTab.NOTES,
                        onClick = {
                            if (activeTab != SidePanelTab.NOTES) {
                                flushTaskTitleDraft()
                                activeTab = SidePanelTab.NOTES
                            }
                        },
                    )
                    TabPillButton(
                        label = "Tarefas",
                        count = sortedTaskLists.sumOf { l -> l.tasks.count { !it.done } },
                        selected = activeTab == SidePanelTab.TASKS,
                        onClick = {
                            if (activeTab != SidePanelTab.TASKS) {
                                flushNoteDraft()
                                activeTab = SidePanelTab.TASKS
                            }
                        },
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) searchQuery = ""
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(if (showSearchBar) R.drawable.ic_close else R.drawable.ic_search),
                            contentDescription = "Buscar notas e tarefas",
                            tint = if (showSearchBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Button(
                        onClick = {
                            if (activeTab == SidePanelTab.NOTES) createAndSelectNote() else createAndSelectTaskList()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (activeTab == SidePanelTab.NOTES) "Nota" else "Lista",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        if (showSearchBar) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = {
                    Text(
                        if (activeTab == SidePanelTab.NOTES) "Buscar em notas..." else "Buscar em listas e tarefas...",
                    )
                },
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (activeTab == SidePanelTab.NOTES) {
            NotesTabContent(
                sortedNotes = displayedNotes,
                activeNote = activeNote,
                hubListState = notesHubState,
                titleDraft = titleDraft,
                contentDraft = contentDraft,
                dateFormatter = dateFormatter,
                onTitleChange = { titleDraft = it },
                onContentChange = { contentDraft = it },
                onSelectNote = { id ->
                    if (selectedNoteId != id) {
                        flushNoteDraft()
                        selectedNoteId = id
                    }
                },
                onCreateNote = createAndSelectNote,
                onUpdateNote = onUpdateNote,
                onTogglePin = onToggleNotePin,
                onDeleteNote = { id ->
                    val base = sortedNotes.firstOrNull { it.id == id }
                    val deleted = if (base != null && activeNote?.id == id) {
                        base.copy(title = titleDraft, content = contentDraft)
                    } else {
                        base
                    }
                    undoTaskList = null
                    undoNote = deleted
                    onDeleteNote(id)
                },
                onExportNote = onExportNote,
                onPrintNote = onPrintNote,
                onShareNote = onShareNote,
                modifier = Modifier.weight(1f),
            )
        } else {
            TasksTabContent(
                sortedTaskLists = displayedTaskLists,
                activeTaskList = activeTaskList,
                hubListState = tasksHubState,
                titleDraft = taskListTitleDraft,
                newTaskDraft = newTaskDraft,
                dateFormatter = dateFormatter,
                onTitleChange = { taskListTitleDraft = it },
                onNewTaskChange = { newTaskDraft = it },
                onSelectTaskList = { id ->
                    if (selectedTaskListId != id) {
                        flushTaskTitleDraft()
                        selectedTaskListId = id
                    }
                },
                onRenameTaskList = onRenameTaskList,
                onTogglePin = onToggleTaskListPin,
                onDeleteTaskList = { id ->
                    val deleted = sortedTaskLists.firstOrNull { it.id == id }
                    undoNote = null
                    undoTaskList = deleted
                    onDeleteTaskList(id)
                },
                onAddTask = { text ->
                    onAddTaskToList(activeTaskList?.id, text) { resolvedId ->
                        selectedTaskListId = resolvedId
                    }
                    newTaskDraft = ""
                },
                onToggleTask = onToggleTaskInList,
                onDeleteTask = onDeleteTaskInList,
                onClearCompleted = onClearCompletedTasksInList,
                onExportList = { list, format -> onExportNote(list.asExportableNote(), format) },
                onPrintList = { list -> onPrintNote(list.asExportableNote()) },
                onShareList = { list -> onShareNote(list.asExportableNote()) },
                modifier = Modifier.weight(1f),
            )
        }
    }

    // Banner flutuante "Desfazer" ao apagar nota ou lista de tarefas
    val pendingUndoNote = undoNote
    val pendingUndoList = undoTaskList
    if (pendingUndoNote != null || pendingUndoList != null) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(bottom = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (pendingUndoNote != null) "Nota excluída" else "Lista de tarefas excluída",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        if (pendingUndoNote != null) {
                            onRestoreNote(pendingUndoNote)
                            activeTab = SidePanelTab.NOTES
                            selectedNoteId = pendingUndoNote.id
                            undoNote = null
                        } else if (pendingUndoList != null) {
                            onRestoreTaskList(pendingUndoList)
                            activeTab = SidePanelTab.TASKS
                            selectedTaskListId = pendingUndoList.id
                            undoTaskList = null
                        }
                    },
                ) {
                    Text(
                        text = "Desfazer",
                        color = MaterialTheme.colorScheme.inversePrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun TabPillButton(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = if (count > 0) "$label ($count)" else label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun NotesTabContent(
    sortedNotes: List<QuickNote>,
    activeNote: QuickNote?,
    hubListState: androidx.compose.foundation.lazy.LazyListState,
    titleDraft: String,
    contentDraft: String,
    dateFormatter: SimpleDateFormat,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onSelectNote: (String) -> Unit,
    onCreateNote: () -> Unit,
    onUpdateNote: (String, String, String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onExportNote: (QuickNote, NoteExportFormat) -> Unit,
    onPrintNote: (QuickNote) -> Unit,
    onShareNote: (QuickNote) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showExportMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        if (sortedNotes.isNotEmpty()) {
            LazyRow(
                state = hubListState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(sortedNotes, key = { it.id }) { note ->
                    val isSelected = activeNote?.id == note.id
                    val liveTitle = if (isSelected) titleDraft else note.title
                    val liveContent = if (isSelected) contentDraft else note.content
                    val displayLabel = liveTitle.trim()
                        .ifBlank { liveContent.lineSequence().firstOrNull()?.trim().orEmpty() }
                        .ifBlank { "Sem título" }
                    val prefix = if (note.pinned) "★ " else ""

                    HubChip(
                        label = "$prefix$displayLabel",
                        selected = isSelected,
                        onClick = { onSelectNote(note.id) },
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (activeNote == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(0.92f),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_edit),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Suas notas pessoais", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Escreva sem limite de caracteres, baixe em TXT, DOC ou PDF e imprima direto daqui. Suas tarefas ficam separadas na aba Tarefas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onCreateNote,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Text("Criar primeira nota")
                        }
                    }
                }
            }
        } else {
            val noteDraftSnapshot = remember(activeNote.id) {
                arrayOf(activeNote.title, activeNote.content)
            }
            noteDraftSnapshot[0] = titleDraft
            noteDraftSnapshot[1] = contentDraft
            val savedTitle by rememberUpdatedState(activeNote.title)
            val savedContent by rememberUpdatedState(activeNote.content)

            LaunchedEffect(activeNote.id, titleDraft, contentDraft) {
                if (titleDraft != activeNote.title || contentDraft != activeNote.content) {
                    delay(350L)
                    onUpdateNote(activeNote.id, titleDraft, contentDraft)
                }
            }
            DisposableEffect(activeNote.id) {
                onDispose {
                    val t = noteDraftSnapshot[0]
                    val c = noteDraftSnapshot[1]
                    if (t != savedTitle || c != savedContent) {
                        onUpdateNote(activeNote.id, t, c)
                    }
                }
            }

            val exportSnapshot = activeNote.copy(title = titleDraft, content = contentDraft, tasks = emptyList())

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${contentDraft.length} caracteres • ${dateFormatter.format(Date(activeNote.updatedAt))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { onTogglePin(activeNote.id) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = if (activeNote.pinned) "★ Fixada" else "☆ Fixar",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            ExportPrintMenuButton(
                                expanded = showExportMenu,
                                onExpandedChange = { showExportMenu = it },
                                onShare = {
                                    onUpdateNote(activeNote.id, titleDraft, contentDraft)
                                    onShareNote(exportSnapshot)
                                },
                                onExport = { fmt ->
                                    onUpdateNote(activeNote.id, titleDraft, contentDraft)
                                    onExportNote(exportSnapshot, fmt)
                                },
                                onPrint = {
                                    onUpdateNote(activeNote.id, titleDraft, contentDraft)
                                    onPrintNote(exportSnapshot)
                                },
                            )
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete),
                                    contentDescription = "Excluir nota",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (titleDraft.isEmpty()) {
                                Text(
                                    text = "Título da nota...",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                )
                            }
                            BasicTextField(
                                value = titleDraft,
                                onValueChange = onTitleChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.titleLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val minEditorHeight = if (LocalConfiguration.current.screenHeightDp < 540) 96.dp else 220.dp
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = minEditorHeight),
                        ) {
                            if (contentDraft.isEmpty()) {
                                Text(
                                    text = "Escreva livremente aqui (sem limite de caracteres)...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                )
                            }
                            BasicTextField(
                                value = contentDraft,
                                onValueChange = onContentChange,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }

            if (showDeleteConfirm) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = false },
                    title = { Text("Excluir nota?") },
                    text = {
                        Text(
                            "Apenas a nota \"${titleDraft.ifBlank { "Sem título" }}\" será removida. Suas tarefas continuam intactas.",
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDeleteConfirm = false
                                onDeleteNote(activeNote.id)
                            },
                        ) {
                            Text("Excluir", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
                    },
                )
            }
        }
    }
}

@Composable
private fun TasksTabContent(
    sortedTaskLists: List<TaskList>,
    activeTaskList: TaskList?,
    hubListState: androidx.compose.foundation.lazy.LazyListState,
    titleDraft: String,
    newTaskDraft: String,
    dateFormatter: SimpleDateFormat,
    onTitleChange: (String) -> Unit,
    onNewTaskChange: (String) -> Unit,
    onSelectTaskList: (String) -> Unit,
    onRenameTaskList: (String, String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteTaskList: (String) -> Unit,
    onAddTask: (String) -> Unit,
    onToggleTask: (String, String) -> Unit,
    onDeleteTask: (String, String) -> Unit,
    onClearCompleted: (String) -> Unit,
    onExportList: (TaskList, NoteExportFormat) -> Unit,
    onPrintList: (TaskList) -> Unit,
    onShareList: (TaskList) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showExportMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        if (sortedTaskLists.isNotEmpty()) {
            LazyRow(
                state = hubListState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(sortedTaskLists, key = { it.id }) { list ->
                    val isSelected = activeTaskList?.id == list.id
                    val liveTitle = if (isSelected) titleDraft else list.title
                    val displayLabel = liveTitle.trim().ifBlank { "Sem nome" }
                    val done = list.tasks.count { it.done }
                    val prefix = buildString {
                        if (list.pinned) append("★ ")
                        if (list.tasks.isNotEmpty()) append("[$done/${list.tasks.size}] ")
                    }

                    HubChip(
                        label = "$prefix$displayLabel",
                        selected = isSelected,
                        onClick = { onSelectTaskList(list.id) },
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (activeTaskList != null) {
            val titleSnapshot = remember(activeTaskList.id) { arrayOf(activeTaskList.title) }
            titleSnapshot[0] = titleDraft
            val savedTitle by rememberUpdatedState(activeTaskList.title)

            LaunchedEffect(activeTaskList.id, titleDraft) {
                if (titleDraft != activeTaskList.title) {
                    delay(350L)
                    onRenameTaskList(activeTaskList.id, titleDraft)
                }
            }
            DisposableEffect(activeTaskList.id) {
                onDispose {
                    val t = titleSnapshot[0]
                    if (t != savedTitle) onRenameTaskList(activeTaskList.id, t)
                }
            }
        }

        val completedCount = activeTaskList?.tasks?.count { it.done } ?: 0
        val totalCount = activeTaskList?.tasks?.size ?: 0

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (activeTaskList != null) {
                    val exportList = activeTaskList.copy(title = titleDraft.ifBlank { "Tarefas" })
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "$completedCount/$totalCount feitas • ${dateFormatter.format(Date(activeTaskList.updatedAt))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { onTogglePin(activeTaskList.id) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = if (activeTaskList.pinned) "★ Fixada" else "☆ Fixar",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            ExportPrintMenuButton(
                                expanded = showExportMenu,
                                onExpandedChange = { showExportMenu = it },
                                onShare = {
                                    onRenameTaskList(activeTaskList.id, titleDraft)
                                    onShareList(exportList)
                                },
                                onExport = { fmt ->
                                    onRenameTaskList(activeTaskList.id, titleDraft)
                                    onExportList(exportList, fmt)
                                },
                                onPrint = {
                                    onRenameTaskList(activeTaskList.id, titleDraft)
                                    onPrintList(exportList)
                                },
                            )
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete),
                                    contentDescription = "Excluir lista de tarefas",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    if (activeTaskList != null) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (titleDraft.isEmpty()) {
                                Text(
                                    text = "Nome da lista...",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                )
                            }
                            BasicTextField(
                                value = titleDraft,
                                onValueChange = onTitleChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.titleLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    } else {
                        Text(
                            text = "Minhas tarefas",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Independentes das suas notas. Adicione sua primeira tarefa abaixo ou crie várias listas pelo botão + Lista.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Campo sempre pronto para adicionar tarefa
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newTaskDraft,
                            onValueChange = onNewTaskChange,
                            singleLine = true,
                            placeholder = { Text("Nova tarefa...") },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                cursorColor = MaterialTheme.colorScheme.primary,
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (newTaskDraft.isNotBlank()) onAddTask(newTaskDraft)
                                },
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = { if (newTaskDraft.isNotBlank()) onAddTask(newTaskDraft) },
                            enabled = newTaskDraft.isNotBlank(),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = "Adicionar tarefa",
                                tint = if (newTaskDraft.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                            )
                        }
                    }

                    if (activeTaskList != null && completedCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = { onClearCompleted(activeTaskList.id) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text("Limpar concluídas", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    if (activeTaskList != null && activeTaskList.tasks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        activeTaskList.tasks.forEach { task ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleTask(activeTaskList.id, task.id) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = task.done,
                                    onCheckedChange = { onToggleTask(activeTaskList.id, task.id) },
                                )
                                Text(
                                    text = task.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None,
                                    ),
                                    color = if (task.done) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onDeleteTask(activeTaskList.id, task.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = "Remover tarefa",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        if (showDeleteConfirm && activeTaskList != null) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Excluir lista de tarefas?") },
                text = {
                    Text(
                        "A lista \"${titleDraft.ifBlank { "Sem nome" }}\" será removida permanentemente. Suas notas continuam intactas.",
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirm = false
                            onDeleteTaskList(activeTaskList.id)
                        },
                    ) {
                        Text("Excluir", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
                },
            )
        }
    }
}

@Composable
private fun HubChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            selectedBorderColor = Color.Transparent,
        ),
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                modifier = Modifier.widthIn(max = 148.dp),
            )
        },
    )
}

@Composable
private fun ExportPrintMenuButton(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onShare: () -> Unit,
    onExport: (NoteExportFormat) -> Unit,
    onPrint: () -> Unit,
) {
    Box {
        IconButton(onClick = { onExpandedChange(true) }) {
            Icon(
                painter = painterResource(R.drawable.ic_update),
                contentDescription = "Compartilhar, baixar ou imprimir",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
        ) {
            DropdownMenuItem(
                text = { Text("Compartilhar...") },
                onClick = {
                    onExpandedChange(false)
                    onShare()
                },
            )
            DropdownMenuItem(
                text = { Text("Baixar como Texto (.txt)") },
                onClick = {
                    onExpandedChange(false)
                    onExport(NoteExportFormat.TXT)
                },
            )
            DropdownMenuItem(
                text = { Text("Baixar como Documento (.doc)") },
                onClick = {
                    onExpandedChange(false)
                    onExport(NoteExportFormat.DOC)
                },
            )
            DropdownMenuItem(
                text = { Text("Baixar como PDF (.pdf)") },
                onClick = {
                    onExpandedChange(false)
                    onExport(NoteExportFormat.PDF)
                },
            )
            DropdownMenuItem(
                text = { Text("Imprimir") },
                onClick = {
                    onExpandedChange(false)
                    onPrint()
                },
            )
        }
    }
}

private fun TaskList.asExportableNote(): QuickNote = QuickNote(
    id = id,
    title = title.ifBlank { "Tarefas" },
    content = "",
    tasks = tasks,
    updatedAt = updatedAt,
    pinned = pinned,
)
