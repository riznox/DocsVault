package io.docvault.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.docvault.app.data.db.CategoryWithStats
import io.docvault.app.data.db.DocumentWithCategory
import io.docvault.app.data.repository.DocumentRepository
import io.docvault.app.ui.components.DocumentRowCard
import io.docvault.app.ui.components.EmptyStateView
import io.docvault.app.ui.components.VaultCard
import io.docvault.app.ui.components.categoryIconFor

@Composable
fun HomeScreen(
    totalCount: Int,
    recentDocuments: List<DocumentWithCategory>,
    favoriteDocuments: List<DocumentWithCategory>,
    categories: List<CategoryWithStats>,
    repository: DocumentRepository,
    onSearchClick: () -> Unit,
    onAddDocumentClick: () -> Unit,
    onDocumentClick: (String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onCategoryClick: (String) -> Unit,
    onSeeAllCategories: () -> Unit,
    onSeeAllFavorites: () -> Unit,
    onSeeAllDocuments: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header + Total Count
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "DocVault",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$totalCount ${if (totalCount == 1) "document" else "documents"} stored locally",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = onAddDocumentClick) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Document")
                }
            }
        }

        // Prominent Search Bar
        item {
            VaultCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onSearchClick
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Find my Aadhaar card, electricity bills...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Favorites Quick Access (if any)
        if (favoriteDocuments.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Favorites",
                    actionLabel = "View all",
                    onAction = onSeeAllFavorites
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(favoriteDocuments.take(6), key = { it.id }) { doc ->
                        VaultCard(
                            modifier = Modifier.width(180.dp),
                            onClick = { onDocumentClick(doc.id) }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = doc.categoryName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = doc.documentType,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Document Categories
        item {
            SectionHeader(
                title = "Categories",
                actionLabel = "Manage",
                onAction = onSeeAllCategories
            )
            Spacer(modifier = Modifier.height(10.dp))
            val topCategories = categories.take(6)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (pair in topCategories.chunked(2)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (cat in pair) {
                            VaultCard(
                                modifier = Modifier.weight(1f),
                                onClick = { onCategoryClick(cat.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = categoryIconFor(cat.iconKey),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${cat.documentCount} ${if (cat.documentCount == 1) "file" else "files"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Recently Added
        item {
            SectionHeader(
                title = "Recently Added",
                actionLabel = if (recentDocuments.isNotEmpty()) "All files" else null,
                onAction = onSeeAllDocuments
            )
        }

        if (recentDocuments.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Outlined.FolderOpen,
                    title = "Your vault is empty",
                    subtitle = "Add an ID, bill, receipt, or certificate. DocVault will organize and name it automatically.",
                    action = {
                        Button(onClick = onAddDocumentClick) {
                            Text("Add First Document")
                        }
                    }
                )
            }
        } else {
            items(recentDocuments.take(6), key = { it.id }) { doc ->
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

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onAction)
                    .padding(vertical = 4.dp, horizontal = 4.dp)
            )
        }
    }
}
