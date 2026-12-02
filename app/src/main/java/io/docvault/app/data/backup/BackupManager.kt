package io.docvault.app.data.backup

import android.content.Context
import android.net.Uri
import io.docvault.app.data.db.CategoryDao
import io.docvault.app.data.db.CategoryEntity
import io.docvault.app.data.db.DocumentDao
import io.docvault.app.data.db.DocumentEntity
import io.docvault.app.data.db.SubcategoryEntity
import io.docvault.app.security.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupExportResult(
    val documentCount: Int,
    val totalBytes: Long
)

data class BackupRestoreResult(
    val importedCount: Int,
    val skippedDuplicates: Int
)

class BackupManager(
    private val context: Context,
    private val documentDao: DocumentDao,
    private val categoryDao: CategoryDao
) {
    /**
     * Exports either all documents (when selectedIds is null) or selected documents
     * into a passphrase-encrypted .docvault archive at the user-chosen SAF destination.
     */
    suspend fun createEncryptedBackup(
        destinationUri: Uri,
        passphrase: CharArray,
        selectedIds: Set<String>? = null
    ): BackupExportResult = withContext(Dispatchers.IO) {
        require(passphrase.size >= 6) { "Passphrase must be at least 6 characters" }

        val allDocs = documentDao.getAllDocumentsOnce()
        val docsToExport = if (selectedIds == null) allDocs else allDocs.filter { it.id in selectedIds }
        val categories = categoryDao.getAllCategories().filter { !it.isSystem }

        val zipBuffer = ByteArrayOutputStream()
        ZipOutputStream(zipBuffer).use { zos ->
            val manifest = JSONObject()
            manifest.put("version", 1)
            manifest.put("exportedAt", System.currentTimeMillis())

            val catArray = JSONArray()
            for (cat in categories) {
                catArray.put(JSONObject().apply {
                    put("id", cat.id)
                    put("name", cat.name)
                    put("iconKey", cat.iconKey)
                    put("sortOrder", cat.sortOrder)
                })
            }
            manifest.put("customCategories", catArray)

            val docArray = JSONArray()
            for (doc in docsToExport) {
                val encFile = File(doc.encryptedFilePath)
                if (!encFile.exists()) continue
                val plainBytes = VaultCrypto.decryptFromFile(encFile)

                docArray.put(JSONObject().apply {
                    put("id", doc.id)
                    put("title", doc.title)
                    put("originalFileName", doc.originalFileName)
                    put("categoryId", doc.categoryId)
                    put("subcategoryName", doc.subcategoryName ?: "")
                    put("documentType", doc.documentType)
                    put("mimeType", doc.mimeType)
                    put("fileSizeBytes", doc.fileSizeBytes)
                    put("sha256Hash", doc.sha256Hash)
                    put("textSimHash", doc.textSimHash)
                    put("ocrText", doc.ocrText)
                    if (doc.detectedDateEpochMs != null) put("detectedDateEpochMs", doc.detectedDateEpochMs)
                    put("isFavorite", doc.isFavorite)
                    put("createdAt", doc.createdAt)
                    put("updatedAt", doc.updatedAt)
                })

                zos.putNextEntry(ZipEntry("files/${doc.id}"))
                zos.write(plainBytes)
                zos.closeEntry()
            }
            manifest.put("documents", docArray)

            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        val plainArchive = zipBuffer.toByteArray()
        context.contentResolver.openOutputStream(destinationUri)?.use { out ->
            VaultCrypto.encryptWithPassphrase(plainArchive, passphrase, out)
        } ?: error("Unable to open backup destination")

        BackupExportResult(
            documentCount = docsToExport.size,
            totalBytes = plainArchive.size.toLong()
        )
    }

    /**
     * Restores documents from a passphrase-encrypted .docvault archive.
     * Re-encrypts each document with the local device's Android Keystore master key.
     */
    suspend fun restoreEncryptedBackup(
        sourceUri: Uri,
        passphrase: CharArray
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        val plainArchive = context.contentResolver.openInputStream(sourceUri)?.use { input ->
            VaultCrypto.decryptWithPassphrase(input, passphrase)
        } ?: error("Unable to open backup file")

        var manifestJson: JSONObject? = null
        val filePayloads = mutableMapOf<String, ByteArray>()

        ZipInputStream(ByteArrayInputStream(plainArchive)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val bytes = zis.readBytes()
                    if (entry.name == "manifest.json") {
                        manifestJson = JSONObject(bytes.toString(Charsets.UTF_8))
                    } else if (entry.name.startsWith("files/")) {
                        val docId = entry.name.removePrefix("files/")
                        filePayloads[docId] = bytes
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val manifest = manifestJson ?: error("Backup manifest missing")
        val now = System.currentTimeMillis()

        // Restore custom categories if present
        val customCats = manifest.optJSONArray("customCategories")
        if (customCats != null) {
            for (i in 0 until customCats.length()) {
                val obj = customCats.getJSONObject(i)
                val catId = obj.getString("id")
                if (categoryDao.getCategoryById(catId) == null) {
                    categoryDao.insertCategory(
                        CategoryEntity(
                            id = catId,
                            name = obj.getString("name"),
                            iconKey = obj.optString("iconKey", "folder"),
                            isSystem = false,
                            sortOrder = obj.optInt("sortOrder", 50),
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
            }
        }

        val docs = manifest.optJSONArray("documents") ?: JSONArray()
        var imported = 0
        var skipped = 0
        val vaultDir = File(context.filesDir, "vault").apply { mkdirs() }

        for (i in 0 until docs.length()) {
            val obj = docs.getJSONObject(i)
            val oldId = obj.getString("id")
            val payload = filePayloads[oldId] ?: continue
            val sha256 = obj.optString("sha256Hash").ifBlank { VaultCrypto.sha256Hex(payload) }

            if (documentDao.findBySha256(sha256) != null) {
                skipped++
                continue
            }

            val newId = UUID.randomUUID().toString()
            val encFile = File(vaultDir, "$newId.enc")
            VaultCrypto.encryptToFile(payload, encFile)

            val categoryId = obj.optString("categoryId", "others").let { id ->
                if (categoryDao.getCategoryById(id) != null) id else "others"
            }
            val subName = obj.optString("subcategoryName").takeIf { it.isNotBlank() }
            val subcategoryId = if (subName != null) {
                val existingSub = categoryDao.findSubcategoryByName(categoryId, subName)
                if (existingSub != null) {
                    existingSub.id
                } else {
                    val newSub = SubcategoryEntity(
                        id = "sub_${UUID.randomUUID()}",
                        categoryId = categoryId,
                        name = subName,
                        isSystem = false,
                        createdAt = now
                    )
                    categoryDao.insertSubcategory(newSub)
                    newSub.id
                }
            } else null

            val detectedDate = if (obj.has("detectedDateEpochMs")) obj.getLong("detectedDateEpochMs") else null

            documentDao.insertDocument(
                DocumentEntity(
                    id = newId,
                    title = obj.getString("title"),
                    originalFileName = obj.optString("originalFileName", obj.getString("title")),
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    documentType = obj.optString("documentType", "Document"),
                    mimeType = obj.optString("mimeType", "application/octet-stream"),
                    fileSizeBytes = payload.size.toLong(),
                    encryptedFilePath = encFile.absolutePath,
                    encryptedThumbPath = null,
                    sha256Hash = sha256,
                    textSimHash = obj.optLong("textSimHash", 0L),
                    ocrText = obj.optString("ocrText", ""),
                    detectedDateEpochMs = detectedDate,
                    isFavorite = obj.optBoolean("isFavorite", false),
                    createdAt = obj.optLong("createdAt", now),
                    updatedAt = obj.optLong("updatedAt", now)
                )
            )
            imported++
        }

        BackupRestoreResult(importedCount = imported, skippedDuplicates = skipped)
    }

    /**
     * Exports a single decrypted document to a user-chosen SAF destination.
     */
    suspend fun exportSingleDocument(documentId: String, destinationUri: Uri) = withContext(Dispatchers.IO) {
        val doc = documentDao.getDocumentEntityById(documentId) ?: error("Document not found")
        val plainBytes = VaultCrypto.decryptFromFile(File(doc.encryptedFilePath))
        context.contentResolver.openOutputStream(destinationUri)?.use { out ->
            out.write(plainBytes)
            out.flush()
        } ?: error("Unable to open export destination")
    }
}
