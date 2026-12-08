package com.example.data.knowledge

import com.example.models.KnowledgeArticle
import com.example.models.KnowledgeCategory
import com.example.models.Species
import kotlinx.coroutines.flow.StateFlow

interface KnowledgeRepository {
    val articles: StateFlow<List<KnowledgeArticle>>
    val bookmarkedArticleIds: StateFlow<Set<String>>

    fun getArticle(id: String): KnowledgeArticle?
    fun toggleBookmarkArticle(articleId: String)
    fun searchArticles(
        query: String = "",
        category: KnowledgeCategory? = null,
        species: Species? = null,
        peerReviewedOnly: Boolean = false,
        bookmarkedOnly: Boolean = false
    ): List<KnowledgeArticle>
}
