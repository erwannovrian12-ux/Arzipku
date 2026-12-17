package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean,
    val sortOrder: Int,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val showTimeline: Boolean = false,
    val parentCategoryId: String? = null
)
