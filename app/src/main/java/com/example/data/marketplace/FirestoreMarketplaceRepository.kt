package com.example.data.marketplace

import com.example.core.logging.VetoLogger
import com.example.data.MockData
import com.example.data.remote.dto.MarketplaceListingDto
import com.example.data.remote.dto.SellerInquiryDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.mappers.EntityMappers
import com.example.data.sync.PendingOperation
import com.example.data.sync.SyncManager
import com.example.models.*
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Production Firebase Firestore-backed implementation of MarketplaceRepository.
 * Supports realtime marketplace listings, inquiries subcollection, view counts, and offline queuing.
 */
class FirestoreMarketplaceRepository(
    initialData: List<MarketplaceListing>? = null,
    initialSavedIds: Set<String>? = null,
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val syncManager: SyncManager? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : MarketplaceRepository {

    private val tag = "FirestoreMarketRepo"
    private val scope = CoroutineScope(ioDispatcher)

    private val _listings = MutableStateFlow<List<MarketplaceListing>>(
        initialData ?: MockData.initialMarketplaceListings
    )
    override val listings: StateFlow<List<MarketplaceListing>> = _listings.asStateFlow()

    private val _inquiries = MutableStateFlow<List<SellerInquiry>>(emptyList())
    override val inquiries: StateFlow<List<SellerInquiry>> = _inquiries.asStateFlow()

    private val _reports = MutableStateFlow<List<MarketplaceListingReport>>(emptyList())
    override val reports: StateFlow<List<MarketplaceListingReport>> = _reports.asStateFlow()

    private val _savedListingIds = MutableStateFlow<Set<String>>(
        initialSavedIds ?: (initialData ?: MockData.initialMarketplaceListings)
            .filter { it.isSaved }
            .map { it.id }
            .toSet()
    )
    override val savedListingIds: StateFlow<Set<String>> = _savedListingIds.asStateFlow()

    private val _blockedSellerIds = MutableStateFlow<Set<String>>(emptySet())
    override val blockedSellerIds: StateFlow<Set<String>> = _blockedSellerIds.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private var activeUserId: String = ""
    private val sessionViewedListingIds = mutableSetOf<String>()
    private var listingsListener: ListenerRegistration? = null

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && listingsListener != null) return
        activeUserId = userId
        _repositoryError.value = null
        cleanup()
        if (userId.isNotBlank() && FirestoreAuthGuard.hasActiveSessionFor(userId)) {
            attachListingsListener()
        } else {
            _listings.value = emptyList()
            _savedListingIds.value = emptySet()
            _inquiries.value = emptyList()
        }
    }

    private fun attachListingsListener() {
        val firestore = firestoreProvider() ?: return
        try {
            listingsListener = firestore.collection(FirestoreCollections.MARKETPLACE_LISTINGS)
                .limit(100)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError(tag, "MarketplaceListings", error) {
                            listingsListener?.remove()
                            listingsListener = null
                        }
                        _repositoryError.value = msg
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val parsed = snapshot.documents.mapNotNull { doc ->
                            try {
                                val dto = doc.toObject(MarketplaceListingDto::class.java)
                                dto?.let { EntityMappers.toDomain(it, currentUserId = activeUserId) to it.createdAtMillis }
                            } catch (e: Exception) {
                                VetoLogger.w(tag, "Failed to deserialize listing ${doc.id}: ${e.message}")
                                null
                            }
                        }.sortedByDescending { it.second }.map { it.first }
                        _listings.value = parsed
                        _savedListingIds.value = parsed.filter { it.isSaved }.map { it.id }.toSet()
                        VetoLogger.i(tag, "Realtime update: ${parsed.size} marketplace items loaded.")
                    }
                }
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Failed to attach listings listener: ${e.message}")
        }
    }

    override fun getListings(): List<MarketplaceListing> {
        val blocked = _blockedSellerIds.value
        return _listings.value.filterNot { it.sellerId in blocked }
    }

    override fun getListingById(id: String): MarketplaceListing? {
        val blocked = _blockedSellerIds.value
        return _listings.value.find { it.id == id && it.sellerId !in blocked }
    }

    override fun createListing(listing: MarketplaceListing) {
        val previous = _listings.value
        _listings.value = listOf(listing) + previous

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(listing).copy(createdAtMillis = System.currentTimeMillis())
                    firestore.collection(FirestoreCollections.MARKETPLACE_LISTINGS)
                        .document(listing.id)
                        .set(dto)
                        .await()
                    VetoLogger.i(tag, "Created marketplace listing on Firestore: ${listing.id}")
                } catch (e: Throwable) {
                    _listings.value = previous
                    val msg = FirestoreErrorMapper.mapException(e, "MarketplaceListing", listing.id).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to write marketplace listing to Firestore: $msg", e)
                    _repositoryError.value = msg
                    syncManager?.enqueuePendingOperation(
                        PendingOperation(
                            entityType = "marketplace",
                            entityId = listing.id,
                            action = "CREATE",
                            payloadJson = "{\"title\":\"${listing.title}\",\"price\":${listing.price}}"
                        )
                    )
                }
            }
        }
    }

    override fun updateListing(listing: MarketplaceListing) {
        _listings.value = _listings.value.map {
            if (it.id == listing.id) listing.copy(updatedAt = "Just now") else it
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(listing.copy(updatedAt = "Just now"))
                    firestore.collection(FirestoreCollections.MARKETPLACE_LISTINGS)
                        .document(listing.id)
                        .update(
                            mapOf<String, Any?>(
                                "title" to dto.title,
                                "description" to dto.description,
                                "price" to dto.price,
                                "currency" to dto.currency,
                                "isNegotiable" to dto.isNegotiable,
                                "isPriceOnRequest" to dto.isPriceOnRequest,
                                "category" to dto.category,
                                "condition" to dto.condition,
                                "brand" to dto.brand,
                                "model" to dto.model,
                                "manufacturingYear" to dto.manufacturingYear,
                                "location" to dto.location,
                                "images" to dto.images,
                                "updatedAt" to dto.updatedAt,
                                "status" to dto.status
                            )
                        )
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "MarketplaceListing", listing.id).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to update listing on Firestore: $msg", e)
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun deleteListing(listingId: String) {
        val previous = _listings.value
        _listings.value = previous.filterNot { it.id == listingId }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    firestore.collection(FirestoreCollections.MARKETPLACE_LISTINGS)
                        .document(listingId)
                        .delete()
                        .await()
                } catch (e: Throwable) {
                    _listings.value = previous
                    val msg = FirestoreErrorMapper.mapException(e, "MarketplaceListing", listingId).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to delete listing from Firestore: $msg", e)
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun setListingStatus(listingId: String, status: ListingStatus) {
        _listings.value = _listings.value.map {
            if (it.id == listingId) it.copy(status = status, updatedAt = "Just now") else it
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    firestore.collection(FirestoreCollections.MARKETPLACE_LISTINGS)
                        .document(listingId)
                        .update("status", status.name, "updatedAt", "Just now")
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "MarketplaceListing", listingId).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to update status on Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun toggleSaveListing(listingId: String) {
        val currentSaved = _savedListingIds.value.contains(listingId)
        if (currentSaved) unsaveListing(listingId) else saveListing(listingId)
    }

    override fun saveListing(listingId: String) {
        _savedListingIds.value = _savedListingIds.value + listingId
        _listings.value = _listings.value.map {
            if (it.id == listingId && !it.isSaved) {
                it.copy(isSaved = true, savesCount = it.savesCount + 1)
            } else if (it.id == listingId) {
                it.copy(isSaved = true)
            } else it
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val updates = mutableMapOf<String, Any>("savesCount" to FieldValue.increment(1))
                    if (activeUserId.isNotBlank()) {
                        updates["savedByUserIds"] = FieldValue.arrayUnion(activeUserId)
                    }
                    firestore.collection(FirestoreCollections.MARKETPLACE_LISTINGS)
                        .document(listingId)
                        .update(updates)
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "MarketplaceListing", listingId).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to save listing in Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun unsaveListing(listingId: String) {
        _savedListingIds.value = _savedListingIds.value - listingId
        _listings.value = _listings.value.map {
            if (it.id == listingId && it.isSaved) {
                it.copy(isSaved = false, savesCount = (it.savesCount - 1).coerceAtLeast(0))
            } else if (it.id == listingId) {
                it.copy(isSaved = false)
            } else it
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val updates = mutableMapOf<String, Any>("savesCount" to FieldValue.increment(-1))
                    if (activeUserId.isNotBlank()) {
                        updates["savedByUserIds"] = FieldValue.arrayRemove(activeUserId)
                    }
                    firestore.collection(FirestoreCollections.MARKETPLACE_LISTINGS)
                        .document(listingId)
                        .update(updates)
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "MarketplaceListing", listingId).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to unsave listing in Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun recordListingView(listingId: String) {
        if (sessionViewedListingIds.add(listingId)) {
            _listings.value = _listings.value.map {
                if (it.id == listingId) it.copy(viewsCount = it.viewsCount + 1) else it
            }
        }
    }

    override fun sendSellerInquiry(inquiry: SellerInquiry) {
        _inquiries.value = listOf(inquiry) + _inquiries.value
        _listings.value = _listings.value.map {
            if (it.id == inquiry.listingId) it.copy(inquiryCount = it.inquiryCount + 1) else it
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = SellerInquiryDto(
                        id = inquiry.id,
                        listingId = inquiry.listingId,
                        buyerId = inquiry.buyerId,
                        buyerName = inquiry.buyerName,
                        buyerEmail = inquiry.buyerEmail ?: "",
                        buyerPhone = inquiry.buyerPhone ?: "",
                        message = inquiry.message,
                        offeredPrice = inquiry.offeredPrice,
                        timestamp = inquiry.timestamp,
                        status = inquiry.status.name
                    )
                    firestore.collection(FirestoreCollections.MARKETPLACE_LISTINGS)
                        .document(inquiry.listingId)
                        .collection(FirestoreCollections.INQUIRIES)
                        .document(inquiry.id)
                        .set(dto)
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "SellerInquiry", inquiry.id).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to submit inquiry to Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun reportListing(
        listingId: String,
        reason: MarketplaceReportReason,
        details: String,
        reporterId: String
    ) {
        val listing = _listings.value.find { it.id == listingId }
        val report = MarketplaceListingReport(
            id = "rep_m_${UUID.randomUUID().toString().take(8)}",
            listingId = listingId,
            listingTitle = listing?.title ?: "Listing #$listingId",
            reporterId = reporterId,
            reason = reason,
            details = details,
            timestamp = "Just now"
        )
        _reports.value = listOf(report) + _reports.value

        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                firestore.collection(FirestoreCollections.MARKETPLACE_LISTINGS)
                    .document(listingId)
                    .collection(FirestoreCollections.REPORTS)
                    .document(report.id)
                    .set(
                        mapOf(
                            "id" to report.id,
                            "listingId" to listingId,
                            "reporterId" to reporterId,
                            "reason" to reason.name,
                            "details" to details,
                            "timestamp" to report.timestamp
                        )
                    )
                    .await()
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "MarketplaceReport", report.id).userFriendlyMessage()
                _repositoryError.value = msg
            }
        }
    }

    override fun blockSeller(sellerId: String) {
        _blockedSellerIds.value = _blockedSellerIds.value + sellerId
        _listings.value = _listings.value.filterNot { it.sellerId == sellerId }
    }

    override fun unblockSeller(sellerId: String) {
        _blockedSellerIds.value = _blockedSellerIds.value - sellerId
    }

    override fun filterAndSortListings(
        query: String,
        category: MarketplaceCategory,
        condition: EquipmentCondition?,
        sellerType: SellerType?,
        minPrice: Double?,
        maxPrice: Double?,
        location: String?,
        sortOption: MarketplaceSortOption,
        onlySaved: Boolean,
        sellerId: String?
    ): List<MarketplaceListing> {
        val blocked = _blockedSellerIds.value
        val saved = _savedListingIds.value

        var result = _listings.value.filterNot { it.sellerId in blocked }

        if (sellerId != null) {
            result = result.filter { it.sellerId == sellerId }
        } else {
            result = result.filter { it.status == ListingStatus.ACTIVE }
        }

        if (onlySaved) {
            result = result.filter { it.id in saved || it.isSaved }
        }

        if (category != MarketplaceCategory.ALL) {
            result = result.filter { it.category == category }
        }

        if (condition != null) {
            result = result.filter { it.condition == condition }
        }

        if (sellerType != null) {
            result = result.filter { it.sellerType == sellerType }
        }

        if (minPrice != null && minPrice > 0) {
            result = result.filter { it.price >= minPrice }
        }

        if (maxPrice != null && maxPrice > 0) {
            result = result.filter { it.price <= maxPrice }
        }

        if (!location.isNullOrBlank()) {
            result = result.filter { it.location.contains(location, ignoreCase = true) }
        }

        if (query.isNotBlank()) {
            val q = query.trim()
            result = result.filter { item ->
                item.title.contains(q, ignoreCase = true) ||
                        item.description.contains(q, ignoreCase = true) ||
                        (item.brand?.contains(q, ignoreCase = true) == true) ||
                        (item.model?.contains(q, ignoreCase = true) == true) ||
                        item.sellerName.contains(q, ignoreCase = true) ||
                        item.location.contains(q, ignoreCase = true) ||
                        item.category.displayName.contains(q, ignoreCase = true)
            }
        }

        return when (sortOption) {
            MarketplaceSortOption.NEWEST -> result
            MarketplaceSortOption.PRICE_LOW_HIGH -> result.sortedBy { it.price }
            MarketplaceSortOption.PRICE_HIGH_LOW -> result.sortedByDescending { it.price }
            MarketplaceSortOption.MOST_VIEWED -> result.sortedByDescending { it.viewsCount }
            MarketplaceSortOption.MOST_SAVED -> result.sortedByDescending { it.savesCount }
        }
    }

    fun cleanup() {
        listingsListener?.remove()
        listingsListener = null
    }
}
