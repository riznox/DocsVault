package io.docvault.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = SubcategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["subcategoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("categoryId"),
        Index("subcategoryId"),
        Index("sha256Hash"),
        Index("isFavorite"),
        Index("createdAt"),
        Index("updatedAt"),
        Index("title")
    ]
)
data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val originalFileName: String,
    val categoryId: String,
    val subcategoryId: String?,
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
