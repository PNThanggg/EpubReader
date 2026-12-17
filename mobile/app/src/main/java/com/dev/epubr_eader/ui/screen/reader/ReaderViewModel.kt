package com.dev.epubr_eader.ui.screen.reader

import android.util.LruCache
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.dev.epubr_eader.data.book.BookRepository
import com.dev.epubr_eader.data.epub.ChapterContentLoader
import com.dev.epubr_eader.data.epub.model.BookStructure
import com.dev.epubr_eader.data.epub.model.ContentBlock
import com.dev.epubr_eader.data.settings.ReaderSettings
import com.dev.epubr_eader.data.settings.ReaderTheme
import com.dev.epubr_eader.data.settings.SettingsRepository
import com.dev.epubr_eader.domain.pagination.PaginatedChapter
import com.dev.epubr_eader.domain.pagination.Paginator
import com.dev.epubr_eader.domain.reader.ProgressCalculator
import com.dev.epubr_eader.domain.reader.ReaderWindow
import com.dev.epubr_eader.ui.navigation.ReaderRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val books: BookRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val bookId = savedStateHandle.toRoute<ReaderRoute>().bookId

    private val _state = MutableStateFlow(ReaderUiState())
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    var images: ZipImageLoader? = null
        private set

    private var zip: CloseWhenIdle? = null
    private var structure: BookStructure? = null
    private var loader: ChapterContentLoader? = null
    private var weights = LongArray(0)

    /** Reading position: survives re-pagination because it is a character offset, not a page. */
    private var chapterIndex = 0
    private var charOffset = 0

    private var layout: PageLayoutSpec? = null
    private var settings: ReaderSettings? = null

    /** Bumped whenever layout or settings change; work started for an older generation is dropped. */
    private var generation = 0
    private var nextTargetId = 0L

    private val blockCache = LruCache<Int, List<ContentBlock>>(5)
    private val pageCache = LruCache<LayoutKey, PaginatedChapter>(3)
    private val paginateLock = Mutex()

    private var openJob: Job? = null
    private var neighborJob: Job? = null
    private var saveJob: Job? = null

    private data class LayoutKey(val chapter: Int, val settings: ReaderSettings, val widthPx: Int, val heightPx: Int)

    init {
        viewModelScope.launch {
            // Independent reads, so the first open pays for the slowest one only (cold JSON decode), not their sum.
            val bookAsync = async { books.book(bookId) }
            val structureAsync = async { runCatching { books.structure(bookId) }.getOrNull() }
            val zipAsync = async(Dispatchers.IO) { runCatching { books.openZip(bookId) }.getOrNull() }
            val book = bookAsync.await()
            val s = structureAsync.await()
            val z = zipAsync.await()
            if (book == null || s == null || z == null) {
                z?.let { withContext(Dispatchers.IO) { runCatching { it.close() } } }
                return@launch
            }
            zip = CloseWhenIdle(z::close)
            structure = s
            loader = ChapterContentLoader(z, s)
            images = ZipImageLoader(z)
            weights = ProgressCalculator.chapterWeights(s)
            chapterIndex = book.chapterIndex.coerceIn(0, s.chapters.lastIndex)
            charOffset = book.charOffset
            _state.update { st -> st.copy(title = s.title, chapterTitles = s.chapters.map { it.title }) }
            settingsRepository.settings.collect { new ->
                val old = settings
                settings = new
                _state.update { it.copy(settings = new) }
                // Theme only recolours; everything else changes line breaks.
                if (old == null || old.layoutOnly() != new.layoutOnly()) relayout()
            }
        }
    }

    fun onLayout(spec: PageLayoutSpec) {
        if (spec == layout) return
        layout = spec
        relayout()
    }

    /** Called with the key (see [ReaderWindow.pageKey]) of the page the pager settled on. */
    fun onPageSettled(pageKey: Long) {
        val window = _state.value.window ?: return
        val chapter = (pageKey shr 32).toInt()
        val page = (pageKey and 0xFFFFFFFFL).toInt()
        val paginated = window.chapter(chapter) ?: return
        charOffset = if (chapter == chapterIndex) paginated.offsetForSettledPage(page, charOffset)
        else paginated.pages[page.coerceIn(0, paginated.pages.lastIndex)].startOffset
        chapterIndex = chapter
        _state.update { it.copy(currentChapter = chapter) }
        scheduleSave()
        loadNeighbors(chapter)
    }

    fun onScrollTargetApplied(target: ScrollTarget) {
        _state.update { if (it.scrollTarget == target) it.copy(scrollTarget = null) else it }
    }

    fun jumpToChapter(chapterIndex: Int) {
        val window = _state.value.window
        if (window?.chapter(chapterIndex) != null) {
            _state.update { it.copy(scrollTarget = newTarget(window.globalPageOf(chapterIndex, 0)), controlsVisible = false) }
            return
        }
        this.chapterIndex = chapterIndex
        charOffset = 0
        _state.update { it.copy(controlsVisible = false) }
        relayout()
    }

    fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    fun toggleControls() {
        _state.update { it.copy(controlsVisible = !it.controlsVisible) }
    }

    fun percentFor(chapterIndex: Int, pageInChapter: Int): Float {
        val chapter = _state.value.window?.chapter(chapterIndex) ?: return 0f
        val offset = chapter.pages[pageInChapter.coerceIn(0, chapter.pages.lastIndex)].startOffset
        return ProgressCalculator.percent(weights, chapterIndex, offset, chapter.textLength)
    }

    override fun onCleared() {
        // viewModelScope is already cancelled here; every settled page was saved when it settled.
        // A pagination still reading the zip closes it when it finishes.
        zip?.close()
    }

    /** Re-paginates around the saved position and shows only that chapter until its neighbours arrive. */
    private fun relayout() {
        val spec = layout ?: return
        val s = settings ?: return
        if (loader == null) return
        val gen = ++generation
        openJob?.cancel()
        neighborJob?.cancel()
        _state.update { it.copy(loading = true, window = null, scrollTarget = null) }
        openJob = viewModelScope.launch {
            val chapter = paginate(chapterIndex, s, spec)
            if (gen != generation) return@launch
            val window = ReaderWindow(listOf(chapter))
            val page = window.globalPageOf(chapterIndex, chapter.pageIndexForOffset(charOffset))
            _state.update {
                it.copy(window = window, loading = false, currentChapter = chapterIndex, scrollTarget = newTarget(page))
            }
            loadNeighbors(chapterIndex)
        }
    }

    /** Makes the window exactly [center-1, center, center+1] (clipped to the book) in one state update. */
    private fun loadNeighbors(center: Int) {
        val spec = layout ?: return
        val s = settings ?: return
        val count = structure?.chapters?.size ?: return
        val wanted = (center - 1..center + 1).filter { it in 0 until count }
        val current = _state.value.window ?: return
        if (current.chapters.map { it.chapterIndex } == wanted) return
        val gen = generation
        neighborJob?.cancel()
        neighborJob = viewModelScope.launch {
            val chapters = wanted.map { c -> current.chapter(c) ?: paginate(c, s, spec) }
            if (gen != generation) return@launch
            _state.update { st -> st.window?.let { st.copy(window = it.withChapters(chapters)) } ?: st }
        }
    }

    private suspend fun paginate(chapter: Int, s: ReaderSettings, spec: PageLayoutSpec): PaginatedChapter {
        val key = LayoutKey(chapter, s.layoutOnly(), spec.widthPx, spec.heightPx)
        pageCache.get(key)?.let { return it }
        return paginateLock.withLock {
            pageCache.get(key) ?: paginateOrBlank(chapter) {
                withContext(Dispatchers.Default) {
                    zip!!.use {
                        val blocks = blockCache.get(chapter) ?: loader!!.load(chapter).also { blockCache.put(chapter, it) }
                        val measurer = ComposeBlockMeasurer(
                            textMeasurer = TextMeasurer(spec.fontResolver, spec.density, LayoutDirection.Ltr, 0),
                            settings = s,
                            widthPx = spec.widthPx,
                            density = spec.density,
                            images = images,
                        )
                        Paginator.paginate(chapter, blocks, measurer, spec.heightPx, blockSpacingPx(s, spec.density))
                    }
                }
            }.also { pageCache.put(key, it) }
        }
    }

    private fun scheduleSave() {
        val save = progressSnapshot() ?: return
        val previous = saveJob
        saveJob = viewModelScope.launch {
            // NonCancellable: a page turned just before leaving still gets written once viewModelScope is cancelled.
            // Joining the previous save keeps the writes in order, so an older position never lands last.
            withContext(NonCancellable) {
                previous?.join()
                save()
            }
        }
    }

    /** Captures the position now, so a later save writes what was on screen at this moment. */
    private fun progressSnapshot(): (suspend () -> Unit)? {
        val chapter = _state.value.window?.chapter(chapterIndex) ?: return null
        val c = chapterIndex
        val offset = charOffset
        val percent = ProgressCalculator.percent(weights, c, offset, chapter.textLength)
        return { books.saveProgress(bookId, c, offset, percent) }
    }

    private fun newTarget(page: Int) = ScrollTarget(page, ++nextTargetId)

    private fun ReaderSettings.layoutOnly() = copy(theme = ReaderTheme.PAPER)
}
