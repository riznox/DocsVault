package io.docvault.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.LruCache
import io.docvault.app.data.db.CategoryDao
import io.docvault.app.data.db.CategoryEntity
import io.docvault.app.data.db.CategoryWithStats
import io.docvault.app.data.db.DocumentDao
import io.docvault.app.data.db.DocumentEntity
import io.docvault.app.data.db.DocumentWithCategory
import io.docvault.app.data.db.SubcategoryEntity
import io.docvault.app.domain.ai.ClassificationResult
import io.docvault.app.domain.ai.DuplicateDetector
import io.docvault.app.domain.ai.OcrEngine
import io.docvault.app.domain.ai.SearchMatch
import io.docvault.app.domain.ai.SmartNamer
import io.docvault.app.domain.ai.SmartSearchEngine
import io.docvault.app.domain.ai.DocumentClassifier
import io.docvault.app.security.SafeLogger
import io.docvault.app.security.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

sealed class ProcessingStep {
    data object ReadingFile : ProcessingStep()
    data object RunningOcr : ProcessingStep()
    data object Classifying : ProcessingStep()
    data object EncryptingAndSaving : ProcessingStep()
}

data class DuplicateCandidate(
    val existingDocumentId: String,
    val existingTitle: String,
    val isExactMatch: Boolean
)

data class PreparedImport(
    val rawBytes: ByteArray,
    val originalFileName: String,
    val mimeType: String,
    val sha256Hash: String,
    val textSimHash: Long,
    val ocrText: String,
    val detectedDateEpochMs: Long?,
    val classification: ClassificationResult,
    val suggestedTitle: String,
    val duplicateCandidate: DuplicateCandidate?
)

class DocumentRepository(
    private val context: Context,
    private val documentDao: DocumentDao,
    private val categoryDao: CategoryDao,
    private val ocrEngine: OcrEngine
) {
    private val thumbCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L) / 8L).toInt().coerceIn(4096, 24576)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }
    fun observeAllDocuments(): Flow<List<DocumentWithCategory>> = documentDao.observeAllDocuments()

    fun observeDocumentById(id: String): Flow<DocumentWithCategory?> = documentDao.observeDocumentById(id)

    fun observeTotalCount(): Flow<Int> = documentDao.observeTotalCount()

    fun observeCategoriesWithStats(): Flow<List<CategoryWithStats>> = categoryDao.observeCategoriesWithStats()

    fun observeAllCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAllCategories()

    fun observeAllSubcategories(): Flow<List<SubcategoryEntity>> = categoryDao.observeAllSubcategories()

    fun observeSubcategories(categoryId: String): Flow<List<SubcategoryEntity>> =
        categoryDao.observeSubcategories(categoryId)

    suspend fun prepareImportFromUri(
        uri: Uri,
        onStep: suspend (ProcessingStep) -> Unit = {}
    ): PreparedImport = withContext(Dispatchers.IO) {
        onStep(ProcessingStep.ReadingFile)
        val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
        val originalName = queryDisplayName(uri) ?: "document"
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read selected file")

        prepareImportFromBytes(bytes, originalName, mimeType, onStep)
    }

    suspend fun prepareImportFromBytes(
        bytes: ByteArray,
        originalFileName: String,
        mimeType: String,
        onStep: suspend (ProcessingStep) -> Unit = {}
    ): PreparedImport = withContext(Dispatchers.IO) {
        onStep(ProcessingStep.ReadingFile)
        val sha256 = VaultCrypto.sha256Hex(bytes)
        val exactMatch = documentDao.findBySha256(sha256)

        onStep(ProcessingStep.RunningOcr)
        val ocrText = runCatching { ocrEngine.extractText(bytes, mimeType) }.getOrDefault("")

        onStep(ProcessingStep.Classifying)
        val simHash = DuplicateDetector.computeTextSimHash(ocrText)
        val nearMatch = if (exactMatch == null) {
            DuplicateDetector.findNearDuplicate(simHash, documentDao.getAllSimHashes())
        } else null

        val duplicate = when {
            exactMatch != null -> DuplicateCandidate(exactMatch.id, exactMatch.title, isExactMatch = true)
            nearMatch != null -> DuplicateCandidate(nearMatch.id, nearMatch.title, isExactMatch = false)
            else -> null
        }

        val classification = DocumentClassifier.classify(ocrText, originalFileName)
        val detectedDate = SmartNamer.extractDocumentDateEpochMs(ocrText)
        val suggestedTitle = SmartNamer.generateName(
            classification = classification,
            detectedDateEpochMs = detectedDate,
            mimeType = mimeType,
            originalFileName = originalFileName
        )

        PreparedImport(
            rawBytes = bytes,
            originalFileName = originalFileName,
            mimeType = mimeType,
            sha256Hash = sha256,
            textSimHash = simHash,
            ocrText = ocrText,
            detectedDateEpochMs = detectedDate,
            classification = classification,
            suggestedTitle = suggestedTitle,
            duplicateCandidate = duplicate
        )
    }

    suspend fun commitImport(
        prepared: PreparedImport,
        finalTitle: String = prepared.suggestedTitle,
        categoryId: String = prepared.classification.categoryId,
        subcategoryName: String = prepared.classification.subcategoryName,
        replaceDocumentId: String? = null
    ): DocumentEntity = withContext(Dispatchers.IO) {
        if (replaceDocumentId != null) {
            deleteDocument(replaceDocumentId)
        }

        val now = System.currentTimeMillis()
        val docId = UUID.randomUUID().toString()
        val vaultDir = File(context.filesDir, "vault").apply { mkdirs() }
        val thumbDir = File(context.filesDir, "thumbs").apply { mkdirs() }

        val encFile = File(vaultDir, "$docId.enc")
        VaultCrypto.encryptToFile(prepared.rawBytes, encFile)

        val thumbBytes = generateThumbnailBytes(prepared.rawBytes, prepared.mimeType)
        val encThumbPath = if (thumbBytes != null) {
            val thumbFile = File(thumbDir, "$docId.enc")
            VaultCrypto.encryptToFile(thumbBytes, thumbFile)
            thumbFile.absolutePath
        } else null

        val resolvedCategoryId = if (categoryDao.getCategoryById(categoryId) != null) categoryId else "others"
        val subcategoryId = resolveOrCreateSubcategory(resolvedCategoryId, subcategoryName, now)
        val uniqueTitle = resolveUniqueTitle(finalTitle.ifBlank { prepared.suggestedTitle })

        val entity = DocumentEntity(
            id = docId,
            title = uniqueTitle,
            originalFileName = prepared.originalFileName,
            categoryId = resolvedCategoryId,
            subcategoryId = subcategoryId,
            documentType = prepared.classification.documentType,
            mimeType = prepared.mimeType,
            fileSizeBytes = prepared.rawBytes.size.toLong(),
            encryptedFilePath = encFile.absolutePath,
            encryptedThumbPath = encThumbPath,
            sha256Hash = prepared.sha256Hash,
            textSimHash = prepared.textSimHash,
            ocrText = prepared.ocrText,
            detectedDateEpochMs = prepared.detectedDateEpochMs,
            isFavorite = false,
            createdAt = now,
            updatedAt = now
        )
        documentDao.insertDocument(entity)
        entity
    }

    private suspend fun resolveUniqueTitle(baseTitle: String): String {
        if (!documentDao.existsByTitle(baseTitle)) return baseTitle
        var index = 2
        while (index < 1000) {
            val candidate = SmartNamer.appendDuplicateSuffix(baseTitle, index)
            if (!documentDao.existsByTitle(candidate)) return candidate
            index++
        }
        return SmartNamer.appendDuplicateSuffix(baseTitle, (System.currentTimeMillis() % 10000).toInt())
    }

    private suspend fun resolveOrCreateSubcategory(
        categoryId: String,
        subcategoryName: String,
        now: Long
    ): String? {
        val clean = subcategoryName.trim()
        if (clean.isEmpty()) return null
        val existing = categoryDao.findSubcategoryByName(categoryId, clean)
        if (existing != null) return existing.id
        val newSub = SubcategoryEntity(
            id = "sub_${UUID.randomUUID()}",
            categoryId = categoryId,
            name = clean,
            isSystem = false,
            createdAt = now
        )
        categoryDao.insertSubcategory(newSub)
        return newSub.id
    }

    suspend fun renameDocument(id: String, newTitle: String) = withContext(Dispatchers.IO) {
        val trimmed = newTitle.trim()
        if (trimmed.isNotEmpty()) {
            documentDao.renameDocument(id, trimmed, System.currentTimeMillis())
        }
    }

    suspend fun updateDocumentCategory(
        id: String,
        categoryId: String,
        subcategoryId: String?
    ) = withContext(Dispatchers.IO) {
        documentDao.updateCategory(id, categoryId, subcategoryId, System.currentTimeMillis())
    }

    suspend fun toggleFavorite(id: String, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        documentDao.setFavorite(id, isFavorite, System.currentTimeMillis())
    }

    suspend fun deleteDocument(id: String) = withContext(Dispatchers.IO) {
        val entity = documentDao.getDocumentEntityById(id) ?: return@withContext
        VaultCrypto.secureWipeFile(File(entity.encryptedFilePath))
        entity.encryptedThumbPath?.let { path ->
            thumbCache.remove(path)
            VaultCrypto.secureWipeFile(File(path))
        }
        documentDao.deleteDocumentById(id)
    }

    suspend fun createCustomCategory(name: String, iconKey: String = "folder"): CategoryEntity =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val entity = CategoryEntity(
                id = "cat_${UUID.randomUUID()}",
                name = name.trim(),
                iconKey = iconKey,
                isSystem = false,
                sortOrder = 100,
                createdAt = now,
                updatedAt = now
            )
            categoryDao.insertCategory(entity)
            entity
        }

    suspend fun createCustomSubcategory(categoryId: String, name: String): SubcategoryEntity =
        withContext(Dispatchers.IO) {
            val entity = SubcategoryEntity(
                id = "sub_${UUID.randomUUID()}",
                categoryId = categoryId,
                name = name.trim(),
                isSystem = false,
                createdAt = System.currentTimeMillis()
            )
            categoryDao.insertSubcategory(entity)
            entity
        }

    suspend fun deleteCustomCategory(categoryId: String) = withContext(Dispatchers.IO) {
        categoryDao.deleteCustomCategory(categoryId)
    }

    suspend fun searchDocuments(query: String): List<SearchMatch> = withContext(Dispatchers.IO) {
        val docs = documentDao.getAllDocumentsOnce()
        SmartSearchEngine.search(query, docs)
    }

    suspend fun decryptDocumentBytes(encryptedPath: String): ByteArray = withContext(Dispatchers.IO) {
        VaultCrypto.decryptFromFile(File(encryptedPath))
    }

    suspend fun decryptThumbnailBitmap(encryptedThumbPath: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (encryptedThumbPath == null) return@withContext null
        thumbCache.get(encryptedThumbPath)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }
        val file = File(encryptedThumbPath)
        if (!file.exists()) return@withContext null
        runCatching {
            val bytes = VaultCrypto.decryptFromFile(file)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
                thumbCache.put(encryptedThumbPath, bmp)
            }
        }.getOrNull()
    }

    /**
     * Writes a temporary decrypted copy into secure_tmp/ for Android FileProvider sharing or printing.
     */
    suspend fun prepareTempFileForShareOrPrint(doc: DocumentWithCategory): File = withContext(Dispatchers.IO) {
        VaultCrypto.cleanSecureTempDir(context)
        val safeName = doc.title.replace(Regex("""[^A-Za-z0-9._-]"""), "_")
        val tempFile = File(VaultCrypto.secureTempDir(context), safeName)
        val plainBytes = VaultCrypto.decryptFromFile(File(doc.encryptedFilePath))
        tempFile.writeBytes(plainBytes)
        tempFile
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    private fun generateThumbnailBytes(rawBytes: ByteArray, mimeType: String): ByteArray? {
        return try {
            val bitmap: Bitmap? = if (mimeType.equals("application/pdf", ignoreCase = true)) {
                renderPdfFirstPageThumb(rawBytes)
            } else {
                decodeThumbBitmap(rawBytes, 480)
            }
            if (bitmap == null) return null
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
            bitmap.recycle()
            out.toByteArray()
        } catch (e: Exception) {
            SafeLogger.w("Repo", "Thumbnail generation skipped: ${e.javaClass.simpleName}")
            null
        }
    }

    private fun decodeThumbBitmap(bytes: ByteArray, maxSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSize) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun renderPdfFirstPageThumb(pdfBytes: ByteArray): Bitmap? {
        val tmp = File(VaultCrypto.secureTempDir(context), "${UUID.randomUUID()}_thumb.pdf")
        return try {
            tmp.writeBytes(pdfBytes)
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) return null
                    renderer.openPage(0).use { page ->
                        val width = 480
                        val height = ((page.height.toFloat() / page.width.coerceAtLeast(1)) * width)
                            .toInt().coerceIn(200, 720)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        } finally {
            VaultCrypto.secureWipeFile(tmp)
        }
    }
}
