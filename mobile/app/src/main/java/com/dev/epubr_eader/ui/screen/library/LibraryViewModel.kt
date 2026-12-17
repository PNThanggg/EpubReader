package com.dev.epubr_eader.ui.screen.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dev.epubr_eader.data.book.BookEntity
import com.dev.epubr_eader.data.book.BookRepository
import com.dev.epubr_eader.data.book.ImportResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class LibraryUiState(
    val books: List<BookEntity> = emptyList(),
    val importing: Boolean = false,
)

/** Counts of one import batch; the screen turns it into text. */
data class ImportSummary(val added: Int, val duplicate: Int, val invalid: Int)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: BookRepository,
) : ViewModel() {

    private val importing = MutableStateFlow(false)
    private val summaries = Channel<ImportSummary>(Channel.BUFFERED)

    val state: StateFlow<LibraryUiState> = combine(repository.observeBooks(), importing) { books, busy ->
        LibraryUiState(books = books, importing = busy)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    val messages: Flow<ImportSummary> = summaries.receiveAsFlow()

    init {
        // Decode the most recent book's structure ahead of the tap: on a cold process that decode is
        // most of the time between tapping the book and its first page.
        viewModelScope.launch {
            val recent = repository.observeBooks().first().firstOrNull() ?: return@launch
            runCatching { repository.structure(recent.id) }
        }
    }

    fun import(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            importing.value = true
            val results = try {
                repository.importUris(uris)
            } finally {
                importing.value = false
            }
            summaries.send(
                ImportSummary(
                    added = results.count { it is ImportResult.Added },
                    duplicate = results.count { it is ImportResult.Duplicate },
                    invalid = results.count { it == ImportResult.Invalid },
                ),
            )
        }
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun coverFile(id: String): File? = repository.coverFile(id)
}
