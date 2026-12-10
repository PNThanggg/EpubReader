package com.dev.epubr_eader.ui.screen.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dev.epubr_eader.R
import com.dev.epubr_eader.data.book.BookEntity
import com.dev.epubr_eader.ui.component.PreviewData
import com.dev.epubr_eader.ui.component.ink.FormationArray
import com.dev.epubr_eader.ui.component.ink.InkPageHeader
import com.dev.epubr_eader.ui.component.ink.InkSnackbarHost
import com.dev.epubr_eader.ui.component.ink.PaperBackground
import com.dev.epubr_eader.ui.screen.library.compose.AddBookButton
import com.dev.epubr_eader.ui.screen.library.compose.BookCard
import com.dev.epubr_eader.ui.screen.library.compose.DeleteBookDialog
import com.dev.epubr_eader.ui.screen.library.compose.EmptyLibrary
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme
import java.io.File

private val EPUB_MIME_TYPES = arrayOf("application/epub+zip", "application/octet-stream")

@Composable
fun LibraryScreen(
    onOpenBook: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalContext.current.resources
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.import(uris)
    }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { s ->
            val parts = buildList {
                if (s.added > 0) add(resources.getString(R.string.library_import_added, s.added))
                if (s.duplicate > 0) add(resources.getString(R.string.library_import_duplicate, s.duplicate))
                if (s.invalid > 0) add(resources.getString(R.string.library_import_invalid, s.invalid))
            }
            if (parts.isNotEmpty()) snackbarHostState.showSnackbar(parts.joinToString(" · "))
        }
    }
    LibraryContent(
        state = state,
        coverOf = viewModel::coverFile,
        snackbarHostState = snackbarHostState,
        onAddClick = { picker.launch(EPUB_MIME_TYPES) },
        onOpenBook = onOpenBook,
        onDeleteBook = viewModel::delete,
    )
}

@Composable
fun LibraryContent(
    state: LibraryUiState,
    coverOf: (String) -> File?,
    snackbarHostState: SnackbarHostState,
    onAddClick: () -> Unit,
    onOpenBook: (String) -> Unit,
    onDeleteBook: (String) -> Unit,
) {
    var pendingDelete by rememberSaveable { mutableStateOf<String?>(null) }
    PaperBackground(
        modifier = Modifier.fillMaxSize(),
    ) {
        FormationArray(
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            InkPageHeader(
                title = stringResource(R.string.library_title),
                glyph = "書",
            )
            if (state.importing) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(2.dp),
                    color = Ink.colors.seal,
                    trackColor = Color.Transparent,
                )
            } else {
                Spacer(
                    modifier = Modifier.height(2.dp),
                )
            }
            if (state.books.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyLibrary()
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(110.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    items(
                        items = state.books,
                        key = BookEntity::id,
                    ) { book ->
                        BookCard(
                            book = book,
                            cover = if (book.hasCover) coverOf(book.id) else null,
                            onClick = { onOpenBook(book.id) },
                            onLongClick = { pendingDelete = book.id },
                        )
                    }
                }
            }
        }
        AddBookButton(
            onClick = onAddClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(20.dp),
        )
        InkSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 76.dp),
        )
    }
    pendingDelete?.let { id ->
        val book = state.books.firstOrNull { it.id == id }
        if (book == null) {
            pendingDelete = null
        } else {
            DeleteBookDialog(
                title = book.title,
                onConfirm = {
                    onDeleteBook(id)
                    pendingDelete = null
                },
                onDismiss = { pendingDelete = null },
            )
        }
    }
}

@Composable
private fun LibraryPreview(
    night: Boolean,
    state: LibraryUiState,
) {
    InkTheme(night = night) {
        LibraryContent(
            state = state,
            coverOf = { null },
            snackbarHostState = remember { SnackbarHostState() },
            onAddClick = {},
            onOpenBook = {},
            onDeleteBook = {},
        )
    }
}

@Preview(showBackground = true, name = "Library – rỗng", heightDp = 640)
@Composable
private fun LibraryEmptyPreview() {
    LibraryPreview(night = false, state = LibraryUiState())
}

@Preview(showBackground = true, name = "Library – có sách – Ngày", heightDp = 640)
@Composable
private fun LibraryBooksDayPreview() {
    LibraryPreview(night = false, state = LibraryUiState(books = PreviewData.books))
}

@Preview(showBackground = true, name = "Library – có sách – Đêm", heightDp = 640)
@Composable
private fun LibraryBooksNightPreview() {
    LibraryPreview(night = true, state = LibraryUiState(books = PreviewData.books))
}

@Preview(showBackground = true, name = "Library – đang nhập", heightDp = 640)
@Composable
private fun LibraryImportingPreview() {
    LibraryPreview(night = false, state = LibraryUiState(books = PreviewData.books, importing = true))
}
