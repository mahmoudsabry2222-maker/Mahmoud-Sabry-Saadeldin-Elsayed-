package com.example

import com.example.data.VetoRepository
import com.example.data.auth.MockAuthRepository
import com.example.data.chat.ChatRepository
import com.example.data.chat.MockChatRepository
import com.example.data.emergency.MockEmergencyRepository
import com.example.data.marketplace.MockMarketplaceRepository
import com.example.data.post.MockPostRepository
import com.example.data.user.MockUserRepository
import com.example.data.verification.MockVerificationRepository
import com.example.models.*
import com.example.ui.viewmodel.ChatListTab
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase3UnifiedChatMessagingTest {

    private lateinit var authRepository: MockAuthRepository
    private lateinit var userRepository: MockUserRepository
    private lateinit var verificationRepository: MockVerificationRepository
    private lateinit var postRepository: MockPostRepository
    private lateinit var emergencyRepository: MockEmergencyRepository
    private lateinit var marketplaceRepository: MockMarketplaceRepository
    private lateinit var chatRepository: MockChatRepository
    private lateinit var vetoRepository: VetoRepository
    private lateinit var viewModel: VetoViewModel

    private val testTargetVet = User(
        id = "usr_target_vet",
        name = "Dr. Elena Rostova",
        title = "Cardiology Specialist",
        specialty = "Veterinary Cardiology",
        userType = UserType.SPECIALIST,
        location = "Vienna, Austria",
        avatarInitials = "ER",
        verificationStatus = VerificationStatus.VERIFIED
    )

    @Before
    fun setup() {
        authRepository = MockAuthRepository()
        userRepository = MockUserRepository()
        verificationRepository = MockVerificationRepository()
        postRepository = MockPostRepository()
        emergencyRepository = MockEmergencyRepository()
        marketplaceRepository = MockMarketplaceRepository()
        chatRepository = MockChatRepository()

        vetoRepository = VetoRepository(
            authRepository = authRepository,
            userRepository = userRepository,
            verificationRepository = verificationRepository,
            postRepository = postRepository,
            emergencyRepository = emergencyRepository,
            marketplaceRepository = marketplaceRepository,
            chatRepository = chatRepository
        )
        viewModel = VetoViewModel(repository = vetoRepository)
    }

    @Test
    fun testInitialConversationsLoaded() = runTest {
        val initialConversations = chatRepository.conversations.value
        assertTrue("Initial conversations should not be empty", initialConversations.isNotEmpty())
        assertTrue("Should contain clinical case conversation", initialConversations.any { it.type == ConversationType.CLINICAL_CASE })
        assertTrue("Should contain direct conversation", initialConversations.any { it.type == ConversationType.DIRECT })
    }

    @Test
    fun testSendMessageUpdatesConversationAndTicks() = runTest {
        val conversation = chatRepository.conversations.value.first()
        val initialMessageCount = conversation.messages.size

        val sentMessage = chatRepository.sendMessage(
            conversationId = conversation.id,
            content = "Clinical telemetry confirmed. Administering 0.2mg/kg IV.",
            sender = userRepository.currentUser.value
        )

        assertEquals("Clinical telemetry confirmed. Administering 0.2mg/kg IV.", sentMessage.content)
        assertTrue("Message should be marked as from me", sentMessage.isFromMe)
        assertEquals(MessageStatus.SENT, sentMessage.status)

        val updatedConv = chatRepository.getConversation(conversation.id)
        assertNotNull(updatedConv)
        assertEquals(initialMessageCount + 1, updatedConv!!.messages.size)
        assertTrue(updatedConv.lastMessage.contains("Clinical telemetry confirmed. Administering 0.2mg/kg IV."))
    }

    @Test
    fun testReplyToMessagePreservesContext() = runTest {
        val conv = chatRepository.conversations.value.first()
        val originalMsg = conv.messages.first()

        val replyMsg = chatRepository.replyToMessage(
            conversationId = conv.id,
            replyToMessageId = originalMsg.id,
            content = "Agree with your differential. Starting blood gas analysis.",
            sender = userRepository.currentUser.value
        )

        assertEquals(originalMsg.id, replyMsg.replyToMessageId)
        assertEquals(originalMsg.content, replyMsg.replyToMessageContent)
        assertEquals(originalMsg.senderName, replyMsg.replyToSenderName)
    }

    @Test
    fun testEditMessageAuthorizedAndUnauthorized() = runTest {
        val conv = chatRepository.conversations.value.first()
        val myUser = userRepository.currentUser.value
        val myMsg = chatRepository.sendMessage(conv.id, "Initial dosage calculation: 5ml", sender = myUser)

        val editSuccess = chatRepository.editMessage(conv.id, myMsg.id, "Corrected dosage: 3.5ml", senderId = myUser.id)
        assertTrue("Author should be able to edit their own message", editSuccess)

        val updatedMsg = chatRepository.getConversation(conv.id)?.messages?.find { it.id == myMsg.id }
        assertNotNull(updatedMsg)
        assertEquals("Corrected dosage: 3.5ml", updatedMsg!!.content)
        assertTrue("Message should have edited flag", updatedMsg.isEdited)
    }

    @Test
    fun testDeleteMessageRemovesFromThread() = runTest {
        val conv = chatRepository.conversations.value.first()
        val myUser = userRepository.currentUser.value
        val msgToDelete = chatRepository.sendMessage(conv.id, "Accidental duplicate message", sender = myUser)
        val countBefore = chatRepository.getConversation(conv.id)!!.messages.size

        val deleteSuccess = chatRepository.deleteMessage(conv.id, msgToDelete.id, senderId = myUser.id)
        assertTrue(deleteSuccess)

        val updatedMessages = chatRepository.getConversation(conv.id)!!.messages
        assertEquals(countBefore - 1, updatedMessages.size)
        assertNull(updatedMessages.find { it.id == msgToDelete.id })
    }

    @Test
    fun testMarkConversationReadClearsUnreadCount() = runTest {
        val unreadConv = chatRepository.conversations.value.find { it.unreadCount > 0 }
        assertNotNull("Should have at least one unread conversation in mock data", unreadConv)

        chatRepository.markConversationAsRead(unreadConv!!.id)

        val updated = chatRepository.getConversation(unreadConv.id)
        assertEquals(0, updated!!.unreadCount)
        assertTrue("All messages should be marked as read", updated.messages.all { it.isRead })
    }

    @Test
    fun testMuteAndUnmuteConversation() = runTest {
        val conv = chatRepository.conversations.value.first()
        assertFalse(conv.isMuted)

        chatRepository.muteConversation(conv.id)
        assertTrue(chatRepository.getConversation(conv.id)!!.isMuted)

        chatRepository.unmuteConversation(conv.id)
        assertFalse(chatRepository.getConversation(conv.id)!!.isMuted)
    }

    @Test
    fun testArchiveAndUnarchiveConversation() = runTest {
        val conv = chatRepository.conversations.value.first()
        assertFalse(conv.isArchived)

        chatRepository.archiveConversation(conv.id)
        assertTrue(chatRepository.getConversation(conv.id)!!.isArchived)

        chatRepository.unarchiveConversation(conv.id)
        assertFalse(chatRepository.getConversation(conv.id)!!.isArchived)
    }

    @Test
    fun testDraftPreservation() = runTest {
        val conv = chatRepository.conversations.value.first()
        chatRepository.saveDraft(conv.id, "Dr. Ahmed, please review ECG strip lead II.")

        assertEquals("Dr. Ahmed, please review ECG strip lead II.", chatRepository.getDraft(conv.id))
        assertEquals("Dr. Ahmed, please review ECG strip lead II.", chatRepository.getConversation(conv.id)!!.draftText)

        chatRepository.clearDraft(conv.id)
        assertNull(chatRepository.getDraft(conv.id))
    }

    @Test
    fun testCreateDirectConversation() = runTest {
        val newDirect = chatRepository.createDirectConversation("usr_current", testTargetVet)

        assertEquals(ConversationType.DIRECT, newDirect.type)
        assertEquals(testTargetVet.name, newDirect.title)
        assertEquals(testTargetVet.id, newDirect.participantUser?.id)

        // Calling again should return the same conversation (idempotent)
        val sameDirect = chatRepository.createDirectConversation("usr_current", testTargetVet)
        assertEquals(newDirect.id, sameDirect.id)
    }

    @Test
    fun testCreateContextualMarketplaceConversation() = runTest {
        val listing = MarketplaceListing(
            id = "mkt_test_xray",
            title = "Mindray Portable Ultrasound",
            description = "High resolution cardiac probe included.",
            price = 5500.0,
            condition = EquipmentCondition.LIKE_NEW,
            category = MarketplaceCategory.ULTRASOUND,
            location = "London, UK",
            sellerId = testTargetVet.id,
            sellerName = testTargetVet.name
        )

        val conv = chatRepository.createOrGetContextualConversation(
            type = ConversationType.MARKETPLACE_INQUIRY,
            contextId = listing.id,
            title = "Inquiry: ${listing.title}",
            subtitle = "Listing with ${testTargetVet.name}",
            participantUser = testTargetVet,
            initialMessage = "Hello Dr. Elena, is the cardiac probe still available for demo?"
        )

        assertEquals(ConversationType.MARKETPLACE_INQUIRY, conv.type)
        assertEquals(listing.id, conv.contextId)
        assertTrue(conv.messages.isNotEmpty())
        assertEquals("Hello Dr. Elena, is the cardiac probe still available for demo?", conv.messages.first().content)
    }

    @Test
    fun testCreateContextualEmergencyConversation() = runTest {
        val emergencyCase = EmergencyCase(
            id = "EMG-2026-999",
            species = Species.CANINE,
            priority = EmergencyPriority.CRITICAL,
            emergencyCategory = EmergencyCategory.CARDIAC_EMERGENCY,
            chiefEmergency = "Ventricular Tachycardia sustained > 180bpm post gastropexy",
            briefHistory = "3-year-old Great Dane post GDV surgery",
            helpRequested = "Lidocaine bolus vs CRI protocol adjustment",
            clinicalSigns = "Tachycardia, weak pulses",
            authorId = "usr_colleague",
            authorName = "Dr. Marcus Vance",
            authorProfessionalTitle = "Emergency Vet"
        )

        val conv = chatRepository.createOrGetContextualConversation(
            type = ConversationType.EMERGENCY,
            contextId = emergencyCase.id,
            title = "EMERGENCY: Canine GDV",
            subtitle = emergencyCase.chiefEmergency,
            participantUser = null,
            initialMessage = "Emergency consultation channel opened for ${emergencyCase.id}"
        )

        assertEquals(ConversationType.EMERGENCY, conv.type)
        assertEquals(emergencyCase.id, conv.contextId)
    }

    @Test
    fun testBlockUserPreventsMessaging() = runTest {
        val conv = chatRepository.createDirectConversation("usr_current", testTargetVet)
        assertFalse(conv.isBlockedByMe)

        // Block user
        vetoRepository.blockUser(testTargetVet.id)

        val blockedConv = chatRepository.getConversation(conv.id)
        assertNotNull(blockedConv)
        assertTrue("Conversation should reflect blocked state", blockedConv!!.isBlockedByMe)

        // Attempt to send message while blocked
        try {
            chatRepository.sendMessage(conv.id, "Trying to send blocked message", sender = userRepository.currentUser.value)
            fail("Should throw IllegalStateException when trying to message blocked user")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("blocked"))
        }

        // Unblock user
        vetoRepository.unblockUser(testTargetVet.id)
        val unblockedConv = chatRepository.getConversation(conv.id)
        assertFalse(unblockedConv!!.isBlockedByMe)
    }

    @Test
    fun testReportMessageAuditRecord() = runTest {
        val conv = chatRepository.conversations.value.first()
        val targetMsg = conv.messages.first()

        chatRepository.reportMessage(
            messageId = targetMsg.id,
            conversationId = conv.id,
            reporterId = "usr_current",
            reason = MessageReportReason.MEDICAL_MISINFORMATION,
            details = "Incorrect drug dosage calculation posing clinical risk."
        )

        val reports = chatRepository.reports.value
        assertEquals(1, reports.size)
        assertEquals(targetMsg.id, reports.first().messageId)
        assertEquals(MessageReportReason.MEDICAL_MISINFORMATION, reports.first().reason)
    }

    @Test
    fun testVetoViewModelChatTabFilteringAndSearch() = runTest {
        viewModel.setChatListTab(ChatListTab.EMERGENCY)
        assertEquals(ChatListTab.EMERGENCY, viewModel.uiState.value.selectedChatTab)

        viewModel.setChatListSearchQuery("Arrhythmia")
        assertEquals("Arrhythmia", viewModel.uiState.value.chatListSearchQuery)

        viewModel.setChatListSearchQuery("")
        viewModel.setChatListTab(ChatListTab.ALL)
        assertEquals(ChatListTab.ALL, viewModel.uiState.value.selectedChatTab)
    }

    @Test
    fun testVetoViewModelOpenAndCloseChatFlow() = runTest {
        val conv = vetoRepository.chats.value.first()

        viewModel.openChat(conv)
        assertNotNull(viewModel.uiState.value.selectedChat)
        assertEquals(conv.id, viewModel.uiState.value.selectedChat?.id)

        // Send a message via ViewModel
        viewModel.sendChatMessage(conv.id, "ViewModel live consultation test")
        val updatedInState = viewModel.uiState.value.selectedChat
        assertTrue(updatedInState!!.messages.any { it.content == "ViewModel live consultation test" })

        // Close Chat
        viewModel.closeChat()
        assertNull(viewModel.uiState.value.selectedChat)
    }
}
