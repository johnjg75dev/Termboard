package com.alphabitlabs.termboard.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.alphabitlabs.termboard.domain.model.Snippet

@Entity(tableName = "snippets")
data class SnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toDomain() = Snippet(id, title, body, sortOrder, createdAt)
    companion object {
        fun fromDomain(s: Snippet) = SnippetEntity(s.id, s.title, s.body, s.sortOrder, s.createdAt)
    }
}
