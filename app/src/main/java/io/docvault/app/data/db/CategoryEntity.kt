package io.docvault.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconKey: String,
    val isSystem: Boolean,
    val sortOrder: Int,
    val createdAt: Long,
    val updatedAt: Long
)
