package com.example.data.mentorship

import com.example.models.*
import kotlinx.coroutines.flow.StateFlow

interface MentorshipRepository {
    val mentors: StateFlow<List<MentorProfile>>
    val mentorshipRequests: StateFlow<List<MentorshipRequest>>

    fun getMentor(id: String): MentorProfile?
    fun requestMentorship(mentorId: String, mentee: User, topicArea: MentorshipArea, message: String): MentorshipRequest
    fun acceptRequest(requestId: String): MentorshipRequest?
    fun rejectRequest(requestId: String): Boolean
    fun cancelRequest(requestId: String): Boolean
    fun linkConversationToRequest(requestId: String, conversationId: String): Boolean
    fun completeMentorship(requestId: String): Boolean
    fun searchMentors(
        query: String = "",
        specialty: String? = null,
        species: Species? = null,
        verifiedOnly: Boolean = false
    ): List<MentorProfile>
}
