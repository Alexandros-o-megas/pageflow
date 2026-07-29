package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.BookEntity
import com.example.data.db.NoteEntity
import com.example.reader.PageContent
import com.example.ui.theme.ReaderThemeId
import com.example.ui.viewmodel.ReaderUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    state: ReaderUiState,
    onBackClick: () -> Unit,
    onPageChange: (Int) -> Unit,
    onThemeChange: (String) -> Unit,
    onOrientationChange: (String) -> Unit,
    onModeChange: (String) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onAddNote: (String) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit,
    onRequestPage: (suspend (Int) -> PageContent?)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    var showOverlay by remember { mutableStateOf(false) } // Default clean reading without overlay
    var showNotesSheet by remember { mutableStateOf(false) }
    var noteInputText by remember { mutableStateOf("") }

    if (state !is ReaderUiState.Success) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (state is ReaderUiState.Loading) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text("Carregando livro...", style = MaterialTheme.typography.bodyMedium)
                }
            } else if (state is ReaderUiState.Error) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(text = state.message, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onBackClick) {
                        Text("Voltar para Biblioteca")
                    }
                }
            }
        }
        return
    }

    val book = state.book
    val totalPages = state.totalPages
    val currentPage = state.currentPage
    val activeTheme = remember(book.preferredThemeId) { ReaderThemeId.fromId(book.preferredThemeId) }
    val isHorizontal = book.preferredMode == "HORIZONTAL"
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE || book.preferredOrientation == "LANDSCAPE"

    // Set screen orientation based on book preference
    DisposableEffect(book.preferredOrientation) {
        val activity = context as? Activity
        when (book.preferredOrientation) {
            "LANDSCAPE" -> activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            "PORTRAIT" -> activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else -> activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(activeTheme.backgroundColor)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { showOverlay = !showOverlay }
                )
            }
    ) {
        // Render theme background image if available
        if (activeTheme.bgResId != null) {
            Image(
                painter = painterResource(id = activeTheme.bgResId),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(activeTheme.backgroundColor.copy(alpha = 0.82f))
            )
        }

        // Main Reading Canvas - 100% full screen coverage
        if (isHorizontal) {
            // Horizontal Pager Mode
            val pagerState = rememberPagerState(
                initialPage = currentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0)),
                pageCount = { totalPages }
            )

            LaunchedEffect(currentPage) {
                if (pagerState.currentPage != currentPage && currentPage in 0 until totalPages) {
                    pagerState.scrollToPage(currentPage)
                }
            }

            LaunchedEffect(pagerState.currentPage) {
                if (pagerState.currentPage != currentPage) {
                    onPageChange(pagerState.currentPage)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { pageIdx ->
                ReaderPageContent(
                    pageIndex = pageIdx,
                    totalPages = totalPages,
                    state = state,
                    theme = activeTheme,
                    fontSizeSp = book.fontSizeSp,
                    isLandscape = isLandscape
                )
            }
        } else {
            // Vertical Continuous Scroll Mode - Fixed for ALL books (PDF, CBZ, Text)
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0)))

            LaunchedEffect(currentPage) {
                if (listState.firstVisibleItemIndex != currentPage && currentPage in 0 until totalPages) {
                    listState.scrollToItem(currentPage)
                }
            }

            LaunchedEffect(listState.firstVisibleItemIndex) {
                if (listState.firstVisibleItemIndex != currentPage) {
                    onPageChange(listState.firstVisibleItemIndex)
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
            ) {
                items(totalPages) { pageIdx ->
                    AsyncReaderPageItem(
                        pageIndex = pageIdx,
                        totalPages = totalPages,
                        state = state,
                        theme = activeTheme,
                        fontSizeSp = book.fontSizeSp,
                        isLandscape = isLandscape,
                        onRequestPage = onRequestPage
                    )
                }
            }
        }

        // Animated Top Control Bar
        AnimatedVisibility(
            visible = showOverlay,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = activeTheme.controlBarColor.copy(alpha = 0.95f),
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Voltar",
                                tint = activeTheme.textColor
                            )
                        }
                        Column {
                            Text(
                                text = book.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = activeTheme.textColor,
                                maxLines = 1
                            )
                            Text(
                                text = "${book.format} • Pág. ${currentPage + 1} de $totalPages",
                                style = MaterialTheme.typography.bodySmall,
                                color = activeTheme.secondaryTextColor
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Orientation Toggle Button
                        IconButton(
                            onClick = {
                                val nextOrientation = when (book.preferredOrientation) {
                                    "AUTO" -> "LANDSCAPE"
                                    "LANDSCAPE" -> "PORTRAIT"
                                    else -> "AUTO"
                                }
                                onOrientationChange(nextOrientation)
                            }
                        ) {
                            Icon(
                                imageVector = when (book.preferredOrientation) {
                                    "LANDSCAPE" -> Icons.Default.ScreenRotation
                                    "PORTRAIT" -> Icons.Default.StayCurrentPortrait
                                    else -> Icons.Outlined.ScreenRotation
                                },
                                contentDescription = "Rotação de Tela",
                                tint = if (book.preferredOrientation != "AUTO") activeTheme.accentColor else activeTheme.textColor
                            )
                        }

                        // Mode Toggle Button (Horizontal / Vertical)
                        IconButton(
                            onClick = {
                                val nextMode = if (isHorizontal) "VERTICAL" else "HORIZONTAL"
                                onModeChange(nextMode)
                            }
                        ) {
                            Icon(
                                imageVector = if (isHorizontal) Icons.Default.ViewCarousel else Icons.Default.ViewStream,
                                contentDescription = "Modo de Exibição",
                                tint = activeTheme.textColor
                            )
                        }
                    }
                }
            }
        }

        // Animated Bottom Control Bar (Clean simple page navigation)
        AnimatedVisibility(
            visible = showOverlay,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = activeTheme.controlBarColor.copy(alpha = 0.95f),
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = { if (currentPage > 0) onPageChange(currentPage - 1) },
                        enabled = currentPage > 0
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronLeft,
                            contentDescription = "Página Anterior",
                            tint = if (currentPage > 0) activeTheme.textColor else activeTheme.secondaryTextColor.copy(alpha = 0.4f)
                        )
                    }

                    Slider(
                        value = currentPage.toFloat(),
                        onValueChange = { onPageChange(it.roundToInt()) },
                        valueRange = 0f..(totalPages - 1).coerceAtLeast(1).toFloat(),
                        steps = (totalPages - 2).coerceAtLeast(0),
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = activeTheme.accentColor,
                            activeTrackColor = activeTheme.accentColor,
                            inactiveTrackColor = activeTheme.secondaryTextColor.copy(alpha = 0.3f)
                        )
                    )

                    IconButton(
                        onClick = { if (currentPage < totalPages - 1) onPageChange(currentPage + 1) },
                        enabled = currentPage < totalPages - 1
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Próxima Página",
                            tint = if (currentPage < totalPages - 1) activeTheme.textColor else activeTheme.secondaryTextColor.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }

        // Floating Action Button for Quick Notes
        SmallFloatingActionButton(
            onClick = { showNotesSheet = true },
            containerColor = activeTheme.accentColor,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = if (showOverlay) 72.dp else 24.dp, end = 20.dp)
                .navigationBarsPadding()
                .testTag("quick_note_fab")
        ) {
            BadgedBox(
                badge = {
                    if (state.notes.isNotEmpty()) {
                        Badge(containerColor = MaterialTheme.colorScheme.error) {
                            Text("${state.notes.size}")
                        }
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Outlined.EditNote,
                    contentDescription = "Anotações Rápidas"
                )
            }
        }
    }

    // Quick Notes Modal Bottom Sheet
    if (showNotesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotesSheet = false },
            containerColor = activeTheme.controlBarColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = "Anotações Rápidas (Pág. ${currentPage + 1})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = activeTheme.textColor
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = noteInputText,
                    onValueChange = { noteInputText = it },
                    placeholder = { Text("Escreva uma nota para esta página...", color = activeTheme.secondaryTextColor) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = activeTheme.textColor,
                        unfocusedTextColor = activeTheme.textColor,
                        focusedBorderColor = activeTheme.accentColor,
                        unfocusedBorderColor = activeTheme.secondaryTextColor.copy(alpha = 0.5f)
                    )
                )

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = {
                        if (noteInputText.isNotBlank()) {
                            onAddNote(noteInputText)
                            noteInputText = ""
                        }
                    },
                    modifier = Modifier.align(Alignment.End),
                    colors = ButtonDefaults.buttonColors(containerColor = activeTheme.accentColor)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salvar Nota")
                }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = activeTheme.secondaryTextColor.copy(alpha = 0.2f))
                Spacer(Modifier.height(12.dp))

                if (state.notes.isEmpty()) {
                    Text(
                        text = "Nenhuma anotação neste livro ainda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = activeTheme.secondaryTextColor,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                    ) {
                        items(state.notes, key = { it.id }) { note ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = activeTheme.backgroundColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPageChange(note.pageNumber - 1)
                                        showNotesSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = activeTheme.accentColor.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "Pág. ${note.pageNumber}",
                                                color = activeTheme.accentColor,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = note.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = activeTheme.textColor
                                        )
                                    }

                                    IconButton(onClick = { onDeleteNote(note) }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Excluir",
                                            tint = activeTheme.secondaryTextColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AsyncReaderPageItem(
    pageIndex: Int,
    totalPages: Int,
    state: ReaderUiState.Success,
    theme: ReaderThemeId,
    fontSizeSp: Int,
    isLandscape: Boolean,
    onRequestPage: (suspend (Int) -> PageContent?)?
) {
    val pageContent by produceState<PageContent?>(initialValue = null, pageIndex) {
        if (pageIndex == state.currentPage) {
            value = state.currentPageContent
        } else if (onRequestPage != null) {
            value = onRequestPage(pageIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = "— PÁGINA ${pageIndex + 1} DE $totalPages —",
            style = MaterialTheme.typography.labelMedium,
            color = theme.secondaryTextColor.copy(alpha = 0.6f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            textAlign = TextAlign.Center
        )

        when (val content = pageContent) {
            is PageContent.PdfPage -> {
                Image(
                    bitmap = content.bitmap.asImageBitmap(),
                    contentDescription = "Página ${pageIndex + 1}",
                    contentScale = if (isLandscape) ContentScale.FillWidth else ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            is PageContent.ImagePage -> {
                Image(
                    bitmap = content.bitmap.asImageBitmap(),
                    contentDescription = "Página ${pageIndex + 1}",
                    contentScale = if (isLandscape) ContentScale.FillWidth else ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            is PageContent.TextPage -> {
                Text(
                    text = content.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = (if (isLandscape) fontSizeSp + 2 else fontSizeSp).sp,
                        lineHeight = (if (isLandscape) (fontSizeSp + 2) * 1.55 else fontSizeSp * 1.55).sp,
                        fontFamily = theme.fontFamily,
                        letterSpacing = 0.2.sp
                    ),
                    color = theme.textColor,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            null -> {
                if (state.allTextPages.isNotEmpty() && pageIndex in state.allTextPages.indices) {
                    Text(
                        text = state.allTextPages[pageIndex],
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = (if (isLandscape) fontSizeSp + 2 else fontSizeSp).sp,
                            lineHeight = (if (isLandscape) (fontSizeSp + 2) * 1.55 else fontSizeSp * 1.55).sp,
                            fontFamily = theme.fontFamily,
                            letterSpacing = 0.2.sp
                        ),
                        color = theme.textColor,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = theme.accentColor, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = theme.secondaryTextColor.copy(alpha = 0.15f))
    }
}

@Composable
fun ReaderPageContent(
    pageIndex: Int,
    totalPages: Int,
    state: ReaderUiState.Success,
    theme: ReaderThemeId,
    fontSizeSp: Int,
    isLandscape: Boolean
) {
    val scrollState = rememberScrollState()

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        val content = if (pageIndex == state.currentPage) state.currentPageContent else null

        when (content) {
            is PageContent.PdfPage -> {
                if (isLandscape) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                    ) {
                        Image(
                            bitmap = content.bitmap.asImageBitmap(),
                            contentDescription = "Página ${pageIndex + 1}",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Image(
                        bitmap = content.bitmap.asImageBitmap(),
                        contentDescription = "Página ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            is PageContent.ImagePage -> {
                if (isLandscape) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                    ) {
                        Image(
                            bitmap = content.bitmap.asImageBitmap(),
                            contentDescription = "Página ${pageIndex + 1}",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Image(
                        bitmap = content.bitmap.asImageBitmap(),
                        contentDescription = "Página ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            is PageContent.TextPage -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (isLandscape) 28.dp else 16.dp, vertical = 12.dp)
                        .verticalScroll(scrollState)
                ) {
                    Text(
                        text = content.text,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = (if (isLandscape) fontSizeSp + 3 else fontSizeSp).sp,
                            lineHeight = (if (isLandscape) (fontSizeSp + 3) * 1.55 else fontSizeSp * 1.55).sp,
                            fontFamily = theme.fontFamily,
                            letterSpacing = 0.2.sp
                        ),
                        color = theme.textColor
                    )
                }
            }
            null -> {
                if (state.allTextPages.isNotEmpty() && pageIndex in state.allTextPages.indices) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (isLandscape) 28.dp else 16.dp, vertical = 12.dp)
                            .verticalScroll(scrollState)
                    ) {
                        Text(
                            text = state.allTextPages[pageIndex],
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = (if (isLandscape) fontSizeSp + 3 else fontSizeSp).sp,
                                lineHeight = (if (isLandscape) (fontSizeSp + 3) * 1.55 else fontSizeSp * 1.55).sp,
                                fontFamily = theme.fontFamily,
                                letterSpacing = 0.2.sp
                            ),
                            color = theme.textColor
                        )
                    }
                } else {
                    Text(
                        text = "Página ${pageIndex + 1} de $totalPages",
                        color = theme.secondaryTextColor
                    )
                }
            }
        }
    }
}

@Composable
fun TextStyleForTheme(theme: ReaderThemeId): androidx.compose.ui.text.TextStyle {
    return MaterialTheme.typography.bodyLarge.copy(
        fontFamily = theme.fontFamily
    )
}
