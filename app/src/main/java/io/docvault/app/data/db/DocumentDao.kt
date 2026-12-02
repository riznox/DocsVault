package io.docvault.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query(
        """
        SELECT d.id, d.title, d.originalFileName, d.categoryId, c.name AS categoryName,
               d.subcategoryId, s.name AS subcategoryName, d.documentType, d.mimeType,
               d.fileSizeBytes, d.encryptedFilePath, d.encryptedThumbPath, d.sha256Hash,
               d.textSimHash, d.ocrText, d.detectedDateEpochMs, d.isFavorite,
               d.createdAt, d.updatedAt
        FROM documents d
        INNER JOIN categories c ON c.id = d.categoryId
        LEFT JOIN subcategories s ON s.id = d.subcategoryId
        ORDER BY d.createdAt DESC
        """
    )
    fun observeAllDocuments(): Flow<List<DocumentWithCategory>>

    @Query(
        """
        SELECT d.id, d.title, d.originalFileName, d.categoryId, c.name AS categoryName,
               d.subcategoryId, s.name AS subcategoryName, d.documentType, d.mimeType,
               d.fileSizeBytes, d.encryptedFilePath, d.encryptedThumbPath, d.sha256Hash,
               d.textSimHash, d.ocrText, d.detectedDateEpochMs, d.isFavorite,
               d.createdAt, d.updatedAt
        FROM documents d
        INNER JOIN categories c ON c.id = d.categoryId
        LEFT JOIN subcategories s ON s.id = d.subcategoryId
        ORDER BY d.createdAt DESC
        """
    )
    suspend fun getAllDocumentsOnce(): List<DocumentWithCategory>

    @Query(
        """
        SELECT d.id, d.title, d.originalFileName, d.categoryId, c.name AS categoryName,
               d.subcategoryId, s.name AS subcategoryName, d.documentType, d.mimeType,
               d.fileSizeBytes, d.encryptedFilePath, d.encryptedThumbPath, d.sha256Hash,
               d.textSimHash, d.ocrText, d.detectedDateEpochMs, d.isFavorite,
               d.createdAt, d.updatedAt
        FROM documents d
        INNER JOIN categories c ON c.id = d.categoryId
        LEFT JOIN subcategories s ON s.id = d.subcategoryId
        WHERE d.id = :id
        LIMIT 1
        """
    )
    fun observeDocumentById(id: String): Flow<DocumentWithCategory?>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getDocumentEntityById(id: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE sha256Hash = :sha256 LIMIT 1")
    suspend fun findBySha256(sha256: String): DocumentEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM documents WHERE LOWER(title) = LOWER(:title))")
    suspend fun existsByTitle(title: String): Boolean

    @Query("SELECT id, title, textSimHash FROM documents WHERE textSimHash != 0")
    suspend fun getAllSimHashes(): List<DocumentSimHashTuple>

    @Query("SELECT COUNT(*) FROM documents")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT encryptedThumbPath FROM documents WHERE categoryId = :categoryId AND encryptedThumbPath IS NOT NULL ORDER BY createdAt DESC LIMIT 3")
    suspend fun getPreviewThumbsForCategory(categoryId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity)

    @Update
    suspend fun updateDocument(document: DocumentEntity)

    @Query("UPDATE documents SET title = :newTitle, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameDocument(id: String, newTitle: String, updatedAt: Long)

    @Query("UPDATE documents SET categoryId = :categoryId, subcategoryId = :subcategoryId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateCategory(id: String, categoryId: String, subcategoryId: String?, updatedAt: Long)

    @Query("UPDATE documents SET isFavorite = :isFavorite, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean, updatedAt: Long)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocumentById(id: String)

    @Query("DELETE FROM documents")
    suspend fun deleteAllDocuments()
}

data class DocumentSimHashTuple(
    val id: String,
    val title: String,
    val textSimHash: Long
)
