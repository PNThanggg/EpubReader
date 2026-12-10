package com.dev.epubr_eader.data.book

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String?,
    val hasCover: Boolean,
    val chapterCount: Int,
    val addedAt: Long,
    val lastOpenedAt: Long? = null,
    val chapterIndex: Int = 0,
    val charOffset: Int = 0,
    val progressPercent: Float = 0f,
)
