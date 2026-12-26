package it.ferdi.sheldon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as columnItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import it.ferdi.sheldon.data.DuplicateKind
import it.ferdi.sheldon.data.ImageCategory
import it.ferdi.sheldon.data.MediaItem

private enum class SheldonSection { PHONE, SEARCH, DUPLICATES, CHATGPT }

@Composable
fun SheldonScreen(
    state: SheldonState,
    visibleItems: List<MediaItem>,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onAnalyzeDuplicates: () -> Unit,
    onSemanticQueryChanged: (String) -> Unit,
    onSemanticSearch: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onCategorySelected: (ImageCategory?) -> Unit,
    onToggleSelection: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onMoveRequest: (String) -> Unit,
    onDeleteRequest: () -> Unit,
    onCorrectCategory: (ImageCategory) -> Unit,
    onOpenChatGptLibrary: () -> Unit,
    onOpenChatGptImages: () -> Unit,
    onOpenChatGptGuide: () -> Unit,
    onClearSelection: () -> Unit
) {
    var showMoveDialog by remember { mutableStateOf(false) }
    var showCorrectionDialog by remember { mutableStateOf(false) }
    var showDeletePreview by remember { mutableStateOf(false) }
    var activeSection by remember { mutableStateOf(SheldonSection.PHONE) }

    Scaffold(
        topBar = {
            Column {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sheldon", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                            Text(
                                when (activeSection) {
                                    SheldonSection.PHONE -> "Gestore locale delle immagini"
                                    SheldonSection.SEARCH -> "Ricerca immagini con intelligenza artificiale"
                                    SheldonSection.DUPLICATES -> "Analisi duplicati e immagini simili"
                                    SheldonSection.CHATGPT -> "Gestione assistita della Libreria ChatGPT"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (activeSection == SheldonSection.PHONE) {
                            IconButton(onClick = onRefresh) {
                                Icon(Icons.Default.Refresh, contentDescription = "Aggiorna galleria")
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeSection == SheldonSection.PHONE,
                        onClick = { activeSection = SheldonSection.PHONE },
                        label = { Text("Telefono") }
                    )
                    FilterChip(
                        selected = activeSection == SheldonSection.SEARCH,
                        onClick = { activeSection = SheldonSection.SEARCH },
                        label = { Text("Cerca") }
                    )
                    FilterChip(
                        selected = activeSection == SheldonSection.DUPLICATES,
                        onClick = { activeSection = SheldonSection.DUPLICATES },
                        label = { Text("Duplicati") }
                    )
                    FilterChip(
                        selected = activeSection == SheldonSection.CHATGPT,
                        onClick = { activeSection = SheldonSection.CHATGPT },
                        label = { Text("ChatGPT") }
                    )
                }
            }
        },
        bottomBar = {
            if (activeSection != SheldonSection.CHATGPT && state.selectedIds.isNotEmpty()) {
                SelectionBar(
                    selectedCount = state.selectedIds.size,
                    selectedBytes = state.items.filter { it.id in state.selectedIds }.sumOf { it.sizeBytes },
                    onMove = { showMoveDialog = true },
                    onDelete = { showDeletePreview = true },
                    onCorrect = { showCorrectionDialog = true },
                    onClear = onClearSelection
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (activeSection == SheldonSection.CHATGPT) {
                ChatGptLibraryPanel(
                    onOpenLibrary = onOpenChatGptLibrary,
                    onOpenImages = onOpenChatGptImages,
                    onOpenGuide = onOpenChatGptGuide
                )
            } else if (activeSection == SheldonSection.SEARCH) {
                SemanticSearchPanel(
                    state = state,
                    onRequestPermission = onRequestPermission,
                    onQueryChanged = onSemanticQueryChanged,
                    onSearch = onSemanticSearch,
                    onToggleSelection = onToggleSelection
                )
            } else if (activeSection == SheldonSection.DUPLICATES) {
                DuplicateReviewPanel(
                    state = state,
                    onRequestPermission = onRequestPermission,
                    onAnalyze = onAnalyzeDuplicates,
                    onToggleSelection = onToggleSelection
                )
            } else {
            if (state.hasAccess && !state.hasFullAccess) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Accesso limitato: Android mostra solo le immagini che hai selezionato. Concedi l'accesso completo per ordinare tutta la galleria.",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            SearchField(value = state.searchQuery, onValueChange = onSearchChanged)

            if (state.hasAccess) {
                SummaryRow(items = state.items)
                CategoryFilters(
                    selected = state.activeCategory,
                    items = state.items,
                    onSelected = onCategorySelected
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        visibleItems.size.toString() + " immagini",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = onSelectAll) {
                        Text("Seleziona tutte")
                    }
                }
            }

            when {
                !state.hasAccess -> PermissionPanel(onRequestPermission)
                state.isLoading && state.items.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
                state.items.isEmpty() -> EmptyGalleryPanel(onRefresh)
                visibleItems.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Nessuna immagine in questa categoria.")
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 116.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visibleItems, key = { it.id }) { image ->
                        MediaTile(
                            item = image,
                            selected = image.id in state.selectedIds,
                            onClick = { onToggleSelection(image.id) }
                        )
                    }
                }
            }

            state.message?.let { message ->
                Text(
                    text = message,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            }
        }
    }

    if (showMoveDialog) {
        MoveDialog(
            onDismiss = { showMoveDialog = false },
            onMove = { folder ->
                showMoveDialog = false
                onMoveRequest(folder)
            }
        )
    }

    if (showCorrectionDialog) {
        CategoryCorrectionDialog(
            onDismiss = { showCorrectionDialog = false },
            onCategorySelected = { category ->
                showCorrectionDialog = false
                onCorrectCategory(category)
            }
        )
    }

    if (showDeletePreview) {
        val selectedForPreview = state.items.filter { it.id in state.selectedIds }
        val selectedBytes = selectedForPreview.sumOf { it.sizeBytes }
        AlertDialog(
            onDismissRequest = { showDeletePreview = false },
            title = { Text("Controlla prima di eliminare") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        selectedForPreview.size.toString() + " immagini selezionate · " + formatBytes(selectedBytes),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("Controlla le anteprime. La cancellazione partirà solo dopo questa scelta e la successiva conferma di Android.")
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().height(132.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        columnItems(selectedForPreview, key = { it.id }) { image ->
                            AsyncImage(
                                model = image.uri,
                                contentDescription = image.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.width(112.dp).height(112.dp).clip(RoundedCornerShape(10.dp))
                            )
                        }
                    }
                    Text(
                        "Le immagini saranno rimosse dalla galleria del telefono. Questa operazione non può essere annullata da Sheldon.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeletePreview = false
                        onDeleteRequest()
                    },
                    enabled = selectedForPreview.isNotEmpty()
                ) {
                    Text("Continua con Android")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePreview = false }) { Text("Annulla") }
            }
        )
    }
}

@Composable
private fun SemanticSearchPanel(
    state: SheldonState,
    onRequestPermission: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onSearch: () -> Unit,
    onToggleSelection: (Long) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!state.hasAccess) {
            PermissionPanel(onRequestPermission)
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text(
                        "Che cosa vuoi trovare?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = state.semanticQuery,
                        onValueChange = onQueryChanged,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Es. fumetti, manga, Batman, animali…") },
                        shape = RoundedCornerShape(14.dp)
                    )
                    Button(
                        onClick = onSearch,
                        enabled = state.semanticQuery.isNotBlank() && !state.isSemanticSearching,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isSemanticSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (state.isSemanticSearching) "Analisi in corso…" else "Cerca nella galleria")
                    }
                    Text(
                        "La prima ricerca indicizza la galleria una volta sola. Sheldon elabora una foto alla volta, mostra i risultati man mano e riutilizza poi l'indice: le ricerche successive sono molto più rapide.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Ottimizzazioni: 70 token visivi, miniature da 256 px e salvataggi raggruppati. Foto e ricerche restano sul telefono.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (!state.hasFullAccess) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Accesso parziale: la ricerca considera soltanto le immagini autorizzate da Android.",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            state.semanticMessage?.let { message ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.semanticPhase == "error") MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.secondary
                    )
                    if (state.isSemanticSearching && state.semanticProgress != null) {
                        LinearProgressIndicator(
                            progress = state.semanticProgress.coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (state.isSemanticSearching && state.semanticTotal > 0) {
                        Text(
                            state.semanticCompleted.toString() + " / " + state.semanticTotal + " immagini",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (state.semanticResults.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        state.semanticResults.size.toString() + " risultati · più pertinenti in alto",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Seleziona per gestire",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 116.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(state.semanticResults, key = { it.item.id }) { result ->
                        SemanticMediaTile(
                            result = result,
                            selected = result.item.id in state.selectedIds,
                            onClick = { onToggleSelection(result.item.id) }
                        )
                    }
                }
            } else if (!state.isSemanticSearching && state.semanticMessage == null) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Puoi cercare per soggetto o contenuto: fumetti, carte illustrate, screenshot, paesaggi, animali e molto altro.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SemanticMediaTile(
    result: SemanticMediaResult,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Column {
            AsyncImage(
                model = result.item.uri,
                contentDescription = result.item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(116.dp)
            )
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    result.item.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Somiglianza " + String.format(java.util.Locale.ITALY, "%.3f", result.score),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    if (selected) "Selezionata" else "Tocca per selezionare",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DuplicateReviewPanel(
    state: SheldonState,
    onRequestPermission: () -> Unit,
    onAnalyze: () -> Unit,
    onToggleSelection: (Long) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Trova copie e immagini simili", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Sheldon confronta i file in locale: SHA-256 per riconoscere copie identiche e una firma visiva per suggerire immagini simili.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onAnalyze,
                    enabled = state.hasAccess && !state.isAnalyzingDuplicates && state.items.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.hasAnalyzedDuplicates) "Ripeti analisi" else "Analizza la libreria")
                }
                if (state.isAnalyzingDuplicates) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Sto confrontando le immagini sul dispositivo…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(
                    "Le immagini simili sono solo suggerimenti: controllale prima di decidere. Nessun file viene eliminato durante l'analisi.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        if (state.hasAccess && !state.hasFullAccess) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    "Accesso parziale: l'analisi considera soltanto le immagini autorizzate da Android.",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        if (state.hasAnalyzedDuplicates && state.duplicateGroups.isNotEmpty()) {
            val reclaimableBytes = state.duplicateGroups
                .filter { it.kind == DuplicateKind.EXACT }
                .sumOf { group ->
                    (group.images.sumOf { it.sizeBytes } - (group.images.maxOfOrNull { it.sizeBytes } ?: 0L))
                        .coerceAtLeast(0L)
                }
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Spazio potenzialmente recuperabile", fontWeight = FontWeight.SemiBold)
                    Text(
                        formatBytes(reclaimableBytes) + " stimati dalle sole copie identiche",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "È una stima: controlla i gruppi e conserva almeno una copia. Le immagini solo simili non vengono conteggiate.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        when {
            !state.hasAccess -> PermissionPanel(onRequestPermission)
            !state.hasAnalyzedDuplicates -> Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Avvia l'analisi per individuare copie e immagini simili.")
            }
            state.duplicateGroups.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Non ho trovato gruppi da controllare.")
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                columnItems(state.duplicateGroups, key = { it.id }) { group ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(group.kind.label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text(group.images.size.toString() + " immagini", style = MaterialTheme.typography.labelSmall)
                            }
                            Text(group.kind.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                columnItems(group.images, key = { it.id }) { image ->
                                    DuplicateMediaTile(
                                        item = image,
                                        selected = image.id in state.selectedIds,
                                        onClick = { onToggleSelection(image.id) }
                                    )
                                }
                            }
                            Text(
                                "Seleziona le immagini da gestire. Per eliminare, Android mostrerà la propria richiesta di conferma.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DuplicateMediaTile(
    item: MediaItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.width(164.dp).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column {
            AsyncImage(
                model = item.uri,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(112.dp)
            )
            Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text(formatBytes(item.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Text(item.width.toString() + " × " + item.height, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (selected) "Selezionata" else "Tocca per selezionare", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return bytes.toString() + " B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unitIndex = -1
    do {
        value /= 1024.0
        unitIndex++
    } while (value >= 1024.0 && unitIndex < units.lastIndex)
    return String.format(java.util.Locale.ITALY, "%.1f %s", value, units[unitIndex])
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        placeholder = { Text("Cerca per nome o cartella") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
private fun SummaryRow(items: List<MediaItem>) {
    val camera = items.count { it.category == ImageCategory.CAMERA }
    val screen = items.count { it.category == ImageCategory.SCREENSHOT }
    val digital = items.count { it.category == ImageCategory.DIGITAL }
    val drawings = items.count { it.category == ImageCategory.DRAWING }
    val memes = items.count { it.category == ImageCategory.MEME }
    val scans = items.count { it.category == ImageCategory.SCAN }
    val documents = items.count { it.category == ImageCategory.DOCUMENT }
    val edited = items.count { it.category == ImageCategory.EDITED }
    val uncertain = items.count { it.category == ImageCategory.OTHER }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SummaryPill("Totali", items.size)
        SummaryPill("Foto", camera)
        SummaryPill("Screenshot", screen)
        SummaryPill("Digitali", digital)
        SummaryPill("Disegni", drawings)
        SummaryPill("Meme", memes)
        SummaryPill("Scansioni", scans)
        SummaryPill("Documenti", documents)
        SummaryPill("Modificate", edited)
        SummaryPill("Da verificare", uncertain)
    }
}

@Composable
private fun SummaryPill(label: String, count: Int) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(count.toString(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CategoryFilters(
    selected: ImageCategory?,
    items: List<MediaItem>,
    onSelected: (ImageCategory?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelected(null) },
            label = { Text("Tutte") }
        )
        ImageCategory.entries.forEach { category ->
            val count = items.count { it.category == category }
            FilterChip(
                selected = selected == category,
                onClick = { onSelected(category) },
                label = { Text(category.label + " · " + count) }
            )
        }
    }
}

@Composable
private fun MediaTile(
    item: MediaItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Column {
            Box {
                AsyncImage(
                    model = item.uri,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Selezionata",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
                Text(
                    item.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    item.category.label + " · " + item.confidence + "%",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    item.relativePath.ifBlank { "Percorso non disponibile" },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SelectionBar(
    selectedCount: Int,
    selectedBytes: Long,
    onMove: () -> Unit,
    onCorrect: () -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(selectedCount.toString() + " selezionate", fontWeight = FontWeight.SemiBold)
                    Text("Spazio selezionato: " + formatBytes(selectedBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onClear) { Text("Annulla") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onMove,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.DriveFileMove, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Sposta")
                }
                OutlinedButton(
                    onClick = onCorrect,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Categoria")
                }
            }
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Delete, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Elimina selezionate")
            }
        }
    }
}

@Composable
private fun MoveDialog(
    onDismiss: () -> Unit,
    onMove: (String) -> Unit
) {
    var customName by remember { mutableStateOf("") }
    val quickFolders = listOf(
        "Foto", "Screenshot", "Scaricate",
        "Digitali", "Disegni", "Meme", "Scansioni", "Documenti",
        "Modificate", "Social", "Da-verificare"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sposta nelle cartelle del telefono") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Le immagini saranno spostate realmente in Pictures/Sheldon e compariranno nella galleria Android."
                )
                quickFolders.forEach { folder ->
                    OutlinedButton(
                        onClick = { onMove(folder) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(folder.replace('-', ' '))
                    }
                }
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Nome raccolta personalizzata") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onMove(customName.trim()) },
                enabled = customName.trim().isNotEmpty()
            ) {
                Text("Crea cartella e sposta")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        }
    )
}

@Composable
private fun CategoryCorrectionDialog(
    onDismiss: () -> Unit,
    onCategorySelected: (ImageCategory) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Correggi classificazione") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Scegli la categoria corretta. Sheldon ricorderà la tua scelta per queste immagini.")
                ImageCategory.entries.forEach { category ->
                    OutlinedButton(
                        onClick = { onCategorySelected(category) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(category.label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Chiudi") }
        }
    )
}

@Composable
private fun PermissionPanel(onRequestPermission: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Default.Image,
            contentDescription = null,
            modifier = Modifier.size(58.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text("La tua galleria, finalmente in ordine", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Sheldon deve poter leggere le immagini locali per riconoscerle e organizzarle. Le foto restano sul telefono: non vengono caricate su un server.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))
        Button(onClick = onRequestPermission) {
            Text("Concedi accesso alle immagini")
        }
    }
}

@Composable
private fun EmptyGalleryPanel(onRefresh: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Non ho trovato immagini accessibili.")
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onRefresh) { Text("Riprova") }
    }
}
