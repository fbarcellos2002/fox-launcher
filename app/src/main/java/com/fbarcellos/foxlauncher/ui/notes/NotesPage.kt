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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.NoteExportFormat
import com.fbarcellos.foxlauncher.data.model.QuickNote
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Painel esquerdo de Bloco de Notas & Tarefas com:
 * - Hub rápido no topo para alternar/criar notas
 * - Editor livre sem limite de caracteres com salvamento automático
 * - Lista de tarefas (checklist) integrada em qualquer nota
 * - Exportação nativa (.txt, .doc, .pdf) e Impressão (PrintManager)
 */
@Composable
fun NotesSidePage(
    notes: List<QuickNote>,
    onCreateNote: (onCreated: (String) -> Unit) -> Unit,
    onUpdateNote: (id: String, title: String, content: String) -> Unit,
    onTogglePin: (id: String) -> Unit,
    onDeleteNote: (id: String) -> Unit,
    onAddTask: (noteId: String, text: String) -> Unit,
    onToggleTask: (noteId: String, taskId: String) -> Unit,
    onDeleteTask: (noteId: String, taskId: String) -> Unit,
    onClearCompletedTasks: (noteId: String) -> Unit,
    onExportNote: (QuickNote, NoteExportFormat) -> Unit,
    onPrintNote: (QuickNote) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sortedNotes = remember(notes) {
        notes.sortedWith(compareByDescending<QuickNote> { it.pinned }.thenByDescending { it.updatedAt })
    }

    var selectedNoteId by remember { mutableStateOf<String?>(null) }
    val hubListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Mantém sempre uma nota válida selecionada se existir alguma
    val activeNote = remember(sortedNotes, selectedNoteId) {
        sortedNotes.firstOrNull { it.id == selectedNoteId } ?: sortedNotes.firstOrNull()
    }
    LaunchedEffect(activeNote?.id) {
        if (activeNote != null && selectedNoteId != activeNote.id) {
            selectedNoteId = activeNote.id
        }
    }

    var titleDraft by remember(activeNote?.id) { mutableStateOf(activeNote?.title.orEmpty()) }
    var contentDraft by remember(activeNote?.id) { mutableStateOf(activeNote?.content.orEmpty()) }
    var newTaskDraft by remember(activeNote?.id) { mutableStateOf("") }

    var showExportMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val dateFormatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR")) }

    fun flushDraft() {
        val current = activeNote ?: return
        if (titleDraft != current.title || contentDraft != current.content) {
            onUpdateNote(current.id, titleDraft, contentDraft)
        }
    }

    val createAndSelectNote = {
        flushDraft()
        onCreateNote { newId ->
            selectedNoteId = newId
            coroutineScope.launch { hubListState.animateScrollToItem(0) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        // Cabeçalho com fundo de alto contraste (legível sobre qualquer papel de parede)
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Notas & Tarefas",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Button(
                    onClick = createAndSelectNote,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nova nota", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Hub horizontal de seleção rápida de notas (cores explícitas com alto contraste)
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
                        .ifBlank { note.tasks.firstOrNull()?.text.orEmpty() }
                        .ifBlank { "Sem título" }
                    val prefix = buildString {
                        if (note.pinned) append("★ ")
                        if (note.tasks.isNotEmpty()) {
                            val done = note.tasks.count { it.done }
                            append("[$done/${note.tasks.size}] ")
                        }
                    }

                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (selectedNoteId != note.id) {
                                flushDraft()
                                selectedNoteId = note.id
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                            selectedBorderColor = Color.Transparent,
                        ),
                        label = {
                            Text(
                                text = "$prefix$displayLabel",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                modifier = Modifier.widthIn(max = 148.dp),
                            )
                        },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (activeNote == null) {
            // Estado vazio acolhedor
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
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
                        Text(
                            text = "Seu bloco de notas pessoal",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Crie notas sem limite de caracteres, listas de tarefas, salve em TXT/DOC/PDF ou imprima direto daqui.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = createAndSelectNote,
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
            // Autosave silencioso (debounce 350ms) sem limite de caracteres + flush ao sair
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

            val currentSnapshot = activeNote.copy(
                title = titleDraft,
                content = contentDraft,
            )
            val completedCount = activeNote.tasks.count { it.done }

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Barra superior de ações da nota (data, fixar, baixar/imprimir, excluir)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${contentDraft.length} caracteres • ${dateFormatter.format(Date(activeNote.updatedAt))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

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

                            Box {
                                IconButton(onClick = { showExportMenu = true }) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_update),
                                        contentDescription = "Baixar ou imprimir nota",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                DropdownMenu(
                                    expanded = showExportMenu,
                                    onDismissRequest = { showExportMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Baixar como Texto (.txt)") },
                                        onClick = {
                                            showExportMenu = false
                                            onUpdateNote(activeNote.id, titleDraft, contentDraft)
                                            onExportNote(currentSnapshot, NoteExportFormat.TXT)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Baixar como Documento (.doc)") },
                                        onClick = {
                                            showExportMenu = false
                                            onUpdateNote(activeNote.id, titleDraft, contentDraft)
                                            onExportNote(currentSnapshot, NoteExportFormat.DOC)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Baixar como PDF (.pdf)") },
                                        onClick = {
                                            showExportMenu = false
                                            onUpdateNote(activeNote.id, titleDraft, contentDraft)
                                            onExportNote(currentSnapshot, NoteExportFormat.PDF)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Imprimir nota") },
                                        onClick = {
                                            showExportMenu = false
                                            onUpdateNote(activeNote.id, titleDraft, contentDraft)
                                            onPrintNote(currentSnapshot)
                                        },
                                    )
                                }
                            }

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

                    // Área rolável da nota: Título + Texto livre (sem limite!) + Tarefas
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        // Campo de Título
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
                                onValueChange = { titleDraft = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.titleLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Campo de texto livre — SEM LIMITE de caracteres nem de linhas
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 130.dp),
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
                                onValueChange = { contentDraft = it },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(10.dp))

                        // Seção de Tarefas (Checklist)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (activeNote.tasks.isEmpty()) {
                                    "Tarefas"
                                } else {
                                    "Tarefas ($completedCount/${activeNote.tasks.size})"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (completedCount > 0) {
                                TextButton(
                                    onClick = { onClearCompletedTasks(activeNote.id) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text("Limpar concluídas", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Adicionar nova tarefa
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = newTaskDraft,
                                onValueChange = { newTaskDraft = it },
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
                                        if (newTaskDraft.isNotBlank()) {
                                            onAddTask(activeNote.id, newTaskDraft)
                                            newTaskDraft = ""
                                        }
                                    },
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = {
                                    if (newTaskDraft.isNotBlank()) {
                                        onAddTask(activeNote.id, newTaskDraft)
                                        newTaskDraft = ""
                                    }
                                },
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

                        if (activeNote.tasks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            activeNote.tasks.forEach { task ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onToggleTask(activeNote.id, task.id) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = task.done,
                                        onCheckedChange = { onToggleTask(activeNote.id, task.id) },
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
                                        onClick = { onDeleteTask(activeNote.id, task.id) },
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

            if (showDeleteConfirm) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = false },
                    title = { Text("Excluir nota?") },
                    text = {
                        Text(
                            "A nota \"${titleDraft.ifBlank { "Sem título" }}\" e suas tarefas serão removidas permanentemente.",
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
