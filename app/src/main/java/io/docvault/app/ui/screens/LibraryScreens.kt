package io.docvault.app.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.docvault.app.data.db.CategoryWithStats
import io.docvault.app.data.db.DocumentWithCategory
import io.docvault.app.data.db.SubcategoryEntity
import io.docvault.app.data.repository.DocumentRepository
import io.docvault.app.ui.DocumentSortOrder
import io.docvault.app.ui.components.DocumentRowCard
import io.docvault.app.ui.components.EmptyStateView
import io.docvault.app.ui.components.VaultCard
import io.docvault.app.ui.components.categoryIconFor
import io.docvault.app.ui.components.formatShortDate

@Composable
fun LibraryScreen(
    documents: List<DocumentWithCategory>,
    categories: List<CategoryWithStats>,
    initialCategoryId: String?,
    repository: DocumentRepository,
    onDocumentClick: (String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onAddDocumentClick: () -> Unit,
    onOpenCategories: () -> Unit
) {
    var selectedCategoryId by remember(initialCategoryId) { mutableStateOf(initialCategoryId) }
    var sortOrder by remember { mutableStateOf(DocumentSortOrder.RECENTLY_ADDED) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val filtered = remember(documents, selectedCategoryId, sortOrder) {
        val base = if (selectedCategoryId == null) documents else documents.filter { it.categoryId == selectedCategoryId }
        when (sortOrder) {
            DocumentSortOrder.RECENTLY_ADDED -> base.sortedByDescending { it.createdAt }
            DocumentSortOrder.ALPHABETICAL -> base.sortedBy { it.title.lowercase() }
            DocumentSortOrder.DOCUMENT_TYPE -> base.sortedBy { it.documentType.lowercase() }
            DocumentSortOrder.MODIFIED_DATE -> base.sortedByDescending { it.updatedAt }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Document Library",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "${filtered.size} ${if (filtered.size == 1) "document" else "documents"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onOpenCategories) {
                    Text("Categories")
                }
                Box {
                    IconButton(onClick = { sortMenuExpanded = true }) {
                        Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = "Sort documents")
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        DocumentSortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = order.label,
                                        color = if (order == sortOrder) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    sortOrder = order
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCategoryId == null,
                    onClick = { selectedCategoryId = null },
                    label = { Text("All") }
                )
            }
            items(categories, key = { it.id }) { cat ->
                FilterChip(
                    selected = selectedCategoryId == cat.id,
                    onClick = {
                        selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                    },
                    label = { Text("${cat.name} (${cat.documentCount})") }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.FolderOpen,
                title = "No documents here",
                subtitle = "Add a document or select a different category filter.",
                action = {
                    Button(onClick = onAddDocumentClick) {
                        Text("Add Document")
                    }
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { doc ->
                    DocumentRowCard(
                        document = doc,
                        repository = repository,
                        onClick = { onDocumentClick(doc.id) },
                        onToggleFavorite = { onToggleFavorite(doc.id, doc.isFavorite) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    categories: List<CategoryWithStats>,
    subcategories: List<SubcategoryEntity>,
    onBack: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onCreateCategory: (String) -> Unit,
    onCreateSubcategory: (String, String) -> Unit,
    onDeleteCustomCategory: (String) -> Unit
) {
    var showNewCatDialog by remember { mutableStateOf(false) }
    var newSubParentId by remember { mutableStateOf<String?>(null) }
    var inputText by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Categories") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        inputText = ""
                        showNewCatDialog = true
                    }) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New category")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(categories, key = { it.id }) { cat ->
                val subs = subcategories.filter { it.categoryId == cat.id }
                VaultCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onCategoryClick(cat.id) }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = categoryIconFor(cat.iconKey),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = cat.name, style = MaterialTheme.typography.titleMedium)
                                val updatedText = cat.lastUpdatedAt?.let { "Updated ${formatShortDate(it)}" }
                                    ?: "No documents yet"
                                Text(
                                    text = "${cat.documentCount} ${if (cat.documentCount == 1) "document" else "documents"} • $updatedText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                inputText = ""
                                newSubParentId = cat.id
                            }) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = "Add subcategory",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (!cat.isSystem && cat.documentCount == 0) {
                                IconButton(onClick = { onDeleteCustomCategory(cat.id) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete category",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        if (subs.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = subs.joinToString(" • ") { it.name },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewCatDialog) {
        AlertDialog(
            onDismissRequest = { showNewCatDialog = false },
            title = { Text("Create Category") },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("Category name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateCategory(inputText)
                        showNewCatDialog = false
                    },
                    enabled = inputText.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewCatDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (newSubParentId != null) {
        AlertDialog(
            onDismissRequest = { newSubParentId = null },
            title = { Text("Create Subcategory") },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("Subcategory name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateSubcategory(newSubParentId!!, inputText)
                        newSubParentId = null
                    },
                    enabled = inputText.isNotBlank()
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { newSubParentId = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    favorites: List<DocumentWithCategory>,
    repository: DocumentRepository,
    onBack: () -> Unit,
    onDocumentClick: (String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Favorites") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (favorites.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.StarOutline,
                title = "No favorite documents",
                subtitle = "Star important documents like your Aadhaar card, passport, or insurance policy for quick access.",
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(favorites, key = { it.id }) { doc ->
                    DocumentRowCard(
                        document = doc,
                        repository = repository,
                        onClick = { onDocumentClick(doc.id) },
                        onToggleFavorite = { onToggleFavorite(doc.id, doc.isFavorite) }
                    )
                }
            }
        }
    }
}
