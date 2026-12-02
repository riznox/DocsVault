package io.docvault.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.docvault.app.data.repository.DocumentRepository
import io.docvault.app.domain.ai.SearchMatch
import io.docvault.app.ui.components.DocumentRowCard
import io.docvault.app.ui.components.EmptyStateView
import io.docvault.app.ui.components.SkeletonBox

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartSearchScreen(
    query: String,
    results: List<SearchMatch>,
    isSearching: Boolean,
    repository: DocumentRepository,
    onQueryChange: (String) -> Unit,
    onDocumentClick: (String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit
) {
    LaunchedEffect(Unit) {
        if (results.isEmpty() && query.isEmpty()) {
            onQueryChange("")
        }
    }

    val exampleQueries = listOf(
        "Find my Aadhaar card",
        "Show my electricity bills",
        "Find the receipt from last month",
        "Show my educational certificates",
        "Find documents related to insurance"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Smart Search",
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Search naturally across titles, categories, dates, and on-device OCR text.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Ask in plain language...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (query.isBlank()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Try asking",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                exampleQueries.forEach { example ->
                    AssistChip(
                        onClick = { onQueryChange(example) },
                        label = { Text(example) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {
            isSearching -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(3) {
                        SkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                        )
                    }
                }
            }

            results.isEmpty() -> {
                EmptyStateView(
                    icon = Icons.Outlined.Search,
                    title = "No matching documents",
                    subtitle = if (query.isBlank()) {
                        "Your vault has no documents yet."
                    } else {
                        "No local documents matched \"$query\". Try another keyword or date."
                    }
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(results, key = { it.document.id }) { match ->
                        val doc = match.document
                        val subtitle = if (match.matchReason.isNotBlank()) {
                            "${doc.categoryName} • ${match.matchReason}"
                        } else null
                        DocumentRowCard(
                            document = doc,
                            repository = repository,
                            onClick = { onDocumentClick(doc.id) },
                            onToggleFavorite = { onToggleFavorite(doc.id, doc.isFavorite) },
                            subtitleOverride = subtitle
                        )
                    }
                }
            }
        }
    }
}
