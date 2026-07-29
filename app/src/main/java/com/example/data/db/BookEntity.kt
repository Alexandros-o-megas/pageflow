package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val author: String,
    val filePath: String,
    val format: String, // "PDF", "EPUB", "TXT", "MD", "CBZ"
    val coverColorHex: String = "#3F51B5",
    val totalPages: Int = 1,
    val currentPage: Int = 0,
    val scrollOffset: Int = 0,
    val progressPercent: Float = 0f,
    val lastReadTimestamp: Long = System.currentTimeMillis(),
    val preferredThemeId: String = "SEPIA", // "LIGHT", "DARK", "SEPIA", "FLOWERS", "HACKER", "NORD"
    val preferredOrientation: String = "AUTO", // "AUTO", "PORTRAIT", "LANDSCAPE"
    val preferredMode: String = "HORIZONTAL", // "HORIZONTAL", "VERTICAL"
    val fontSizeSp: Int = 18
)
