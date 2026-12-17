package com.dev.epubr_eader.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.dev.epubr_eader.data.book.AppDatabase
import com.dev.epubr_eader.data.book.BookDao
import com.dev.epubr_eader.data.book.BookFiles
import com.dev.epubr_eader.data.epub.EpubParser
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "epub_reader.db").build()

    @Provides
    fun bookDao(db: AppDatabase): BookDao = db.bookDao()

    @Provides
    @Singleton
    fun bookFiles(@ApplicationContext context: Context): BookFiles =
        BookFiles(File(context.filesDir, "books"))

    @Provides
    fun epubParser(): EpubParser = EpubParser()

    @Provides
    @Singleton
    fun settingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("reader_settings") }
}
