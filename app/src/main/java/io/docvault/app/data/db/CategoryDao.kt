package io.docvault.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Query(
        """
        SELECT c.id, c.name, c.iconKey, c.isSystem, c.sortOrder,
               COUNT(d.id) AS documentCount,
               MAX(d.updatedAt) AS lastUpdatedAt
        FROM categories c
        LEFT JOIN documents d ON d.categoryId = c.id
        GROUP BY c.id
        ORDER BY c.sortOrder ASC, c.name ASC
        """
    )
    fun observeCategoriesWithStats(): Flow<List<CategoryWithStats>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getCategoryById(id: String): CategoryEntity?

    @Query("SELECT * FROM subcategories WHERE categoryId = :categoryId ORDER BY isSystem DESC, name ASC")
    fun observeSubcategories(categoryId: String): Flow<List<SubcategoryEntity>>

    @Query("SELECT * FROM subcategories ORDER BY name ASC")
    fun observeAllSubcategories(): Flow<List<SubcategoryEntity>>

    @Query("SELECT * FROM subcategories WHERE categoryId = :categoryId AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findSubcategoryByName(categoryId: String, name: String): SubcategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSubcategories(subcategories: List<SubcategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubcategory(subcategory: SubcategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id AND isSystem = 0")
    suspend fun deleteCustomCategory(id: String)

    @Query("DELETE FROM subcategories WHERE id = :id AND isSystem = 0")
    suspend fun deleteCustomSubcategory(id: String)
}
