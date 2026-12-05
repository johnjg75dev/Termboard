package com.alphabitlabs.termboard.data.repository

import com.alphabitlabs.termboard.data.db.SnippetDao
import com.alphabitlabs.termboard.data.db.SnippetEntity
import com.alphabitlabs.termboard.domain.model.Snippet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Snippets replace the old 7 hard-coded pins — now unlimited + persistent. */
class SnippetRepository(private val dao: SnippetDao) {

    val snippets: Flow<List<Snippet>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun add(title: String, body: String) {
        val count = dao.getAll().size
        dao.insert(SnippetEntity(title = title, body = body, sortOrder = count))
    }

    suspend fun update(snippet: Snippet) {
        dao.insert(SnippetEntity.fromDomain(snippet))
    }

    suspend fun delete(snippet: Snippet) = dao.deleteById(snippet.id)

    suspend fun seedDefaultsIfEmpty() {
        if (dao.getAll().isNotEmpty()) return
        listOf(
            "printf(\"\");" to "printf",
            "scanf(\"\");" to "scanf",
            "for(;;){\n\t}" to "for loop",
            "if(){\n\t}" to "if",
            "#include <stdio.h>\nint main() {\n\treturn 0;\n}" to "C template",
            "System.out.println();" to "Java print",
            "fun main() {\n\t\n}" to "Kotlin main",
        ).forEachIndexed { i, (body, title) ->
            dao.insert(SnippetEntity(title = title, body = body, sortOrder = i))
        }
    }
}
