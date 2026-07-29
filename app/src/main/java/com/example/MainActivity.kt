package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.BookViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: BookViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val books by viewModel.books.collectAsState()
                    val selectedBookId by viewModel.selectedBookId.collectAsState()
                    val readerUiState by viewModel.readerUiState.collectAsState()
                    val isImporting by viewModel.isImporting.collectAsState()

                    if (selectedBookId == null) {
                        LibraryScreen(
                            books = books,
                            isImporting = isImporting,
                            onBookClick = { id -> viewModel.openBook(id) },
                            onImportClick = { uri -> viewModel.importBook(uri) },
                            onDeleteBook = { book -> viewModel.deleteBook(book) },
                            onGlobalThemeChange = { themeId -> viewModel.updateGlobalTheme(themeId) }
                        )
                    } else {
                        ReaderScreen(
                            state = readerUiState,
                            onBackClick = { viewModel.closeReader() },
                            onPageChange = { page -> viewModel.goToPage(page) },
                            onThemeChange = { themeId -> viewModel.changeTheme(themeId) },
                            onOrientationChange = { orientation -> viewModel.changeOrientation(orientation) },
                            onModeChange = { mode -> viewModel.changeLayoutMode(mode) },
                            onFontSizeChange = { delta -> viewModel.changeFontSize(delta) },
                            onAddNote = { noteText -> viewModel.addQuickNote(noteText) },
                            onDeleteNote = { note -> viewModel.deleteNote(note) },
                            onRequestPage = { pageIdx -> viewModel.renderPageForIndex(pageIdx) }
                        )
                    }
                }
            }
        }
    }
}
