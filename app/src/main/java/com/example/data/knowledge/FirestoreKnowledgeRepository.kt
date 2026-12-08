package com.example.data.knowledge

import com.example.core.logging.VetoLogger
import com.example.data.remote.dto.KnowledgeArticleDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.remote.firebase.RepositorySyncState
import com.example.data.remote.mappers.EntityMappers
import com.example.models.KnowledgeArticle
import com.example.models.KnowledgeCategory
import com.example.models.Species
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Production Firebase Firestore-backed implementation of KnowledgeRepository.
 * Manages clinical reference articles, peer-reviewed monographs, and user bookmarks.
 */
class FirestoreKnowledgeRepository(
    initialArticles: List<KnowledgeArticle> = MockKnowledgeRepository().articles.value,
    initialBookmarkedIds: Set<String> = setOf("art_1", "art_3"),
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val articlesListenerBinder: ((FirebaseFirestore?, (List<KnowledgeArticle>?, Throwable?) -> Unit) -> ListenerRegistration)? = null,
    private val hasSessionCheck: (String) -> Boolean = FirestoreAuthGuard::hasActiveSessionFor
) : KnowledgeRepository {

    private val tag = "FirestoreKnowledgeRepo"
    private val scope = CoroutineScope(ioDispatcher)

    private val _articles = MutableStateFlow(initialArticles)
    override val articles: StateFlow<List<KnowledgeArticle>> = _articles.asStateFlow()

    private val _bookmarkedArticleIds = MutableStateFlow<Set<String>>(initialBookmarkedIds)
    override val bookmarkedArticleIds: StateFlow<Set<String>> = _bookmarkedArticleIds.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private val _syncState = MutableStateFlow(RepositorySyncState())
    val syncState: StateFlow<RepositorySyncState> = _syncState.asStateFlow()

    private var activeUserId: String = ""
    private var articlesListener: ListenerRegistration? = null

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && articlesListener != null) return
        val userChanged = activeUserId != userId
        activeUserId = userId
        _repositoryError.value = null
        cleanup()
        if (userId.isNotBlank() && hasSessionCheck(userId)) {
            if (userChanged) {
                _articles.value = emptyList()
            }
            attachArticlesListener()
        } else {
            _articles.value = emptyList()
            _bookmarkedArticleIds.value = emptySet()
            _syncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
        }
    }

    fun retry() {
        if (activeUserId.isBlank() || !hasSessionCheck(activeUserId)) return
        if (articlesListener != null) return
        _repositoryError.value = null
        attachArticlesListener()
    }

    private fun attachArticlesListener() {
        if (articlesListener != null) return
        val customBinder = articlesListenerBinder
        val firestore = firestoreProvider()
        if (customBinder == null && firestore == null) return
        _syncState.value = RepositorySyncState.loading()
        val onEvent: (List<KnowledgeArticle>?, Throwable?) -> Unit = { remote, error ->
            if (error != null) {
                val msg = FirestoreAuthGuard.handleListenerError(tag, "KnowledgeArticles", error) {
                    cleanup()
                }
                _repositoryError.value = msg
                _syncState.value = RepositorySyncState.fromError(error, msg)
            } else if (remote != null) {
                _articles.value = remote
                _repositoryError.value = null
                _syncState.value = RepositorySyncState.loaded()
            }
        }
        try {
            articlesListener = customBinder?.invoke(firestore, onEvent)
                ?: firestore!!.collection(FirestoreCollections.KNOWLEDGE_ARTICLES)
                    .limit(50)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            onEvent(null, error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            val remote = snapshot.documents.mapNotNull { doc ->
                                try {
                                    val dto = doc.toObject(KnowledgeArticleDto::class.java)
                                    dto?.let {
                                        val cat = try { KnowledgeCategory.valueOf(it.category) } catch (_: Exception) { KnowledgeCategory.GENERAL }
                                        val sp = try { Species.valueOf(it.species) } catch (_: Exception) { null }
                                        val year = it.publishedDate.take(4).toIntOrNull() ?: 2026
                                        KnowledgeArticle(
                                            id = it.id.ifBlank { doc.id },
                                            title = it.title,
                                            summary = it.summary,
                                            content = it.content,
                                            category = cat,
                                            specialty = it.authorTitle.ifBlank { cat.displayName },
                                            species = listOfNotNull(sp),
                                            authors = listOf(it.author).filter { a -> a.isNotBlank() },
                                            publicationYear = year,
                                            source = it.authorTitle.ifBlank { "VETO Clinical Library" },
                                            isPeerReviewed = it.isPeerReviewed,
                                            isBookmarked = _bookmarkedArticleIds.value.contains(it.id.ifBlank { doc.id }),
                                            readTimeMinutes = it.readTimeMinutes.coerceAtLeast(3),
                                            lastUpdated = it.lastUpdatedDate.ifBlank { "2026" },
                                            keyTakeaways = it.keyTakeaways,
                                            references = it.references.map { ref -> EntityMappers.toDomain(ref) }
                                        )
                                    }
                                } catch (_: Exception) {
                                    null
                                }
                            }
                            onEvent(remote, null)
                        }
                    }
        } catch (e: Throwable) {
            val msg = FirestoreAuthGuard.handleListenerError(tag, "KnowledgeArticles", e) {
                cleanup()
            }
            _repositoryError.value = msg
            _syncState.value = RepositorySyncState.fromError(e, msg)
        }
    }

    override fun getArticle(id: String): KnowledgeArticle? {
        return _articles.value.find { it.id == id }
    }

    override fun toggleBookmarkArticle(articleId: String) {
        val currentlyBookmarked = _bookmarkedArticleIds.value.contains(articleId)
        val updatedSet = if (currentlyBookmarked) {
            _bookmarkedArticleIds.value - articleId
        } else {
            _bookmarkedArticleIds.value + articleId
        }
        _bookmarkedArticleIds.value = updatedSet

        _articles.value = _articles.value.map { item ->
            if (item.id == articleId) {
                item.copy(isBookmarked = !currentlyBookmarked)
            } else item
        }
    }

    override fun searchArticles(
        query: String,
        category: KnowledgeCategory?,
        species: Species?,
        peerReviewedOnly: Boolean,
        bookmarkedOnly: Boolean
    ): List<KnowledgeArticle> {
        val q = query.trim().lowercase()
        return _articles.value.filter { article ->
            val matchesQuery = q.isEmpty() ||
                article.title.lowercase().contains(q) ||
                article.summary.lowercase().contains(q) ||
                article.content.lowercase().contains(q) ||
                article.tags.any { it.lowercase().contains(q) } ||
                article.authors.any { it.lowercase().contains(q) }

            val matchesCategory = category == null || article.category == category
            val matchesSpecies = species == null || article.species.contains(species)
            val matchesPeer = !peerReviewedOnly || article.isPeerReviewed
            val matchesBookmarked = !bookmarkedOnly || _bookmarkedArticleIds.value.contains(article.id)

            matchesQuery && matchesCategory && matchesSpecies && matchesPeer && matchesBookmarked
        }
    }

    fun cleanup() {
        articlesListener?.remove()
        articlesListener = null
    }
}
