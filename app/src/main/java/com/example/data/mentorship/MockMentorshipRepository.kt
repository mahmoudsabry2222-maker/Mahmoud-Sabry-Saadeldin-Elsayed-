package com.example.data.mentorship

import com.example.data.MockData
import com.example.models.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class MockMentorshipRepository : MentorshipRepository {

    private val _mentors = MutableStateFlow(createInitialMentors())
    override val mentors: StateFlow<List<MentorProfile>> = _mentors.asStateFlow()

    private val _mentorshipRequests = MutableStateFlow(createInitialRequests())
    override val mentorshipRequests: StateFlow<List<MentorshipRequest>> = _mentorshipRequests.asStateFlow()

    override fun getMentor(id: String): MentorProfile? {
        return _mentors.value.find { it.id == id }
    }

    override fun requestMentorship(
        mentorId: String,
        mentee: User,
        topicArea: MentorshipArea,
        message: String
    ): MentorshipRequest {
        val mentor = getMentor(mentorId)
        val newReq = MentorshipRequest(
            id = "req_${UUID.randomUUID().toString().take(8)}",
            mentorId = mentorId,
            menteeId = mentee.id,
            topicArea = topicArea,
            message = message,
            status = MentorshipRequestStatus.PENDING,
            timestamp = "Just now",
            menteeName = mentee.name,
            mentorName = mentor?.name ?: "Dr. Specialist",
            linkedConversationId = null
        )

        _mentorshipRequests.value = listOf(newReq) + _mentorshipRequests.value
        return newReq
    }

    override fun acceptRequest(requestId: String): MentorshipRequest? {
        var updated: MentorshipRequest? = null
        _mentorshipRequests.value = _mentorshipRequests.value.map { req ->
            if (req.id == requestId) {
                val reqUpdated = req.copy(status = MentorshipRequestStatus.ACCEPTED)
                updated = reqUpdated
                reqUpdated
            } else req
        }

        // Increment active mentees count on mentor profile
        if (updated != null) {
            _mentors.value = _mentors.value.map { mentor ->
                if (mentor.id == updated!!.mentorId) {
                    mentor.copy(activeMenteesCount = mentor.activeMenteesCount + 1)
                } else mentor
            }
        }
        return updated
    }

    override fun rejectRequest(requestId: String): Boolean {
        var found = false
        _mentorshipRequests.value = _mentorshipRequests.value.map { req ->
            if (req.id == requestId) {
                found = true
                req.copy(status = MentorshipRequestStatus.REJECTED)
            } else req
        }
        return found
    }

    override fun cancelRequest(requestId: String): Boolean {
        var found = false
        _mentorshipRequests.value = _mentorshipRequests.value.map { req ->
            if (req.id == requestId) {
                found = true
                req.copy(status = MentorshipRequestStatus.CANCELLED)
            } else req
        }
        return found
    }

    override fun linkConversationToRequest(requestId: String, conversationId: String): Boolean {
        var found = false
        _mentorshipRequests.value = _mentorshipRequests.value.map { req ->
            if (req.id == requestId) {
                found = true
                req.copy(linkedConversationId = conversationId, status = MentorshipRequestStatus.ACTIVE)
            } else req
        }
        return found
    }

    override fun completeMentorship(requestId: String): Boolean {
        var mentorIdToUpdate: String? = null
        _mentorshipRequests.value = _mentorshipRequests.value.map { req ->
            if (req.id == requestId) {
                mentorIdToUpdate = req.mentorId
                req.copy(status = MentorshipRequestStatus.COMPLETED)
            } else req
        }

        if (mentorIdToUpdate != null) {
            _mentors.value = _mentors.value.map { mentor ->
                if (mentor.id == mentorIdToUpdate) {
                    mentor.copy(
                        activeMenteesCount = (mentor.activeMenteesCount - 1).coerceAtLeast(0),
                        completedSessionsCount = mentor.completedSessionsCount + 1
                    )
                } else mentor
            }
            return true
        }
        return false
    }

    override fun searchMentors(
        query: String,
        specialty: String?,
        species: Species?,
        verifiedOnly: Boolean
    ): List<MentorProfile> {
        val q = query.trim().lowercase()
        return _mentors.value.filter { mentor ->
            val matchesQuery = q.isEmpty() ||
                    mentor.name.lowercase().contains(q) ||
                    mentor.specialty.lowercase().contains(q) ||
                    mentor.aboutMentorship.lowercase().contains(q) ||
                    mentor.mentorshipAreas.any { it.displayName.lowercase().contains(q) }

            val matchesSpecialty = specialty == null || mentor.specialty.equals(specialty, ignoreCase = true)
            val matchesSpecies = species == null || mentor.speciesExpertise.contains(species)
            val matchesVerified = !verifiedOnly || mentor.isVerified

            matchesQuery && matchesSpecialty && matchesSpecies && matchesVerified
        }
    }

    companion object {
        fun createInitialMentors(): List<MentorProfile> {
            return listOf(
                MentorProfile(
                    id = "mentor_dr_sara",
                    user = MockData.drSara,
                    specialty = "Feline Medicine & Doppler Ultrasonography",
                    experienceYears = 9,
                    isAvailable = true,
                    isOnline = true,
                    mentorshipAreas = listOf(
                        MentorshipArea.INTERNAL_MEDICINE,
                        MentorshipArea.CLINICAL_PATHOLOGY,
                        MentorshipArea.EMERGENCY_CRITICAL_CARE
                    ),
                    aboutMentorship = "Passionate about empowering young clinicians with ultrasound knobology, chronic feline kidney disease staging (IRIS), and blood smear cytology interpretation.",
                    activeMenteesCount = 3,
                    rating = 4.96,
                    qualifications = listOf(
                        "ISFM Advanced Certificate in Feline Behaviour & Medicine",
                        "Board Certified Veterinary Internist",
                        "Fellow of Veterinary Ultrasound Academy"
                    ),
                    speciesExpertise = listOf(Species.FELINE, Species.CANINE),
                    languages = listOf("English", "Arabic", "French"),
                    isVerified = true,
                    completedSessionsCount = 28
                ),
                MentorProfile(
                    id = "mentor_dr_ahmed",
                    user = MockData.drAhmed,
                    specialty = "Equine Lameness & Colic Surgery",
                    experienceYears = 14,
                    isAvailable = true,
                    isOnline = false,
                    mentorshipAreas = listOf(
                        MentorshipArea.EQUINE_MEDICINE,
                        MentorshipArea.SMALL_ANIMAL_SURGERY,
                        MentorshipArea.CLINIC_MANAGEMENT
                    ),
                    aboutMentorship = "14 years of racetrack and surgical hospital experience. Available for reviewing surgical approaches, equine colic triage, and joint injection techniques.",
                    activeMenteesCount = 2,
                    rating = 4.92,
                    qualifications = listOf(
                        "Diplomate of Equine Surgery",
                        "Certified Veterinary Acupuncturist (CVA)",
                        "Director of Al-Fursan Equine Hospital"
                    ),
                    speciesExpertise = listOf(Species.EQUINE, Species.BOVINE),
                    languages = listOf("English", "Arabic"),
                    isVerified = true,
                    completedSessionsCount = 41
                ),
                MentorProfile(
                    id = "mentor_dr_layla",
                    user = MockData.drLayla,
                    specialty = "Avian, Reptile & Exotic Wildlife Medicine",
                    experienceYears = 7,
                    isAvailable = true,
                    isOnline = true,
                    mentorshipAreas = listOf(
                        MentorshipArea.EXOTICS_AVIAN,
                        MentorshipArea.EMERGENCY_CRITICAL_CARE,
                        MentorshipArea.CLINICAL_PATHOLOGY
                    ),
                    aboutMentorship = "Dedicated to bridging the exotic medicine knowledge gap. Mentoring on avian anesthesia, micro-surgical techniques, and reptile metabolic bone disease protocols.",
                    activeMenteesCount = 4,
                    rating = 4.89,
                    qualifications = listOf(
                        "MSc Exotic Animal Health",
                        "Member of Association of Exotic Mammal Veterinarians (AEMV)",
                        "Wildlife Rescue Consultant"
                    ),
                    speciesExpertise = listOf(Species.AVIAN, Species.EXOTIC),
                    languages = listOf("English", "Arabic"),
                    isVerified = true,
                    completedSessionsCount = 19
                )
            )
        }

        fun createInitialRequests(): List<MentorshipRequest> {
            return listOf(
                MentorshipRequest(
                    id = "req_1",
                    mentorId = "mentor_dr_sara",
                    menteeId = "usr_current",
                    topicArea = MentorshipArea.CLINICAL_PATHOLOGY,
                    message = "Hi Dr. Sara, I would love guidance on identifying toxic neutrophils and platelet clumps in feline thrombocytopenia smears from recent clinic cases.",
                    status = MentorshipRequestStatus.ACTIVE,
                    timestamp = "2 days ago",
                    menteeName = "Dr. Mahmoud Behary",
                    mentorName = "Dr. Sara Al-Mansoor",
                    linkedConversationId = "conv_mentorship_sara"
                ),
                MentorshipRequest(
                    id = "req_2",
                    mentorId = "mentor_dr_ahmed",
                    menteeId = "usr_current",
                    topicArea = MentorshipArea.EQUINE_MEDICINE,
                    message = "Seeking case consultation regarding proximal suspensory desmitis treatment options (extracorporeal shockwave vs PRP).",
                    status = MentorshipRequestStatus.PENDING,
                    timestamp = "Yesterday",
                    menteeName = "Dr. Mahmoud Behary",
                    mentorName = "Dr. Ahmed Hassan"
                )
            )
        }
    }
}
