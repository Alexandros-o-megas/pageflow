package com.example.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY lastReadTimestamp DESC")
    fun getAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getBookById(id: Long): BookEntity?

    @Query("SELECT * FROM books WHERE id = :id")
    fun observeBookById(id: Long): Flow<BookEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Update
    suspend fun updateBook(book: BookEntity)

    @Query("UPDATE books SET currentPage = :page, progressPercent = :progress, lastReadTimestamp = :timestamp WHERE id = :id")
    suspend fun updateReadingProgress(id: Long, page: Int, progress: Float, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE books SET preferredThemeId = :themeId WHERE id = :id")
    suspend fun updateBookTheme(id: Long, themeId: String)

    @Query("UPDATE books SET preferredOrientation = :orientation WHERE id = :id")
    suspend fun updateBookOrientation(id: Long, orientation: String)

    @Query("UPDATE books SET preferredMode = :mode WHERE id = :id")
    suspend fun updateBookMode(id: Long, mode: String)

    @Query("UPDATE books SET fontSizeSp = :sizeSp WHERE id = :id")
    suspend fun updateFontSize(id: Long, sizeSp: Int)

    @Delete
    suspend fun deleteBook(book: BookEntity)
}
