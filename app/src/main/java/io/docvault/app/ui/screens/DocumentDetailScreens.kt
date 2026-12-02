package io.docvault.app.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.docvault.app.data.db.CategoryEntity
import io.docvault.app.data.db.DocumentWithCategory
import io.docvault.app.data.db.SubcategoryEntity
import io.docvault.app.data.repository.DocumentRepository
import io.docvault.app.security.VaultCrypto
import io.docvault.app.ui.components.EncryptedThumbnail
import io.docvault.app.ui.components.VaultCard
import io.docvault.app.ui.components.formatFileSize
import io.docvault.app.ui.components.formatShortDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentPreviewScreen(
    document: DocumentWithCategory?,
    repository: DocumentRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val pagesState by produceState<List<Bitmap>?>(initialValue = null, document?.id) {
        if (document == null) {
            value = emptyList()
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = repository.decryptDocumentBytes(document.encryptedFilePath)
                if (document.mimeType.equals("application/pdf", ignoreCase = true)) {
                    renderPdfPages(context, bytes)
                } else {
                    listOfNotNull(decodeSampledPreviewBitmap(bytes, maxDimension = 2048))
                }
            }.getOrDefault(emptyList())
        }
    }

    DisposableEffect(pagesState) {
        val snapshot = pagesState
        onDispose {
            snapshot?.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(document?.title ?: "Preview", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            val pages = pagesState
            when {
                pages == null -> CircularProgressIndicator()
                pages.isEmpty() -> Text(
                    text = "Unable to render preview",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                pages.size == 1 -> {
                    var scale by remember { mutableFloatStateOf(1f) }
                    Image(
                        bitmap = pages.first().asImageBitmap(),
                        contentDescription = document?.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, _, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 4f)
                                }
                            }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(pages) { index, bmp ->
                            VaultCard(modifier = Modifier.fillMaxWidth()) {
                                Column {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Page ${index + 1}",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = "Page ${index + 1} of ${pages.size}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun decodeSampledPreviewBitmap(bytes: ByteArray, maxDimension: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sampleSize = 1
    val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
    while (maxSide / sampleSize > maxDimension) {
        sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}

private fun renderPdfPages(context: Context, pdfBytes: ByteArray): List<Bitmap> {
    val tempPdf = File(VaultCrypto.secureTempDir(context), "${UUID.randomUUID()}_view.pdf")
    return try {
        tempPdf.writeBytes(pdfBytes)
        val result = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = minOf(renderer.pageCount, 12)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val width = 1000
                        val height = ((page.height.toFloat() / page.width.coerceAtLeast(1)) * width)
                            .toInt().coerceIn(400, 1600)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        result += bmp
                    }
                }
            }
        }
        result
    } finally {
        VaultCrypto.secureWipeFile(tempPdf)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailsScreen(
    document: DocumentWithCategory?,
    categories: List<CategoryEntity>,
    subcategories: List<SubcategoryEntity>,
    repository: DocumentRepository,
    onBack: () -> Unit,
    onOpenPreview: (String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onRename: (String, String) -> Unit,
    onUpdateCategory: (String, String, String?) -> Unit,
    onExportToUri: suspend (String, android.net.Uri) -> Unit,
    onDelete: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showRenameDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(document?.mimeType ?: "*/*")
    ) { uri ->
        if (uri != null && document != null) {
            scope.launch {
                runCatching { onExportToUri(document.id, uri) }
                    .onSuccess { snackbarHostState.showSnackbar("Document exported") }
                    .onFailure { snackbarHostState.showSnackbar("Export failed") }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Document Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (document != null) {
                        IconButton(onClick = { onToggleFavorite(document.id, document.isFavorite) }) {
                            Icon(
                                imageVector = if (document.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (document.isFavorite) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (document == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Document not found")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Preview Card
            VaultCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onOpenPreview(document.id) }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EncryptedThumbnail(
                        encryptedThumbPath = document.encryptedThumbPath,
                        mimeType = document.mimeType,
                        repository = repository,
                        modifier = Modifier.fillMaxSize()
                    )
                    OutlinedButton(
                        onClick = { onOpenPreview(document.id) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        Icon(Icons.Outlined.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Preview")
                    }
                }
            }

            // Title & Metadata
            VaultCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = document.title, style = MaterialTheme.typography.headlineSmall)
                    Spacer(modifier = Modifier.height(12.dp))
                    MetadataRow("Category", document.categoryName)
                    MetadataRow("Subcategory", document.subcategoryName ?: "None")
                    MetadataRow("Document Type", document.documentType)
                    MetadataRow("Date Added", formatShortDate(document.createdAt))
                    MetadataRow("Format", document.mimeType.substringAfterLast('/').uppercase())
                    MetadataRow("File Size", formatFileSize(document.fileSizeBytes))
                }
            }

            // Primary Actions
            VaultCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(8.dp)) {
                    ActionItem(Icons.Outlined.Edit, "Rename") { showRenameDialog = true }
                    HorizontalDivider()
                    ActionItem(Icons.Outlined.Category, "Change Category") { showCategoryDialog = true }
                    HorizontalDivider()
                    ActionItem(Icons.Outlined.Share, "Share Securely") {
                        scope.launch {
                            runCatching {
                                val tempFile = repository.prepareTempFileForShareOrPrint(document)
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    tempFile
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = document.mimeType
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Document"))
                            }.onFailure {
                                snackbarHostState.showSnackbar("Unable to share document")
                            }
                        }
                    }
                    HorizontalDivider()
                    ActionItem(Icons.Outlined.Download, "Export Copy") {
                        exportLauncher.launch(document.title)
                    }
                    HorizontalDivider()
                    ActionItem(Icons.Outlined.Print, "Print") {
                        scope.launch {
                            runCatching {
                                val tempFile = repository.prepareTempFileForShareOrPrint(document)
                                printFile(context, document.title, tempFile)
                            }.onFailure {
                                snackbarHostState.showSnackbar("Printing unavailable")
                            }
                        }
                    }
                }
            }

            // Delete
            OutlinedButton(
                onClick = { showDeleteDialog = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Delete Document")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showRenameDialog && document != null) {
        var newName by remember { mutableStateOf(document.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Document") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRename(document.id, newName)
                        showRenameDialog = false
                    },
                    enabled = newName.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCategoryDialog && document != null) {
        var selectedCatId by remember { mutableStateOf(document.categoryId) }
        var selectedSubId by remember { mutableStateOf(document.subcategoryId) }
        var catExpanded by remember { mutableStateOf(false) }
        var subExpanded by remember { mutableStateOf(false) }

        val currentCat = categories.find { it.id == selectedCatId }
        val matchingSubs = subcategories.filter { it.categoryId == selectedCatId }
        val currentSub = matchingSubs.find { it.id == selectedSubId }

        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text("Change Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = catExpanded,
                        onExpandedChange = { catExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = currentCat?.name ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = catExpanded,
                            onDismissRequest = { catExpanded = false }
                        ) {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = {
                                        selectedCatId = cat.id
                                        selectedSubId = subcategories.firstOrNull { it.categoryId == cat.id }?.id
                                        catExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (matchingSubs.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = subExpanded,
                            onExpandedChange = { subExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = currentSub?.name ?: "None",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Subcategory") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = subExpanded,
                                onDismissRequest = { subExpanded = false }
                            ) {
                                matchingSubs.forEach { sub ->
                                    DropdownMenuItem(
                                        text = { Text(sub.name) },
                                        onClick = {
                                            selectedSubId = sub.id
                                            subExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateCategory(document.id, selectedCatId, selectedSubId)
                    showCategoryDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteDialog && document != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Document?") },
            text = {
                Text("\"${document.title}\" will be permanently wiped from your device. This action cannot be undone unless you have a backup.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(document.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

private fun printFile(context: Context, jobName: String, file: File) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
    val adapter = object : PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder(jobName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            try {
                FileInputStream(file).use { input ->
                    FileOutputStream(destination.fileDescriptor).use { output ->
                        input.copyTo(output)
                    }
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            }
        }
    }
    printManager.print(jobName, adapter, null)
}
