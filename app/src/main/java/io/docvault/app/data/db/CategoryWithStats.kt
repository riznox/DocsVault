package io.docvault.app.data.db

data class CategoryWithStats(
    val id: String,
    val name: String,
    val iconKey: String,
    val isSystem: Boolean,
    val sortOrder: Int,
    val documentCount: Int,
    val lastUpdatedAt: Long?
)

data class DocumentWithCategory(
    val id: String,
    val title: String,
    val originalFileName: String,
    val categoryId: String,
    val categoryName: String,
    val subcategoryId: String?,
    val subcategoryName: String?,
    val documentType: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val encryptedFilePath: String,
    val encryptedThumbPath: String?,
    val sha256Hash: String,
    val textSimHash: Long,
    val ocrText: String,
    val detectedDateEpochMs: Long?,
    val isFavorite: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)
