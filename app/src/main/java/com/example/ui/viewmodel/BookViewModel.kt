package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.db.BookEntity
import com.example.data.db.NoteEntity
import com.example.data.repository.BookRepository
import com.example.reader.BookReaderEngine
import com.example.reader.PageContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class ReaderUiState {
    object Idle : ReaderUiState()
    object Loading : ReaderUiState()
    data class Success(
        val book: BookEntity,
        val totalPages: Int,
        val currentPage: Int,
        val currentPageContent: PageContent?,
        val allTextPages: List<String> = emptyList(),
        val notes: List<NoteEntity> = emptyList()
    ) : ReaderUiState()
    data class Error(val message: String) : ReaderUiState()
}

class BookViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = BookRepository(application, database.bookDao(), database.noteDao())
    private var readerEngine: BookReaderEngine? = null

    val books: StateFlow<List<BookEntity>> = repository.allBooks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _selectedBookId = MutableStateFlow<Long?>(null)
    val selectedBookId: StateFlow<Long?> = _selectedBookId.asStateFlow()

    private val _readerUiState = MutableStateFlow<ReaderUiState>(ReaderUiState.Idle)
    val readerUiState: StateFlow<ReaderUiState> = _readerUiState.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedSampleBooksIfEmpty()
        }
    }

    fun openBook(bookId: Long) {
        _selectedBookId.value = bookId
        viewModelScope.launch {
            _readerUiState.value = ReaderUiState.Loading
            val book = repository.getBookById(bookId)
            if (book == null) {
                _readerUiState.value = ReaderUiState.Error("Livro não encontrado.")
                return@launch
            }

            withContext(Dispatchers.IO) {
                readerEngine?.close()
                val engine = BookReaderEngine(getApplication())
                readerEngine = engine

                val totalPages = engine.openBook(book.filePath, book.format)
                val safeTotal = if (totalPages > 0) totalPages else 1
                val currentPage = book.currentPage.coerceIn(0, safeTotal - 1)

                val content = engine.renderPage(currentPage)
                val allTexts = engine.getTextPages()

                repository.updateReadingProgress(book.id, currentPage, safeTotal)

                // Observe notes for this book
                repository.getNotesForBook(book.id).collectLatest { notesList ->
                    _readerUiState.value = ReaderUiState.Success(
                        book = book.copy(currentPage = currentPage, totalPages = safeTotal),
                        totalPages = safeTotal,
                        currentPage = currentPage,
                        currentPageContent = content,
                        allTextPages = allTexts,
                        notes = notesList
                    )
                }
            }
        }
    }

    fun closeReader() {
        viewModelScope.launch {
            val currentState = _readerUiState.value
            if (currentState is ReaderUiState.Success) {
                repository.updateReadingProgress(
                    currentState.book.id,
                    currentState.currentPage,
                    currentState.totalPages
                )
            }
            readerEngine?.close()
            readerEngine = null
            _selectedBookId.value = null
            _readerUiState.value = ReaderUiState.Idle
        }
    }

    fun goToPage(page: Int) {
        val currentState = _readerUiState.value
        if (currentState !is ReaderUiState.Success) return

        val targetPage = page.coerceIn(0, currentState.totalPages - 1)
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                readerEngine?.renderPage(targetPage)
            }

            val updatedBook = currentState.book.copy(currentPage = targetPage)
            _readerUiState.value = currentState.copy(
                book = updatedBook,
                currentPage = targetPage,
                currentPageContent = content
            )

            // Save progress instantly to Room DB!
            repository.updateReadingProgress(updatedBook.id, targetPage, currentState.totalPages)
        }
    }

    fun nextPage() {
        val currentState = _readerUiState.value
        if (currentState is ReaderUiState.Success) {
            if (currentState.currentPage < currentState.totalPages - 1) {
                goToPage(currentState.currentPage + 1)
            }
        }
    }

    fun previousPage() {
        val currentState = _readerUiState.value
        if (currentState is ReaderUiState.Success) {
            if (currentState.currentPage > 0) {
                goToPage(currentState.currentPage - 1)
            }
        }
    }

    fun changeTheme(themeId: String) {
        val currentState = _readerUiState.value
        if (currentState is ReaderUiState.Success) {
            updateThemeForBook(currentState.book.id, themeId)
        }
    }

    suspend fun renderPageForIndex(pageIndex: Int): PageContent? {
        return withContext(Dispatchers.IO) {
            readerEngine?.renderPage(pageIndex)
        }
    }

    fun updateGlobalTheme(themeId: String) {
        viewModelScope.launch {
            books.value.forEach { book ->
                repository.updateBookTheme(book.id, themeId)
            }
            val currentState = _readerUiState.value
            if (currentState is ReaderUiState.Success) {
                _readerUiState.value = currentState.copy(
                    book = currentState.book.copy(preferredThemeId = themeId)
                )
            }
        }
    }

    fun updateThemeForBook(bookId: Long, themeId: String) {
        viewModelScope.launch {
            repository.updateBookTheme(bookId, themeId)
            val currentState = _readerUiState.value
            if (currentState is ReaderUiState.Success && currentState.book.id == bookId) {
                _readerUiState.value = currentState.copy(
                    book = currentState.book.copy(preferredThemeId = themeId)
                )
            }
        }
    }

    fun changeOrientation(orientation: String) {
        val currentState = _readerUiState.value
        if (currentState is ReaderUiState.Success) {
            viewModelScope.launch {
                repository.updateBookOrientation(currentState.book.id, orientation)
                _readerUiState.value = currentState.copy(
                    book = currentState.book.copy(preferredOrientation = orientation)
                )
            }
        }
    }

    fun changeLayoutMode(mode: String) {
        val currentState = _readerUiState.value
        if (currentState is ReaderUiState.Success) {
            viewModelScope.launch {
                repository.updateBookMode(currentState.book.id, mode)
                _readerUiState.value = currentState.copy(
                    book = currentState.book.copy(preferredMode = mode)
                )
            }
        }
    }

    fun changeFontSize(delta: Int) {
        val currentState = _readerUiState.value
        if (currentState is ReaderUiState.Success) {
            val newSize = (currentState.book.fontSizeSp + delta).coerceIn(12, 36)
            viewModelScope.launch {
                repository.updateFontSize(currentState.book.id, newSize)
                _readerUiState.value = currentState.copy(
                    book = currentState.book.copy(fontSizeSp = newSize)
                )
            }
        }
    }

    fun addQuickNote(content: String, colorHex: String = "#FFEB3B") {
        val currentState = _readerUiState.value
        if (currentState is ReaderUiState.Success && content.isNotBlank()) {
            viewModelScope.launch {
                repository.insertNote(
                    bookId = currentState.book.id,
                    pageNumber = currentState.currentPage + 1,
                    content = content,
                    colorHex = colorHex
                )
            }
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.deleteNote(note)
        }
    }

    fun importBook(uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            val importedBook = repository.importBookFromUri(uri)
            _isImporting.value = false
            if (importedBook != null) {
                openBook(importedBook.id)
            }
        }
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch {
            repository.deleteBook(book)
        }
    }

    override fun onCleared() {
        super.onCleared()
        readerEngine?.close()
    }
}
