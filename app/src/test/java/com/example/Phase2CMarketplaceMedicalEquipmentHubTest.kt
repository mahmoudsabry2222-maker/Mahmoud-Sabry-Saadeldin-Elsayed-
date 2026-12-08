package com.example

import com.example.core.validation.PriceValidator
import com.example.core.validation.RequiredValidator
import com.example.data.VetoRepository
import com.example.data.auth.MockAuthRepository
import com.example.data.marketplace.MockMarketplaceRepository
import com.example.data.post.MockPostRepository
import com.example.data.user.MockUserRepository
import com.example.data.verification.MockVerificationRepository
import com.example.models.*
import com.example.ui.viewmodel.MarketplaceTab
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase2CMarketplaceMedicalEquipmentHubTest {

    private lateinit var marketplaceRepository: MockMarketplaceRepository
    private lateinit var authRepository: MockAuthRepository
    private lateinit var userRepository: MockUserRepository
    private lateinit var verificationRepository: MockVerificationRepository
    private lateinit var postRepository: MockPostRepository
    private lateinit var vetoRepository: VetoRepository
    private lateinit var viewModel: VetoViewModel

    @Before
    fun setup() {
        authRepository = MockAuthRepository()
        userRepository = MockUserRepository()
        verificationRepository = MockVerificationRepository()
        postRepository = MockPostRepository()
        marketplaceRepository = MockMarketplaceRepository()

        vetoRepository = VetoRepository(
            authRepository = authRepository,
            userRepository = userRepository,
            verificationRepository = verificationRepository,
            postRepository = postRepository,
            marketplaceRepository = marketplaceRepository
        )
        viewModel = VetoViewModel(repository = vetoRepository)
    }

    @Test
    fun testPriceValidator() {
        assertTrue(PriceValidator.validate("4500").isValid)
        assertTrue(PriceValidator.validate("120.50").isValid)
        assertFalse(PriceValidator.validate("").isValid)
        assertFalse(PriceValidator.validate("-100").isValid)
        assertFalse(PriceValidator.validate("abc").isValid)
    }

    @Test
    fun testRequiredValidator() {
        assertTrue(RequiredValidator.validate("Ultrasound probe", "Title").isValid)
        assertFalse(RequiredValidator.validate("   ", "Title").isValid)
    }

    @Test
    fun testInitialListingsLoaded() = runTest {
        val listings = viewModel.marketplaceListings.value
        assertTrue("Initial marketplace should contain mock listings", listings.isNotEmpty())
        assertTrue("Should contain ultrasound category items", listings.any { it.category == MarketplaceCategory.ULTRASOUND })
    }

    @Test
    fun testCreateMarketplaceListing() = runTest {
        val initialCount = viewModel.marketplaceListings.value.size
        viewModel.createMarketplaceListing(
            title = "Mindray DP-50 Vet Portable Ultrasound",
            description = "High resolution B/W portable veterinary ultrasound with micro-convex probe.",
            price = 3200.0,
            condition = EquipmentCondition.LIKE_NEW,
            category = MarketplaceCategory.ULTRASOUND,
            location = "Giza, Egypt",
            brand = "Mindray",
            model = "DP-50 Vet",
            manufacturingYear = 2022,
            isNegotiable = true,
            isPriceOnRequest = false,
            sellerType = SellerType.CLINIC,
            brandModel = "Mindray DP-50 Vet",
            contactPreference = "In-App Chat"
        )

        val updatedListings = viewModel.marketplaceListings.value
        assertEquals(initialCount + 1, updatedListings.size)
        val created = updatedListings.first()
        assertEquals("Mindray DP-50 Vet Portable Ultrasound", created.title)
        assertEquals(3200.0, created.price, 0.01)
        assertEquals(EquipmentCondition.LIKE_NEW, created.condition)
        assertEquals(SellerType.CLINIC, created.sellerType)
        assertTrue(created.isNegotiable)
    }

    @Test
    fun testToggleSaveListing() = runTest {
        val targetListing = viewModel.marketplaceListings.value.first()
        val initialSaved = targetListing.isSaved

        viewModel.toggleSaveListing(targetListing.id)
        val updatedListing = viewModel.marketplaceListings.value.first { it.id == targetListing.id }
        assertEquals(!initialSaved, updatedListing.isSaved)

        viewModel.toggleSaveListing(targetListing.id)
        val revertedListing = viewModel.marketplaceListings.value.first { it.id == targetListing.id }
        assertEquals(initialSaved, revertedListing.isSaved)
    }

    @Test
    fun testRecordListingViewIncrementsOncePerSession() = runTest {
        val target = viewModel.marketplaceListings.value.first()
        val initialViews = target.viewsCount

        viewModel.openListingDetails(target)
        val afterFirstView = viewModel.marketplaceListings.value.first { it.id == target.id }
        assertEquals(initialViews + 1, afterFirstView.viewsCount)

        // Opening again in same session should not double count
        viewModel.openListingDetails(target)
        val afterSecondView = viewModel.marketplaceListings.value.first { it.id == target.id }
        assertEquals(initialViews + 1, afterSecondView.viewsCount)
    }

    @Test
    fun testSendMarketplaceInquiryCreatesChat() = runTest {
        val targetListing = viewModel.marketplaceListings.value.first()
        val initialInquiries = targetListing.inquiryCount
        val initialChatsCount = viewModel.chats.value.size

        viewModel.sendMarketplaceInquiry(
            listingId = targetListing.id,
            message = "Is this autoclave still under factory warranty?",
            offeredPrice = 2800.0,
            buyerPhone = "+201001234567"
        )

        val updatedListing = viewModel.marketplaceListings.value.first { it.id == targetListing.id }
        assertEquals(initialInquiries + 1, updatedListing.inquiryCount)

        val updatedChats = viewModel.chats.value
        assertTrue(
            "A chat thread should exist for this marketplace inquiry",
            updatedChats.any { it.title.contains("Equipment:") || it.subtitle.contains("Inquiry") }
        )
    }

    @Test
    fun testReportMarketplaceListing() = runTest {
        val target = viewModel.marketplaceListings.value.first()
        viewModel.reportMarketplaceListing(
            listingId = target.id,
            reason = MarketplaceReportReason.MISLEADING_DESCRIPTION,
            details = "Listed probe frequency does not match model specs"
        )

        val reportedReports = marketplaceRepository.reports.value
        assertTrue("Listing should be marked as reported", reportedReports.any { it.listingId == target.id })
    }

    @Test
    fun testBlockSellerHidesListings() = runTest {
        val target = viewModel.marketplaceListings.value.first()
        val sellerId = target.sellerId

        viewModel.blockUser(sellerId)
        val visibleListings = viewModel.marketplaceListings.value
        assertFalse("Listings from blocked seller must not appear in feed", visibleListings.any { it.sellerId == sellerId })
    }

    @Test
    fun testUpdateListingStatusAndEdit() = runTest {
        val target = viewModel.marketplaceListings.value.first()
        viewModel.updateListingStatus(target.id, ListingStatus.PAUSED)
        val paused = viewModel.marketplaceListings.value.first { it.id == target.id }
        assertEquals(ListingStatus.PAUSED, paused.status)

        val updated = paused.copy(title = "Updated Title - Certified Clean")
        viewModel.updateListing(updated)
        val verified = viewModel.marketplaceListings.value.first { it.id == target.id }
        assertEquals("Updated Title - Certified Clean", verified.title)
    }

    @Test
    fun testDeleteListing() = runTest {
        val target = viewModel.marketplaceListings.value.first()
        viewModel.deleteListing(target.id)
        val visibleListings = viewModel.marketplaceListings.value
        assertFalse("Deleted listing should no longer be present", visibleListings.any { it.id == target.id })
    }

    @Test
    fun testMarketplaceTabsState() {
        assertEquals(MarketplaceTab.EXPLORE, viewModel.uiState.value.marketplaceTab)
        viewModel.setMarketplaceTab(MarketplaceTab.CATEGORIES)
        assertEquals(MarketplaceTab.CATEGORIES, viewModel.uiState.value.marketplaceTab)
        viewModel.setMarketplaceTab(MarketplaceTab.SAVED)
        assertEquals(MarketplaceTab.SAVED, viewModel.uiState.value.marketplaceTab)
        viewModel.setMarketplaceTab(MarketplaceTab.MY_LISTINGS)
        assertEquals(MarketplaceTab.MY_LISTINGS, viewModel.uiState.value.marketplaceTab)
    }

    @Test
    fun testFilterAndSortState() {
        viewModel.setMarketplaceCategory(MarketplaceCategory.X_RAY)
        assertEquals(MarketplaceCategory.X_RAY, viewModel.uiState.value.selectedMarketplaceCategory)

        viewModel.setMarketplaceConditionFilter(EquipmentCondition.EXCELLENT)
        assertEquals(EquipmentCondition.EXCELLENT, viewModel.uiState.value.selectedMarketplaceCondition)

        viewModel.setMarketplaceSort(MarketplaceSortOption.PRICE_LOW_HIGH)
        assertEquals(MarketplaceSortOption.PRICE_LOW_HIGH, viewModel.uiState.value.selectedMarketplaceSort)

        viewModel.setMarketplaceSellerTypeFilter(SellerType.VERIFIED_VENDOR)
        assertEquals(SellerType.VERIFIED_VENDOR, viewModel.uiState.value.selectedSellerTypeFilter)

        viewModel.setMarketplacePriceRange(1000.0, 5000.0)
        assertEquals(1000.0, viewModel.uiState.value.marketplaceMinPrice)
        assertEquals(5000.0, viewModel.uiState.value.marketplaceMaxPrice)

        viewModel.resetMarketplaceFilters()
        assertEquals(MarketplaceCategory.ALL, viewModel.uiState.value.selectedMarketplaceCategory)
        assertNull(viewModel.uiState.value.selectedMarketplaceCondition)
        assertEquals(MarketplaceSortOption.NEWEST, viewModel.uiState.value.selectedMarketplaceSort)
        assertNull(viewModel.uiState.value.selectedSellerTypeFilter)
        assertNull(viewModel.uiState.value.marketplaceMinPrice)
        assertNull(viewModel.uiState.value.marketplaceMaxPrice)
    }
}
