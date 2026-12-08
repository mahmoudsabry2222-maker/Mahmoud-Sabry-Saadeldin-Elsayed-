package com.example.data.remote.mappers

import com.example.data.remote.dto.*
import com.example.models.*

/**
 * Clean bidirectional domain-to-remote mappers ensuring complete isolation between
 * persistence DTO schemas and Jetpack Compose domain models.
 */
object EntityMappers {

    // --- USER MAPPERS ---
    fun toDomain(dto: UserDto): User {
        val rawUserType = dto.professionalType?.takeIf { it.isNotBlank() } ?: dto.role
        val userType = try {
            UserType.valueOf(rawUserType.trim().uppercase())
        } catch (_: Exception) {
            UserType.VETERINARIAN
        }

        val docVerification = when {
            dto.verified -> DocumentVerificationStatus.APPROVED
            dto.documentVerificationStatus.equals("APPROVED", ignoreCase = true) -> DocumentVerificationStatus.APPROVED
            dto.documentVerificationStatus.equals("PENDING", ignoreCase = true) -> DocumentVerificationStatus.PENDING
            dto.documentVerificationStatus.equals("REJECTED", ignoreCase = true) -> DocumentVerificationStatus.REJECTED
            dto.documentVerificationStatus.equals("NEEDS_RESUBMISSION", ignoreCase = true) -> DocumentVerificationStatus.NEEDS_RESUBMISSION
            dto.verificationStatus.equals("VERIFIED", ignoreCase = true) -> DocumentVerificationStatus.APPROVED
            dto.verificationStatus.equals("PENDING", ignoreCase = true) -> DocumentVerificationStatus.PENDING
            dto.verificationStatus.equals("REJECTED", ignoreCase = true) -> DocumentVerificationStatus.REJECTED
            else -> DocumentVerificationStatus.NOT_SUBMITTED
        }

        val verification = when (docVerification) {
            DocumentVerificationStatus.APPROVED -> VerificationStatus.VERIFIED
            DocumentVerificationStatus.PENDING -> VerificationStatus.PENDING
            DocumentVerificationStatus.REJECTED,
            DocumentVerificationStatus.NEEDS_RESUBMISSION -> VerificationStatus.REJECTED
            DocumentVerificationStatus.NOT_SUBMITTED -> VerificationStatus.UNVERIFIED
        }

        val resolvedAppRole = try {
            val raw = dto.appRole?.takeIf { it.isNotBlank() } ?: dto.role
            AppRole.valueOf(raw.trim().uppercase())
        } catch (_: Exception) {
            userType.toDefaultAppRole()
        }

        val resolvedAccountStatus = try {
            AccountStatus.valueOf(dto.accountStatus.trim().uppercase())
        } catch (_: Exception) {
            AccountStatus.ACTIVE
        }

        val badgeTypes = dto.badges.mapNotNull { badgeStr ->
            try {
                BadgeType.valueOf(badgeStr.trim().uppercase())
            } catch (_: Exception) {
                null
            }
        }

        val mappedProfessionalBadges = dto.professionalBadges.map { toDomain(it) }
        val activeSpecialties = if (dto.verifiedSpecialties.isNotEmpty()) {
            dto.verifiedSpecialties
        } else {
            BadgeSanitizer.deriveVerifiedSpecialties(mappedProfessionalBadges)
        }

        return User(
            id = dto.id,
            name = dto.name,
            title = dto.title,
            specialty = dto.specialty?.takeIf { it.isNotBlank() } ?: "General Practice",
            userType = userType,
            clinicName = dto.clinicAffiliation,
            location = dto.location.ifBlank { "Global Veterinary Network" },
            email = dto.email,
            avatarUrl = dto.avatarUrl,
            profilePhotoPath = dto.profilePhotoPath,
            avatarInitials = if (dto.name.isNotBlank()) dto.name.take(2).uppercase() else "VT",
            verificationStatus = verification,
            bio = dto.bio,
            experienceYears = dto.yearsExperience,
            education = dto.education.joinToString(", "),
            certifications = dto.certifications,
            languages = dto.languages,
            badges = if (badgeTypes.isNotEmpty()) badgeTypes else if (verification == VerificationStatus.VERIFIED) listOf(BadgeType.VERIFIED_VET) else emptyList(),
            stats = UserStats(
                postsCount = dto.totalCasesShared,
                casesCount = dto.totalConsultationsGiven,
                helpfulAnswers = dto.endorsementCount,
                reputationPoints = dto.cpdPoints
            ),
            appRole = resolvedAppRole,
            documentVerificationStatus = docVerification,
            accountStatus = resolvedAccountStatus,
            suspensionReason = dto.suspensionReason,
            isBadgeReviewerClaim = dto.isBadgeReviewerClaim,
            isDistinguishedCommitteeClaim = dto.isDistinguishedCommitteeClaim,
            appointedByUid = dto.appointedByUid,
            appointedByEmail = dto.appointedByEmail,
            appointedAtMillis = dto.appointedAtMillis,
            staffStatus = dto.staffStatus,
            professionalBadges = mappedProfessionalBadges,
            verifiedSpecialties = activeSpecialties
        )
    }

    fun toDto(user: User): UserDto {
        val publicBadges = BadgeSanitizer.filterActivePublicBadges(user.professionalBadges)
        return UserDto(
            id = user.id,
            name = user.name,
            title = user.title,
            email = user.email,
            role = user.userType.name,
            verified = user.verificationStatus == VerificationStatus.VERIFIED,
            specialty = user.specialty,
            avatarUrl = user.avatarUrl,
            profilePhotoPath = user.profilePhotoPath,
            clinicAffiliation = user.clinicName,
            yearsExperience = user.experienceYears,
            bio = user.bio,
            location = user.location,
            education = listOf(user.education).filter { it.isNotBlank() },
            certifications = user.certifications,
            languages = user.languages,
            badges = user.badges.map { it.name },
            totalCasesShared = user.stats.postsCount,
            totalConsultationsGiven = user.stats.casesCount,
            endorsementCount = user.stats.helpfulAnswers,
            cpdPoints = user.stats.reputationPoints,
            verificationStatus = user.verificationStatus.name,
            appRole = user.appRole.name,
            documentVerificationStatus = user.documentVerificationStatus.name,
            accountStatus = user.accountStatus.name,
            suspensionReason = user.suspensionReason,
            appointedByUid = user.appointedByUid,
            appointedByEmail = user.appointedByEmail,
            appointedAtMillis = user.appointedAtMillis,
            staffStatus = user.staffStatus,
            professionalType = user.userType.name,
            isBadgeReviewerClaim = user.isBadgeReviewerClaim,
            isDistinguishedCommitteeClaim = user.isDistinguishedCommitteeClaim,
            professionalBadges = publicBadges.map { toDto(it) },
            verifiedSpecialties = BadgeSanitizer.deriveVerifiedSpecialties(publicBadges)
        )
    }

    fun toDomain(dto: ProfessionalBadgeDto): ProfessionalBadge {
        val badgeType = ProfessionalBadgeType.fromRaw(dto.type) ?: ProfessionalBadgeType.VERIFIED_VETERINARIAN
        return ProfessionalBadge(
            badgeId = dto.badgeId,
            type = badgeType,
            publicTitleEn = dto.publicTitleEn.ifBlank { badgeType.titleEn },
            publicTitleAr = dto.publicTitleAr.ifBlank { badgeType.titleAr },
            status = ProfessionalBadgeStatus.fromRaw(dto.status),
            issuingAuthorityOrInstitution = dto.issuingAuthorityOrInstitution,
            verifiedSpecialty = dto.verifiedSpecialty,
            faculty = dto.faculty,
            department = dto.department,
            academicPosition = dto.academicPosition,
            criteria = dto.criteria,
            decisionRationale = dto.decisionRationale,
            issuedAtMillis = dto.issuedAtMillis,
            expiresAtMillis = dto.expiresAtMillis,
            lastReverifiedAtMillis = dto.lastReverifiedAtMillis,
            nextReverificationAtMillis = dto.nextReverificationAtMillis,
            reviewerUid = dto.reviewerUid,
            auditHistoryCount = dto.auditHistoryCount
        )
    }

    fun toDto(badge: ProfessionalBadge): ProfessionalBadgeDto {
        return ProfessionalBadgeDto(
            badgeId = badge.badgeId,
            type = badge.type.name,
            publicTitleEn = badge.publicTitleEn,
            publicTitleAr = badge.publicTitleAr,
            status = badge.status.name,
            issuingAuthorityOrInstitution = badge.issuingAuthorityOrInstitution,
            verifiedSpecialty = badge.verifiedSpecialty,
            faculty = badge.faculty,
            department = badge.department,
            academicPosition = badge.academicPosition,
            criteria = badge.criteria,
            decisionRationale = badge.decisionRationale,
            issuedAtMillis = badge.issuedAtMillis,
            expiresAtMillis = badge.expiresAtMillis,
            lastReverifiedAtMillis = badge.lastReverifiedAtMillis,
            nextReverificationAtMillis = badge.nextReverificationAtMillis,
            reviewerUid = badge.reviewerUid,
            auditHistoryCount = badge.auditHistoryCount
        )
    }

    fun toDomain(dto: PublicBadgeProfileDto): PublicBadgeProfile {
        val vStatus = try {
            VerificationStatus.valueOf(dto.verificationStatus.trim().uppercase())
        } catch (_: Exception) {
            VerificationStatus.UNVERIFIED
        }
        val activeBadges = BadgeSanitizer.filterActivePublicBadges(dto.badges.map { toDomain(it) })
        return PublicBadgeProfile(
            uid = dto.uid,
            name = dto.name,
            title = dto.title,
            specialty = dto.specialty,
            avatarUrl = dto.avatarUrl,
            verificationStatus = vStatus,
            badges = activeBadges,
            verifiedSpecialties = dto.verifiedSpecialties.ifEmpty {
                BadgeSanitizer.deriveVerifiedSpecialties(activeBadges)
            },
            updatedAtMillis = dto.updatedAtMillis
        )
    }

    // --- POST MAPPERS ---
    fun toDomain(dto: PostDto, authorUser: User? = null, currentUserId: String = ""): Post {
        val pType = try {
            PostType.valueOf(dto.type)
        } catch (_: Exception) {
            PostType.TEXT
        }

        val author = authorUser ?: User(
            id = dto.authorId,
            name = dto.authorName,
            title = dto.authorTitle,
            specialty = dto.authorSpecialty ?: "General Practice",
            avatarUrl = dto.authorAvatarUrl,
            verificationStatus = if (dto.authorVerified) VerificationStatus.VERIFIED else VerificationStatus.UNVERIFIED,
            professionalBadges = BadgeSanitizer.filterActivePublicBadges(dto.authorBadges.map { toDomain(it) })
        )

        val pollOptions = dto.pollOptions.mapIndexed { idx, optText ->
            val votes = dto.pollVotes.getOrNull(idx) ?: 0
            val isMyVote = if (currentUserId.isNotBlank()) {
                dto.pollVoterIds[currentUserId] == idx
            } else {
                dto.userPollVote == idx
            }
            PollOption(
                id = "opt_$idx",
                text = optText,
                votesCount = votes,
                isVotedByMe = isMyVote
            )
        }

        val references = dto.references.map { toDomain(it) }
        val resolvedLiked = if (currentUserId.isNotBlank()) {
            dto.likedByUserIds.contains(currentUserId)
        } else {
            dto.isLiked
        }
        val resolvedSaved = if (currentUserId.isNotBlank()) {
            dto.savedByUserIds.contains(currentUserId)
        } else {
            dto.isSaved
        }

        val resolvedSpecies = dto.species?.let { raw ->
            Species.values().firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }
        val resolvedCategory = when (pType) {
            PostType.CLINICAL_DISCUSSION -> PostCategory.CLINICAL.displayName
            PostType.EDUCATIONAL -> PostCategory.EDUCATIONAL.displayName
            PostType.QUESTION -> PostCategory.QUESTION.displayName
            PostType.RESEARCH_DISCUSSION -> PostCategory.RESEARCH.displayName
            PostType.ANNOUNCEMENT -> PostCategory.ANNOUNCEMENT.displayName
            else -> PostCategory.GENERAL.displayName
        }

        return Post(
            id = dto.id,
            author = author,
            timestamp = dto.timestamp,
            title = dto.title ?: "",
            content = dto.content,
            postType = pType,
            hashtags = dto.tags,
            category = resolvedCategory,
            images = dto.imageUrls,
            imageUrl = dto.imageUrls.firstOrNull(),
            likesCount = dto.likesCount,
            commentsCount = dto.commentsCount,
            sharesCount = dto.sharesCount,
            savesCount = dto.savedCount,
            isLiked = resolvedLiked,
            isSaved = resolvedSaved,
            isReported = dto.isReported,
            pollOptions = pollOptions,
            references = references,
            species = resolvedSpecies,
            patientAge = dto.patientAge,
            patientBreed = dto.patientBreed,
            urgencyLevel = dto.urgencyLevel,
            createdAtMillis = dto.createdAtMillis
        )
    }

    fun toDto(post: Post): PostDto {
        return PostDto(
            id = post.id,
            authorId = post.author.id,
            authorName = post.author.name,
            authorTitle = post.author.title,
            authorAvatarUrl = post.author.avatarUrl,
            authorSpecialty = post.author.specialty,
            authorVerified = post.author.verificationStatus == VerificationStatus.VERIFIED,
            timestamp = post.timestamp,
            content = post.content,
            type = post.postType.name,
            title = post.title,
            species = post.species?.name,
            patientAge = post.patientAge,
            patientBreed = post.patientBreed,
            tags = post.hashtags,
            imageUrls = post.images.ifEmpty { listOfNotNull(post.imageUrl) },
            likesCount = post.likesCount,
            commentsCount = post.commentsCount,
            sharesCount = post.sharesCount,
            savedCount = post.savesCount,
            isLiked = post.isLiked,
            isSaved = post.isSaved,
            urgencyLevel = post.urgencyLevel,
            isReported = post.isReported,
            pollOptions = post.pollOptions.map { it.text },
            pollVotes = post.pollOptions.map { it.votesCount },
            userPollVote = post.pollOptions.indexOfFirst { it.isVotedByMe }.takeIf { it >= 0 },
            pollVoterIds = emptyMap(),
            references = post.references.map { toDto(it) },
            authorBadges = BadgeSanitizer.filterActivePublicBadges(post.author.activeProfessionalBadges()).map { toDto(it) },
            createdAtMillis = if (post.createdAtMillis > 0L) post.createdAtMillis else System.currentTimeMillis()
        )
    }

    // --- REFERENCE MAPPERS ---
    fun toDomain(dto: ReferenceDto): Reference {
        return Reference(
            id = dto.id,
            title = dto.title,
            authors = dto.authors,
            journalOrBook = dto.journalOrSource,
            publicationYear = dto.year,
            doi = dto.doiOrUrl,
            url = dto.doiOrUrl
        )
    }

    fun toDto(ref: Reference): ReferenceDto {
        return ReferenceDto(
            id = ref.id,
            title = ref.title,
            authors = ref.authors,
            journalOrSource = ref.journalOrBook,
            year = ref.publicationYear,
            doiOrUrl = ref.doi ?: ref.url,
            citationText = "${ref.authors} (${ref.publicationYear}). ${ref.title}. ${ref.journalOrBook}."
        )
    }

    // --- CHAT MESSAGE MAPPERS ---
    fun toDomain(dto: ChatMessageDto, currentUserId: String = ""): Message {
        val mStatus = try {
            MessageStatus.valueOf(dto.status)
        } catch (_: Exception) {
            MessageStatus.SENT
        }

        val mType = try {
            MessageType.valueOf(dto.type)
        } catch (_: Exception) {
            MessageType.TEXT
        }

        val vStatus = try {
            VerificationStatus.valueOf(dto.senderVerificationStatus)
        } catch (_: Exception) {
            VerificationStatus.UNVERIFIED
        }

        val resolvedFromMe = if (currentUserId.isNotBlank()) {
            dto.senderId == currentUserId
        } else {
            dto.isFromMe
        }

        return Message(
            id = dto.id,
            conversationId = dto.conversationId,
            senderId = dto.senderId,
            senderName = dto.senderName,
            content = dto.content,
            timestamp = dto.timestamp,
            isFromMe = resolvedFromMe,
            isRead = dto.isRead,
            senderVerificationStatus = vStatus,
            type = mType,
            mediaReferences = dto.mediaReferences,
            replyToMessageId = dto.replyToMessageId,
            replyToMessageContent = dto.replyToMessageContent,
            replyToSenderName = dto.replyToSenderName,
            createdAt = dto.createdAt,
            status = mStatus,
            isEdited = dto.isEdited,
            editedAt = dto.editedAt,
            reactions = dto.reactions,
            contextReferenceId = dto.contextReferenceId,
            contextReferenceTitle = dto.contextReferenceTitle
        )
    }

    fun toDto(msg: Message): ChatMessageDto {
        return ChatMessageDto(
            id = msg.id,
            conversationId = msg.conversationId,
            senderId = msg.senderId,
            senderName = msg.senderName,
            content = msg.content,
            timestamp = msg.timestamp,
            isFromMe = msg.isFromMe,
            isRead = msg.isRead,
            senderVerificationStatus = msg.senderVerificationStatus.name,
            type = msg.type.name,
            mediaReferences = msg.mediaReferences,
            replyToMessageId = msg.replyToMessageId,
            replyToMessageContent = msg.replyToMessageContent,
            replyToSenderName = msg.replyToSenderName,
            createdAt = msg.createdAt,
            status = msg.status.name,
            isEdited = msg.isEdited,
            editedAt = msg.editedAt,
            reactions = msg.reactions,
            contextReferenceId = msg.contextReferenceId,
            contextReferenceTitle = msg.contextReferenceTitle
        )
    }

    // --- MARKETPLACE LISTING MAPPERS ---
    fun toDomain(dto: MarketplaceListingDto, currentUserId: String = ""): MarketplaceListing {
        val cat = try {
            MarketplaceCategory.valueOf(dto.category)
        } catch (_: Exception) {
            MarketplaceCategory.OTHER
        }

        val cond = try {
            EquipmentCondition.valueOf(dto.condition)
        } catch (_: Exception) {
            EquipmentCondition.GOOD
        }

        val stat = try {
            ListingStatus.valueOf(dto.status)
        } catch (_: Exception) {
            ListingStatus.ACTIVE
        }

        val sType = try {
            SellerType.valueOf(dto.sellerType)
        } catch (_: Exception) {
            SellerType.VETERINARIAN
        }

        val sVerif = try {
            VerificationStatus.valueOf(dto.sellerVerificationStatus)
        } catch (_: Exception) {
            VerificationStatus.UNVERIFIED
        }

        val resolvedSaved = if (currentUserId.isNotBlank()) {
            dto.savedByUserIds.contains(currentUserId)
        } else {
            dto.isSaved
        }

        return MarketplaceListing(
            id = dto.id,
            sellerId = dto.sellerId,
            sellerName = dto.sellerName,
            sellerType = sType,
            sellerVerificationStatus = sVerif,
            title = dto.title,
            description = dto.description,
            price = dto.price,
            currency = com.example.core.util.CurrencyFormatter.normalizeCurrencyCode(dto.currency),
            isNegotiable = dto.isNegotiable,
            isPriceOnRequest = dto.isPriceOnRequest,
            category = cat,
            condition = cond,
            brand = dto.brand,
            model = dto.model,
            manufacturingYear = dto.manufacturingYear,
            location = dto.location,
            images = dto.images,
            createdAt = dto.createdAt,
            updatedAt = dto.updatedAt,
            status = stat,
            viewsCount = dto.viewsCount,
            savesCount = dto.savesCount,
            inquiryCount = dto.inquiryCount,
            isSaved = resolvedSaved
        )
    }

    fun toDto(listing: MarketplaceListing): MarketplaceListingDto {
        return MarketplaceListingDto(
            id = listing.id,
            sellerId = listing.sellerId,
            sellerName = listing.sellerName,
            sellerType = listing.sellerType.name,
            sellerVerificationStatus = listing.sellerVerificationStatus.name,
            title = listing.title,
            description = listing.description,
            price = listing.price,
            currency = listing.currency,
            isNegotiable = listing.isNegotiable,
            isPriceOnRequest = listing.isPriceOnRequest,
            category = listing.category.name,
            condition = listing.condition.name,
            brand = listing.brand,
            model = listing.model,
            manufacturingYear = listing.manufacturingYear,
            location = listing.location,
            images = listing.images,
            createdAt = listing.createdAt,
            updatedAt = listing.updatedAt,
            status = listing.status.name,
            viewsCount = listing.viewsCount,
            savesCount = listing.savesCount,
            inquiryCount = listing.inquiryCount,
            isSaved = listing.isSaved
        )
    }

    // --- EMERGENCY CASE MAPPERS ---
    fun toDomain(dto: EmergencyCaseDto, currentUserId: String = ""): EmergencyCase {
        val priority = try {
            EmergencyPriority.valueOf(dto.priority)
        } catch (_: Exception) {
            EmergencyPriority.CRITICAL
        }

        val status = try {
            EmergencyStatus.valueOf(dto.status)
        } catch (_: Exception) {
            EmergencyStatus.ACTIVE
        }

        val species = try {
            Species.valueOf(dto.species)
        } catch (_: Exception) {
            Species.CANINE
        }

        val category = try {
            EmergencyCategory.valueOf(dto.emergencyCategory)
        } catch (_: Exception) {
            EmergencyCategory.TRAUMA
        }

        val authorVerif = try {
            VerificationStatus.valueOf(dto.authorVerificationStatus)
        } catch (_: Exception) {
            VerificationStatus.VERIFIED
        }

        val redFlags = dto.redFlags.mapNotNull { rfName ->
            try {
                EmergencyRedFlag.valueOf(rfName)
            } catch (_: Exception) {
                null
            }
        }

        val timelineEvents = dto.timeline.map { tDto ->
            val eventType = try {
                EmergencyTimelineEventType.valueOf(tDto.type)
            } catch (_: Exception) {
                EmergencyTimelineEventType.CLINICAL_UPDATE
            }

            EmergencyTimelineEvent(
                id = tDto.id,
                caseId = tDto.caseId,
                type = eventType,
                title = tDto.title,
                description = tDto.description,
                timestamp = tDto.timestamp,
                performedBy = tDto.performedBy
            )
        }

        return EmergencyCase(
            id = dto.id,
            authorId = dto.authorId,
            authorName = dto.authorName,
            authorProfessionalTitle = dto.authorProfessionalTitle,
            authorVerificationStatus = authorVerif,
            authorAvatarInitials = dto.authorAvatarInitials,
            authorLocation = dto.authorLocation,
            createdAt = dto.createdAt,
            updatedAt = dto.updatedAt,
            status = status,
            priority = priority,
            species = species,
            breed = dto.breed,
            age = dto.age,
            weight = dto.weight,
            sex = dto.sex,
            chiefEmergency = dto.chiefEmergency,
            emergencyCategory = category,
            briefHistory = dto.briefHistory,
            clinicalSigns = dto.clinicalSigns,
            currentMedications = dto.currentMedications,
            allergies = dto.allergies,
            temperature = dto.temperature,
            heartRate = dto.heartRate,
            respiratoryRate = dto.respiratoryRate,
            mucousMembranes = dto.mucousMembranes,
            hydrationStatus = dto.hydrationStatus,
            currentActions = dto.currentActions,
            diagnosticSummary = dto.diagnosticSummary,
            media = dto.media,
            helpRequested = dto.helpRequested,
            redFlags = redFlags,
            timeline = timelineEvents,
            chatConversationId = dto.chatConversationId,
            responsesCount = dto.responsesCount,
            viewsCount = dto.viewsCount,
            savesCount = dto.savesCount,
            isSaved = if (currentUserId.isNotBlank()) dto.savedByUserIds.contains(currentUserId) else dto.isSaved,
            isReported = dto.isReported,
            authorBadges = BadgeSanitizer.filterActivePublicBadges(dto.authorBadges.map { toDomain(it) })
        )
    }

    fun toDto(case: EmergencyCase): EmergencyCaseDto {
        val timelineDto = case.timeline.map { event ->
            EmergencyTimelineEventDto(
                id = event.id,
                caseId = event.caseId,
                type = event.type.name,
                title = event.title,
                description = event.description,
                timestamp = event.timestamp,
                performedBy = event.performedBy
            )
        }

        return EmergencyCaseDto(
            id = case.id,
            authorId = case.authorId,
            authorName = case.authorName,
            authorProfessionalTitle = case.authorProfessionalTitle,
            authorVerificationStatus = case.authorVerificationStatus.name,
            authorAvatarInitials = case.authorAvatarInitials,
            authorLocation = case.authorLocation,
            createdAt = case.createdAt,
            updatedAt = case.updatedAt,
            status = case.status.name,
            priority = case.priority.name,
            species = case.species.name,
            breed = case.breed,
            age = case.age,
            weight = case.weight,
            sex = case.sex,
            chiefEmergency = case.chiefEmergency,
            emergencyCategory = case.emergencyCategory.name,
            briefHistory = case.briefHistory,
            clinicalSigns = case.clinicalSigns,
            currentMedications = case.currentMedications,
            allergies = case.allergies,
            temperature = case.temperature,
            heartRate = case.heartRate,
            respiratoryRate = case.respiratoryRate,
            mucousMembranes = case.mucousMembranes,
            hydrationStatus = case.hydrationStatus,
            currentActions = case.currentActions,
            diagnosticSummary = case.diagnosticSummary,
            media = case.media,
            helpRequested = case.helpRequested,
            redFlags = case.redFlags.map { it.name },
            timeline = timelineDto,
            chatConversationId = case.chatConversationId,
            responsesCount = case.responsesCount,
            viewsCount = case.viewsCount,
            savesCount = case.savesCount,
            isSaved = case.isSaved,
            isReported = case.isReported,
            authorBadges = BadgeSanitizer.filterActivePublicBadges(case.authorBadges).map { toDto(it) }
        )
    }

    // --- EMERGENCY RESPONSE MAPPERS ---
    fun toDomain(dto: EmergencyResponseDto, currentUserId: String = ""): EmergencyResponse {
        val vStatus = try {
            VerificationStatus.valueOf(dto.authorVerificationStatus)
        } catch (_: Exception) {
            VerificationStatus.VERIFIED
        }
        val rType = try {
            EmergencyResponseType.valueOf(dto.responseType)
        } catch (_: Exception) {
            EmergencyResponseType.IMMEDIATE_ACTION
        }
        val resolvedVoted = if (currentUserId.isNotBlank()) {
            dto.helpfulVotedByUserIds.contains(currentUserId)
        } else {
            dto.isVotedHelpfulByMe
        }
        return EmergencyResponse(
            id = dto.id,
            caseId = dto.caseId,
            authorId = dto.authorId,
            authorName = dto.authorName,
            authorProfessionalTitle = dto.authorProfessionalTitle,
            authorVerificationStatus = vStatus,
            authorSpecialties = dto.authorSpecialties,
            authorAvatarInitials = dto.authorAvatarInitials,
            createdAt = dto.createdAt,
            responseType = rType,
            content = dto.content,
            helpfulVotes = dto.helpfulVotes,
            isMarkedHelpful = dto.isMarkedHelpful,
            isVotedHelpfulByMe = resolvedVoted,
            authorBadges = BadgeSanitizer.filterActivePublicBadges(dto.authorBadges.map { toDomain(it) })
        )
    }

    fun toDto(response: EmergencyResponse): EmergencyResponseDto {
        return EmergencyResponseDto(
            id = response.id,
            caseId = response.caseId,
            authorId = response.authorId,
            authorName = response.authorName,
            authorProfessionalTitle = response.authorProfessionalTitle,
            authorVerificationStatus = response.authorVerificationStatus.name,
            authorSpecialties = response.authorSpecialties,
            authorAvatarInitials = response.authorAvatarInitials,
            createdAt = response.createdAt,
            responseType = response.responseType.name,
            content = response.content,
            helpfulVotes = response.helpfulVotes,
            isMarkedHelpful = response.isMarkedHelpful,
            isVotedHelpfulByMe = response.isVotedHelpfulByMe,
            authorBadges = BadgeSanitizer.filterActivePublicBadges(response.authorBadges).map { toDto(it) }
        )
    }

    // --- CONVERSATION MAPPERS ---
    fun toDomain(dto: ConversationDto, participants: List<User> = emptyList(), currentUserId: String = ""): Conversation {
        val cType = try {
            ConversationType.valueOf(dto.type)
        } catch (_: Exception) {
            ConversationType.DIRECT
        }

        val resolvedUnread = if (currentUserId.isNotBlank()) {
            dto.unreadCountByUser[currentUserId] ?: if (dto.unreadCountByUser.isEmpty()) dto.unreadCount else 0
        } else {
            dto.unreadCount
        }
        val resolvedArchived = if (currentUserId.isNotBlank()) {
            dto.archivedByUser[currentUserId] ?: false
        } else {
            dto.isArchived
        }
        val resolvedMuted = if (currentUserId.isNotBlank()) {
            dto.mutedByUser[currentUserId] ?: false
        } else {
            dto.isMuted
        }

        return Conversation(
            id = dto.id,
            type = cType,
            participantIds = dto.participantIds,
            participants = participants,
            title = dto.title,
            subtitle = dto.subtitle,
            avatarReference = dto.avatarReference,
            createdAt = dto.createdAt,
            updatedAt = dto.updatedAt,
            lastMessage = dto.lastMessage,
            lastMessageAt = dto.lastMessageAt,
            lastMessageTime = dto.lastMessageAt,
            unreadCount = resolvedUnread,
            contextId = dto.contextId,
            isArchived = resolvedArchived,
            isMuted = resolvedMuted,
            isOnline = dto.isOnline,
            participantUser = participants.firstOrNull()
        )
    }

    fun toDto(conversation: Conversation): ConversationDto {
        return ConversationDto(
            id = conversation.id,
            type = conversation.type.name,
            participantIds = conversation.participantIds.ifEmpty { conversation.participants.map { it.id } },
            title = conversation.title,
            subtitle = conversation.subtitle,
            avatarReference = conversation.avatarReference,
            createdAt = conversation.createdAt,
            updatedAt = conversation.updatedAt,
            lastMessage = conversation.lastMessage,
            lastMessageAt = conversation.lastMessageAt,
            unreadCount = conversation.unreadCount,
            contextId = conversation.contextId,
            isArchived = conversation.isArchived,
            isMuted = conversation.isMuted,
            isOnline = conversation.isOnline
        )
    }

    // --- COMMENT MAPPERS ---
    fun toDomain(dto: CommentDto, authorUser: User? = null, currentUserId: String = ""): Comment {
        val author = authorUser ?: User(
            id = dto.authorId,
            name = dto.authorName,
            title = dto.authorTitle,
            specialty = dto.authorSpecialty ?: "General Practice",
            avatarUrl = dto.authorAvatarUrl,
            verificationStatus = if (dto.authorVerified) VerificationStatus.VERIFIED else VerificationStatus.UNVERIFIED,
            professionalBadges = BadgeSanitizer.filterActivePublicBadges(dto.authorBadges.map { toDomain(it) })
        )
        val resolvedLiked = if (currentUserId.isNotBlank()) {
            dto.likedByUserIds.contains(currentUserId)
        } else {
            dto.isLiked
        }
        return Comment(
            id = dto.id,
            postId = dto.postId,
            author = author,
            content = dto.content,
            timestamp = dto.timestamp,
            likesCount = dto.likesCount,
            isLiked = resolvedLiked,
            parentCommentId = dto.parentCommentId,
            references = dto.references.map { toDomain(it) }
        )
    }

    fun toDto(comment: Comment): CommentDto {
        return CommentDto(
            id = comment.id,
            postId = comment.postId,
            authorId = comment.author.id,
            authorName = comment.author.name,
            authorTitle = comment.author.title,
            authorAvatarUrl = comment.author.avatarUrl,
            authorSpecialty = comment.author.specialty,
            authorVerified = comment.author.verificationStatus == VerificationStatus.VERIFIED,
            content = comment.content,
            timestamp = comment.timestamp,
            likesCount = comment.likesCount,
            isLiked = comment.isLiked,
            parentCommentId = comment.parentCommentId,
            references = comment.references.map { toDto(it) },
            authorBadges = BadgeSanitizer.filterActivePublicBadges(comment.author.activeProfessionalBadges()).map { toDto(it) }
        )
    }

    // --- CLINICAL CASE MAPPERS ---
    fun toDomain(dto: ClinicalCaseDto, authorUser: User? = null, currentUserId: String = ""): ClinicalCase {
        val author = authorUser ?: User(
            id = dto.authorId,
            name = dto.authorName,
            title = dto.authorTitle,
            specialty = dto.authorSpecialty ?: "General Practice",
            avatarUrl = dto.authorAvatarUrl,
            verificationStatus = if (dto.authorVerified) VerificationStatus.VERIFIED else VerificationStatus.UNVERIFIED,
            professionalBadges = BadgeSanitizer.filterActivePublicBadges(dto.authorBadges.map { toDomain(it) })
        )
        val species = try {
            Species.valueOf(dto.species)
        } catch (_: Exception) {
            Species.CANINE
        }
        val timelineSteps = dto.timeline.map {
            CaseTimelineStep(
                stage = it.stage,
                description = it.description,
                dateOrTime = it.dateOrTime,
                findings = it.findings
            )
        }
        val attachments = dto.diagnosticAttachments.map {
            CaseDiagnosticAttachment(
                id = it.id,
                title = it.title,
                type = it.type,
                summary = it.summary,
                attachmentUrl = it.attachmentUrl
            )
        }
        val resolvedLiked = if (currentUserId.isNotBlank()) dto.likedByUserIds.contains(currentUserId) else dto.isLiked
        val resolvedSaved = if (currentUserId.isNotBlank()) dto.savedByUserIds.contains(currentUserId) else dto.isSaved
        return ClinicalCase(
            id = dto.id,
            title = dto.title,
            author = author,
            timestamp = dto.timestamp,
            species = species,
            breed = dto.breed,
            age = dto.age,
            sex = dto.sex,
            weight = dto.weight,
            chiefComplaint = dto.chiefComplaint,
            medicalHistory = dto.medicalHistory,
            clinicalSigns = dto.clinicalSigns,
            physicalExamination = dto.physicalExamination,
            laboratoryResults = dto.laboratoryResults,
            imagingFindings = dto.imagingFindings,
            differentialDiagnosis = dto.differentialDiagnosis,
            finalDiagnosis = dto.finalDiagnosis,
            treatmentApproach = dto.treatmentApproach,
            followUpNotes = dto.followUpNotes,
            outcome = dto.outcome,
            additionalNotes = dto.additionalNotes,
            discussionQuestion = dto.discussionQuestion,
            timeline = timelineSteps,
            diagnosticAttachments = attachments,
            references = dto.references.map { toDomain(it) },
            hashtags = dto.hashtags,
            dedicatedChatId = dto.dedicatedChatId,
            discussionAccessMode = DiscussionAccessMode.fromStorage(dto.discussionAccessMode),
            discussionAllowedUserIds = dto.discussionAllowedUserIds,
            likesCount = dto.likesCount,
            commentsCount = dto.commentsCount,
            savesCount = dto.savesCount,
            sharesCount = dto.sharesCount,
            isLiked = resolvedLiked,
            isSaved = resolvedSaved
        )
    }

    fun toDto(case: ClinicalCase): ClinicalCaseDto {
        val timelineDto = case.timeline.map {
            CaseTimelineStepDto(
                stage = it.stage,
                description = it.description,
                dateOrTime = it.dateOrTime,
                findings = it.findings
            )
        }
        val attachDto = case.diagnosticAttachments.map {
            CaseDiagnosticAttachmentDto(
                id = it.id,
                title = it.title,
                type = it.type,
                summary = it.summary,
                attachmentUrl = it.attachmentUrl
            )
        }
        return ClinicalCaseDto(
            id = case.id,
            title = case.title,
            authorId = case.author.id,
            authorName = case.author.name,
            authorTitle = case.author.title,
            authorAvatarUrl = case.author.avatarUrl,
            authorSpecialty = case.author.specialty,
            authorVerified = case.author.verificationStatus == VerificationStatus.VERIFIED,
            timestamp = case.timestamp,
            species = case.species.name,
            breed = case.breed,
            age = case.age,
            sex = case.sex,
            weight = case.weight,
            chiefComplaint = case.chiefComplaint,
            medicalHistory = case.medicalHistory,
            clinicalSigns = case.clinicalSigns,
            physicalExamination = case.physicalExamination,
            laboratoryResults = case.laboratoryResults,
            imagingFindings = case.imagingFindings,
            differentialDiagnosis = case.differentialDiagnosis,
            finalDiagnosis = case.finalDiagnosis,
            treatmentApproach = case.treatmentApproach,
            followUpNotes = case.followUpNotes,
            outcome = case.outcome,
            additionalNotes = case.additionalNotes,
            discussionQuestion = case.discussionQuestion,
            timeline = timelineDto,
            diagnosticAttachments = attachDto,
            references = case.references.map { toDto(it) },
            hashtags = case.hashtags,
            dedicatedChatId = case.dedicatedChatId,
            discussionAccessMode = case.discussionAccessMode.name,
            discussionAllowedUserIds = case.discussionAllowedUserIds,
            likesCount = case.likesCount,
            commentsCount = case.commentsCount,
            savesCount = case.savesCount,
            sharesCount = case.sharesCount,
            isLiked = case.isLiked,
            isSaved = case.isSaved,
            isVerifiedCase = case.author.verificationStatus == VerificationStatus.VERIFIED,
            authorBadges = BadgeSanitizer.filterActivePublicBadges(case.author.activeProfessionalBadges()).map { toDto(it) }
        )
    }

    // --- TRAINING MAPPERS ---
    fun toDomain(dto: TrainingDto): Training {
        val cat = try {
            TrainingCategory.valueOf(dto.category)
        } catch (_: Exception) {
            TrainingCategory.ALL
        }
        val lvl = try {
            TrainingDifficulty.valueOf(dto.level)
        } catch (_: Exception) {
            TrainingDifficulty.INTERMEDIATE
        }
        val tType = try {
            TrainingType.valueOf(dto.format)
        } catch (_: Exception) {
            TrainingType.WORKSHOP
        }
        val tFormat = try {
            dto.trainingFormat?.let { TrainingFormat.valueOf(it) }
                ?: if (dto.format.contains("ONLINE", ignoreCase = true) || dto.format.contains("WEBINAR", ignoreCase = true)) {
                    TrainingFormat.ONLINE
                } else {
                    TrainingFormat.IN_PERSON
                }
        } catch (_: Exception) {
            TrainingFormat.IN_PERSON
        }
        val approval = try {
            if (!dto.approvalStatus.isNullOrBlank()) {
                TrainingApprovalStatus.valueOf(dto.approvalStatus)
            } else {
                // Backward-compatibility: Missing or unreviewed status must NOT default to APPROVED
                TrainingApprovalStatus.PENDING_REVIEW
            }
        } catch (_: Exception) {
            TrainingApprovalStatus.PENDING_REVIEW
        }
        val trainer = User(
            id = dto.providerUserId ?: "trainer_${dto.id}",
            name = dto.instructorName,
            title = dto.instructorTitle,
            avatarUrl = dto.instructorAvatarUrl
        )
        val maxSeats = dto.maxSeats ?: 25
        return Training(
            id = dto.id,
            title = dto.title,
            titleAr = dto.titleAr ?: dto.title,
            trainer = trainer,
            description = dto.description,
            category = cat,
            difficulty = lvl,
            trainingType = tType,
            format = tFormat,
            isOnline = tFormat == TrainingFormat.ONLINE,
            cpdPoints = dto.cpdPoints,
            price = dto.priceUsd,
            currency = com.example.core.util.CurrencyFormatter.normalizeCurrencyCode(dto.currency),
            seatsTotal = maxSeats,
            seatsLeft = (maxSeats - dto.enrolledCount).coerceAtLeast(0),
            seatsReserved = dto.enrolledCount,
            rating = dto.rating,
            reviewsCount = dto.reviewCount,
            learningObjectives = dto.learningObjectives,
            isBooked = dto.isEnrolled,
            isSaved = dto.isSaved,
            approvalStatus = approval,
            providerUserId = dto.providerUserId,
            providerClinicId = dto.providerClinicId,
            registrationDeadline = dto.registrationDeadline,
            targetAudience = dto.targetAudience ?: "Veterinary practitioners, surgeons, and fresh graduates",
            prerequisites = dto.prerequisites,
            venueName = dto.venueName ?: "",
            locationDetail = dto.locationDetail?.let { toDomain(it) }
        )
    }

    fun toDto(training: Training): TrainingDto {
        return TrainingDto(
            id = training.id,
            title = training.title,
            description = training.description,
            instructorName = training.trainer.name,
            instructorTitle = training.trainer.title,
            instructorAvatarUrl = training.trainer.avatarUrl,
            format = training.trainingType.name,
            category = training.category.name,
            level = training.difficulty.name,
            cpdPoints = training.cpdPoints,
            durationMinutes = 90,
            priceUsd = training.price,
            currency = com.example.core.util.CurrencyFormatter.normalizeCurrencyCode(training.currency),
            isFree = training.price == 0.0,
            maxSeats = training.seatsTotal,
            enrolledCount = training.seatsReserved,
            rating = training.rating,
            reviewCount = training.reviewsCount,
            isAccredited = true,
            accreditationBody = training.accreditationStatus,
            bannerImageUrl = training.imagePlaceholder,
            learningObjectives = training.learningObjectives,
            isEnrolled = training.isBooked,
            isSaved = training.isSaved,
            // Phase 5B.5.2 Remediation Fields
            approvalStatus = training.approvalStatus.name,
            titleAr = training.titleAr,
            providerUserId = training.providerUserId ?: training.trainer.id,
            providerClinicId = training.providerClinicId,
            trainingFormat = training.format.name,
            registrationDeadline = training.registrationDeadline,
            targetAudience = training.targetAudience,
            prerequisites = training.prerequisites,
            venueName = training.venueName,
            locationDetail = training.locationDetail?.let { toDto(it) }
        )
    }

    // --- CME PROGRESS MAPPERS ---
    fun toDomain(dto: CmeCertificateDto): CmeCertificate {
        return CmeCertificate(
            certificateId = dto.certificateId,
            trainingId = dto.trainingId,
            caseId = dto.caseId,
            userId = dto.userId,
            certificateTitle = dto.certificateTitle,
            recipientName = dto.recipientName,
            issueDate = dto.issueDate,
            cpdPoints = dto.cpdPoints,
            verificationCode = dto.verificationCode,
            issuingOrganization = dto.accreditationBody
        )
    }

    fun toDto(cert: CmeCertificate): CmeCertificateDto {
        return CmeCertificateDto(
            certificateId = cert.certificateId,
            trainingId = cert.trainingId,
            caseId = cert.caseId,
            userId = cert.userId,
            certificateTitle = cert.certificateTitle,
            recipientName = cert.recipientName,
            cpdPoints = cert.cpdPoints,
            accreditationBody = cert.issuingOrganization,
            issueDate = cert.issueDate,
            verificationCode = cert.verificationCode,
            instructorOrDeanSignature = "Dr. Marcus Vance, Board Certified Veterinary Specialist"
        )
    }

    fun toDomain(dto: CmeProgressDto): CmeProgress {
        return CmeProgress(
            totalCpdPoints = dto.totalCpdPoints,
            completedTrainingsCount = dto.completedTrainingsCount,
            completedClinicalCasesCount = dto.completedClinicalCasesCount,
            certificates = dto.certificates.map { toDomain(it) },
            learningMinutes = dto.learningMinutes,
            currentStreakDays = dto.currentStreakDays,
            longestStreakDays = dto.longestStreakDays,
            targetAnnualPoints = dto.targetAnnualPoints
        )
    }

    fun toDto(progress: CmeProgress, userId: String): CmeProgressDto {
        return CmeProgressDto(
            userId = userId,
            totalCpdPoints = progress.totalCpdPoints,
            completedTrainingsCount = progress.completedTrainingsCount,
            completedClinicalCasesCount = progress.completedClinicalCasesCount,
            certificates = progress.certificates.map { toDto(it) },
            learningMinutes = progress.learningMinutes,
            currentStreakDays = progress.currentStreakDays,
            longestStreakDays = progress.longestStreakDays,
            targetAnnualPoints = progress.targetAnnualPoints
        )
    }

    // --- MENTORSHIP MAPPERS ---
    fun toDomain(dto: MentorshipRequestDto): MentorshipRequest {
        val topic = try {
            MentorshipArea.valueOf(dto.topicArea)
        } catch (_: Exception) {
            MentorshipArea.SMALL_ANIMAL_SURGERY
        }
        val status = try {
            MentorshipRequestStatus.valueOf(dto.status)
        } catch (_: Exception) {
            MentorshipRequestStatus.PENDING
        }
        return MentorshipRequest(
            id = dto.id,
            mentorId = dto.mentorId,
            menteeId = dto.menteeId,
            topicArea = topic,
            message = dto.message,
            status = status,
            timestamp = "Just now",
            menteeName = dto.menteeName,
            mentorName = dto.mentorName,
            linkedConversationId = dto.linkedConversationId
        )
    }

    fun toDto(req: MentorshipRequest): MentorshipRequestDto {
        return MentorshipRequestDto(
            id = req.id,
            menteeId = req.menteeId,
            menteeName = req.menteeName,
            menteeEmail = "",
            menteeTitle = "Dr.",
            mentorId = req.mentorId,
            mentorName = req.mentorName,
            topicArea = req.topicArea.name,
            message = req.message,
            status = req.status.name,
            createdAt = System.currentTimeMillis(),
            linkedConversationId = req.linkedConversationId
        )
    }

    // --- NOTIFICATION MAPPERS ---
    fun toDomain(dto: NotificationDto): VetoNotification {
        val normalizedType = dto.type.trim().uppercase()
        val nType = when (normalizedType) {
            "CME_CERTIFICATE", "CME_EARNED" -> NotificationType.CME_CERTIFICATE
            else -> try {
                NotificationType.valueOf(normalizedType)
            } catch (_: Exception) {
                NotificationType.SYSTEM
            }
        }
        return VetoNotification(
            id = dto.id,
            title = dto.title,
            message = dto.message,
            timestamp = dto.timestamp,
            type = nType,
            isRead = dto.isRead,
            referenceId = dto.relatedEntityId
        )
    }

    fun toDto(notif: VetoNotification, userId: String): NotificationDto {
        val now = System.currentTimeMillis()
        return NotificationDto(
            id = notif.id,
            userId = userId,
            type = notif.type.name,
            title = notif.title,
            message = notif.message,
            relatedEntityId = notif.referenceId,
            timestamp = notif.timestamp,
            isRead = notif.isRead,
            createdAtEpochMs = now,
            createdAtMillis = now
        )
    }

    // --- LOCATION & CLINIC MAPPERS ---
    fun toDomain(dto: LocationDto): Location {
        return Location(
            id = dto.id,
            countryCode = dto.countryCode.ifBlank { "EG" },
            governorateId = dto.governorateId,
            cityId = dto.cityId,
            districtId = dto.districtId,
            address = dto.address,
            latitude = dto.latitude,
            longitude = dto.longitude,
            googlePlaceId = dto.googlePlaceId,
            formattedAddress = dto.formattedAddress
        )
    }

    fun toDto(domain: Location): LocationDto {
        return LocationDto(
            id = domain.id,
            countryCode = domain.countryCode,
            governorateId = domain.governorateId,
            cityId = domain.cityId,
            districtId = domain.districtId,
            address = domain.address,
            latitude = domain.latitude,
            longitude = domain.longitude,
            googlePlaceId = domain.googlePlaceId,
            formattedAddress = domain.formattedAddress
        )
    }

    fun toDomain(dto: GovernorateDto): Governorate {
        return Governorate(
            id = dto.id,
            nameEn = dto.nameEn,
            nameAr = dto.nameAr,
            countryCode = dto.countryCode.ifBlank { "EG" },
            latitude = dto.latitude,
            longitude = dto.longitude
        )
    }

    fun toDto(domain: Governorate): GovernorateDto {
        return GovernorateDto(
            id = domain.id,
            nameEn = domain.nameEn,
            nameAr = domain.nameAr,
            countryCode = domain.countryCode,
            latitude = domain.latitude,
            longitude = domain.longitude
        )
    }

    fun toDomain(dto: CityDto): City {
        return City(
            id = dto.id,
            governorateId = dto.governorateId,
            nameEn = dto.nameEn,
            nameAr = dto.nameAr,
            latitude = dto.latitude,
            longitude = dto.longitude
        )
    }

    fun toDto(domain: City): CityDto {
        return CityDto(
            id = domain.id,
            governorateId = domain.governorateId,
            nameEn = domain.nameEn,
            nameAr = domain.nameAr,
            latitude = domain.latitude,
            longitude = domain.longitude
        )
    }

    fun toDomain(dto: DistrictDto): District {
        return District(
            id = dto.id,
            cityId = dto.cityId,
            nameEn = dto.nameEn,
            nameAr = dto.nameAr
        )
    }

    fun toDto(domain: District): DistrictDto {
        return DistrictDto(
            id = domain.id,
            cityId = domain.cityId,
            nameEn = domain.nameEn,
            nameAr = domain.nameAr
        )
    }

    fun toDomain(dto: ClinicDto): Clinic {
        val type = try {
            VeterinaryFacilityType.valueOf(dto.facilityType)
        } catch (_: Exception) {
            VeterinaryFacilityType.CLINIC
        }
        val vStatus = try {
            VerificationStatus.valueOf(dto.verificationStatus)
        } catch (_: Exception) {
            VerificationStatus.VERIFIED
        }
        val speciesList = dto.supportedSpecies.mapNotNull { spName ->
            try {
                Species.valueOf(spName)
            } catch (_: Exception) {
                null
            }
        }

        return Clinic(
            id = dto.id,
            name = dto.name,
            nameAr = dto.nameAr.ifBlank { dto.name },
            description = dto.description,
            facilityType = type,
            ownerUserId = dto.ownerUserId,
            location = toDomain(dto.location),
            phone = dto.phone,
            secondaryPhone = dto.secondaryPhone,
            website = dto.website,
            services = dto.services,
            supportedSpecies = speciesList,
            emergencyAvailable = dto.emergencyAvailable,
            openingHours = dto.openingHours,
            verificationStatus = vStatus,
            rating = dto.rating,
            reviewCount = dto.reviewCount,
            createdAt = dto.createdAt,
            updatedAt = dto.updatedAt,
            isActive = dto.isActive
        )
    }

    fun toDto(domain: Clinic): ClinicDto {
        return ClinicDto(
            id = domain.id,
            name = domain.name,
            nameAr = domain.nameAr,
            description = domain.description,
            facilityType = domain.facilityType.name,
            ownerUserId = domain.ownerUserId,
            location = toDto(domain.location),
            phone = domain.phone,
            secondaryPhone = domain.secondaryPhone,
            website = domain.website,
            services = domain.services,
            supportedSpecies = domain.supportedSpecies.map { it.name },
            emergencyAvailable = domain.emergencyAvailable,
            openingHours = domain.openingHours,
            verificationStatus = domain.verificationStatus.name,
            rating = domain.rating,
            reviewCount = domain.reviewCount,
            createdAt = domain.createdAt,
            updatedAt = domain.updatedAt,
            isActive = domain.isActive
        )
    }
}
