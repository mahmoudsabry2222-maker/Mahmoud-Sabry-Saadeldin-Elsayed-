package com.example.core.ui

import com.example.core.algorithm.TrendingPostCalculator
import com.example.models.BadgeSanitizer
import com.example.models.CaseOfTheWeek
import com.example.models.ClinicalCase
import com.example.models.ListingStatus
import com.example.models.MarketplaceListing
import com.example.models.Post
import com.example.models.PostCategory
import com.example.models.PostType
import com.example.models.ProfessionalBadge
import com.example.models.ProfessionalBadgeType
import com.example.models.PublicBadgeProfile
import com.example.models.Training
import com.example.models.TrainingApprovalStatus
import com.example.models.User
import com.example.models.VerificationStatus

enum class HomeFeedFilter {
    FOR_YOU,
    LATEST,
    CLINICAL_CASES,
    FOLLOWING
}

enum class HomeStoryCategory {
    ADD_STORY,
    DOCTOR,
    CLINICAL,
    EDUCATIONAL,
    EVENT
}

sealed interface HomeStoryTarget {
    data object AddStory : HomeStoryTarget
    data class PostTarget(val post: Post) : HomeStoryTarget
    data class ClinicalCaseTarget(val clinicalCase: ClinicalCase) : HomeStoryTarget
    data class TrainingTarget(val training: Training) : HomeStoryTarget
    data class CaseOfTheWeekTarget(val challenge: CaseOfTheWeek) : HomeStoryTarget
}

/**
 * Public-safe story highlight item derived solely from real, moderated repository entities
 * (never contains private identity/evidence references or synthetic placeholder accounts).
 */
data class HomeStoryItem(
    val id: String,
    val category: HomeStoryCategory,
    val title: String,
    val subtitle: String = "",
    val avatarUrl: String? = null,
    val initials: String = "VT",
    val isVerified: Boolean = false,
    val hasDistinctionBadge: Boolean = false,
    val isViewed: Boolean = false,
    val target: HomeStoryTarget
)

sealed interface HomeFeedEntry {
    val stableKey: String
    val createdAtMillis: Long

    data class StandardPost(val post: Post) : HomeFeedEntry {
        override val stableKey: String = "home_post_${post.id}"
        override val createdAtMillis: Long = post.createdAtMillis
    }

    data class EducationalPost(val post: Post) : HomeFeedEntry {
        override val stableKey: String = "home_edu_${post.id}"
        override val createdAtMillis: Long = post.createdAtMillis
    }

    data class ClinicalCaseRecord(
        val clinicalCase: ClinicalCase,
        override val createdAtMillis: Long = 0L
    ) : HomeFeedEntry {
        override val stableKey: String = "home_case_${clinicalCase.id}"
    }

    data class ClinicalDiscussionPost(val post: Post) : HomeFeedEntry {
        override val stableKey: String = "home_clinical_post_${post.id}"
        override val createdAtMillis: Long = post.createdAtMillis
    }
}

data class HomeSearchResults(
    val colleagues: List<PublicBadgeProfile> = emptyList(),
    val posts: List<Post> = emptyList(),
    val clinicalCases: List<ClinicalCase> = emptyList(),
    val trainings: List<Training> = emptyList(),
    val listings: List<MarketplaceListing> = emptyList()
) {
    val isEmpty: Boolean
        get() = colleagues.isEmpty() &&
            posts.isEmpty() &&
            clinicalCases.isEmpty() &&
            trainings.isEmpty() &&
            listings.isEmpty()
}

object HomeFeedCoordinator {

    fun isEducationalPost(post: Post): Boolean {
        return post.postType == PostType.EDUCATIONAL ||
            post.postType == PostType.RESEARCH_DISCUSSION ||
            post.category.equals(PostCategory.EDUCATIONAL.displayName, ignoreCase = true) ||
            post.category.equals(PostCategory.RESEARCH.displayName, ignoreCase = true)
    }

    fun isClinicalCasePost(post: Post): Boolean {
        if (isEducationalPost(post)) return false
        return post.isSharedClinicalCasePost()
    }

    fun toFeedEntry(post: Post): HomeFeedEntry {
        return when {
            isEducationalPost(post) -> HomeFeedEntry.EducationalPost(post)
            isClinicalCasePost(post) -> HomeFeedEntry.ClinicalDiscussionPost(post)
            else -> HomeFeedEntry.StandardPost(post)
        }
    }

    fun sanitizePublicProfile(
        profile: PublicBadgeProfile,
        nowMillis: Long = System.currentTimeMillis()
    ): PublicBadgeProfile {
        val activeBadges = BadgeSanitizer.filterActivePublicBadges(profile.badges, nowMillis)
        val activeSpecialties = if (profile.verifiedSpecialties.isNotEmpty()) {
            profile.verifiedSpecialties
        } else {
            BadgeSanitizer.deriveVerifiedSpecialties(activeBadges)
        }
        return profile.copy(
            badges = activeBadges,
            verifiedSpecialties = activeSpecialties
        )
    }

    fun buildStories(
        currentUser: User,
        posts: List<Post>,
        clinicalCases: List<ClinicalCase>,
        trainings: List<Training>,
        caseOfTheWeek: CaseOfTheWeek?,
        addStoryTitle: String = "Add Story",
        blockedUserIds: Set<String> = emptySet(),
        mutedUserIds: Set<String> = emptySet(),
        reportedPostIds: Set<String> = emptySet(),
        badgeResolver: (User) -> List<ProfessionalBadge> = {
            BadgeSanitizer.filterActivePublicBadges(it.professionalBadges)
        }
    ): List<HomeStoryItem> {
        val addItem = HomeStoryItem(
            id = "add_story_${currentUser.id.ifBlank { "current" }}",
            category = HomeStoryCategory.ADD_STORY,
            title = addStoryTitle,
            subtitle = currentUser.name,
            avatarUrl = currentUser.avatarUrl,
            initials = currentUser.avatarInitials,
            isVerified = currentUser.verificationStatus == VerificationStatus.VERIFIED,
            hasDistinctionBadge = badgeResolver(currentUser).any {
                it.type == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL
            },
            target = HomeStoryTarget.AddStory
        )

        val visiblePosts = posts.filter { post ->
            !post.isReported &&
                !reportedPostIds.contains(post.id) &&
                !blockedUserIds.contains(post.author.id) &&
                !mutedUserIds.contains(post.author.id)
        }

        val visibleCases = clinicalCases.filter { clinicalCase ->
            !clinicalCase.isReported &&
                !blockedUserIds.contains(clinicalCase.author.id) &&
                !mutedUserIds.contains(clinicalCase.author.id) &&
                (clinicalCase.author.id.isBlank() ||
                    currentUser.id.isBlank() ||
                    clinicalCase.canUserAccessDiscussion(currentUser.id))
        }

        val clinicalStories = visibleCases.take(3).map { clinicalCase ->
            val badges = badgeResolver(clinicalCase.author)
            HomeStoryItem(
                id = "story_case_${clinicalCase.id}",
                category = HomeStoryCategory.CLINICAL,
                title = clinicalCase.species.iconName,
                subtitle = clinicalCase.title,
                avatarUrl = clinicalCase.author.avatarUrl,
                initials = clinicalCase.author.avatarInitials,
                isVerified = clinicalCase.author.verificationStatus == VerificationStatus.VERIFIED,
                hasDistinctionBadge = badges.any {
                    it.type == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL
                },
                target = HomeStoryTarget.ClinicalCaseTarget(clinicalCase)
            )
        }

        val educationalStories = visiblePosts
            .filter { isEducationalPost(it) }
            .take(3)
            .map { post ->
                val badges = badgeResolver(post.author)
                HomeStoryItem(
                    id = "story_edu_${post.id}",
                    category = HomeStoryCategory.EDUCATIONAL,
                    title = post.author.name,
                    subtitle = post.title.ifBlank { post.content },
                    avatarUrl = post.author.avatarUrl,
                    initials = post.author.avatarInitials,
                    isVerified = post.author.verificationStatus == VerificationStatus.VERIFIED,
                    hasDistinctionBadge = badges.any {
                        it.type == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL
                    },
                    target = HomeStoryTarget.PostTarget(post)
                )
            }

        val doctorStories = visiblePosts
            .filterNot { isEducationalPost(it) }
            .distinctBy { it.author.id.ifBlank { it.id } }
            .take(3)
            .map { post ->
                val badges = badgeResolver(post.author)
                HomeStoryItem(
                    id = "story_doc_${post.id}",
                    category = HomeStoryCategory.DOCTOR,
                    title = post.author.name,
                    subtitle = post.title.ifBlank { post.content },
                    avatarUrl = post.author.avatarUrl,
                    initials = post.author.avatarInitials,
                    isVerified = post.author.verificationStatus == VerificationStatus.VERIFIED,
                    hasDistinctionBadge = badges.any {
                        it.type == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL
                    },
                    target = HomeStoryTarget.PostTarget(post)
                )
            }

        val eventStories = buildList {
            caseOfTheWeek?.let { challenge ->
                add(
                    HomeStoryItem(
                        id = "story_cotw_${challenge.id}",
                        category = HomeStoryCategory.EVENT,
                        title = challenge.title,
                        subtitle = challenge.patientSummary,
                        avatarUrl = null,
                        initials = "CW",
                        isVerified = true,
                        hasDistinctionBadge = true,
                        target = HomeStoryTarget.CaseOfTheWeekTarget(challenge)
                    )
                )
            }
            trainings
                .filter {
                    it.approvalStatus == TrainingApprovalStatus.APPROVED &&
                        !blockedUserIds.contains(it.trainer.id) &&
                        !mutedUserIds.contains(it.trainer.id)
                }
                .take(2)
                .forEach { training ->
                    add(
                        HomeStoryItem(
                            id = "story_train_${training.id}",
                            category = HomeStoryCategory.EVENT,
                            title = training.title,
                            subtitle = training.startDate,
                            avatarUrl = training.trainer.avatarUrl,
                            initials = training.trainer.avatarInitials,
                            isVerified = training.trainer.verificationStatus == VerificationStatus.VERIFIED,
                            hasDistinctionBadge = badgeResolver(training.trainer).any { b ->
                                b.type == ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL
                            },
                            target = HomeStoryTarget.TrainingTarget(training)
                        )
                    )
                }
        }

        // Interleave real category highlights cleanly after Add Story
        val mixedHighlights = buildList {
            val maxRounds = maxOf(
                doctorStories.size,
                clinicalStories.size,
                educationalStories.size,
                eventStories.size
            )
            for (i in 0 until maxRounds) {
                doctorStories.getOrNull(i)?.let(::add)
                clinicalStories.getOrNull(i)?.let(::add)
                educationalStories.getOrNull(i)?.let(::add)
                eventStories.getOrNull(i)?.let(::add)
            }
        }

        return listOf(addItem) + mixedHighlights
    }

    fun buildFeedEntries(
        currentUser: User,
        posts: List<Post>,
        clinicalCases: List<ClinicalCase>,
        selectedFilter: HomeFeedFilter,
        searchQuery: String,
        followingUserIds: Set<String> = emptySet(),
        blockedUserIds: Set<String> = emptySet(),
        mutedUserIds: Set<String> = emptySet(),
        reportedPostIds: Set<String> = emptySet(),
        badgeResolver: (User) -> List<ProfessionalBadge> = {
            BadgeSanitizer.filterActivePublicBadges(it.professionalBadges)
        }
    ): List<HomeFeedEntry> {
        val query = searchQuery.trim()

        val visiblePosts = posts.filter { post ->
            !post.isReported &&
                !reportedPostIds.contains(post.id) &&
                !blockedUserIds.contains(post.author.id) &&
                !mutedUserIds.contains(post.author.id) &&
                matchesPostQuery(post, query, badgeResolver)
        }

        val visibleCases = clinicalCases.filter { clinicalCase ->
            !clinicalCase.isReported &&
                !blockedUserIds.contains(clinicalCase.author.id) &&
                !mutedUserIds.contains(clinicalCase.author.id) &&
                (clinicalCase.author.id.isBlank() ||
                    currentUser.id.isBlank() ||
                    clinicalCase.canUserAccessDiscussion(currentUser.id)) &&
                matchesCaseQuery(clinicalCase, query, badgeResolver)
        }

        return when (selectedFilter) {
            HomeFeedFilter.FOR_YOU -> {
                val userInterestTerms = buildSet {
                    if (currentUser.specialty.isNotBlank()) add(currentUser.specialty.lowercase())
                    currentUser.verifiedSpecialties.forEach { if (it.isNotBlank()) add(it.lowercase()) }
                    currentUser.skills.forEach { if (it.isNotBlank()) add(it.lowercase()) }
                }

                val scoredPosts = visiblePosts.mapIndexed { idx, post ->
                    val isFollowed = post.isFollowingAuthor || followingUserIds.contains(post.author.id)
                    val postText = "${post.title} ${post.content} ${post.category} ${post.hashtags.joinToString(" ")}".lowercase()
                    val specialtyBoost = if (userInterestTerms.any { postText.contains(it) }) 8.0 else 0.0
                    val followBoost = if (isFollowed) 12.0 else 0.0
                    val score = TrendingPostCalculator.calculateScore(post) + specialtyBoost + followBoost
                    val orderBias = (visiblePosts.size - idx) * 0.01
                    Triple(toFeedEntry(post), score + orderBias, post.createdAtMillis)
                }

                val scoredCases = visibleCases.mapIndexed { idx, clinicalCase ->
                    val isFollowed = followingUserIds.contains(clinicalCase.author.id)
                    val caseText = "${clinicalCase.title} ${clinicalCase.chiefComplaint} ${clinicalCase.species.displayName} ${clinicalCase.hashtags.joinToString(" ")}".lowercase()
                    val specialtyBoost = if (userInterestTerms.any { caseText.contains(it) }) 8.0 else 0.0
                    val followBoost = if (isFollowed) 12.0 else 0.0
                    val engagement = clinicalCase.likesCount +
                        (clinicalCase.commentsCount * 3.0) +
                        (clinicalCase.sharesCount * 4.0) +
                        (clinicalCase.savesCount * 2.0) +
                        (if (clinicalCase.references.isNotEmpty()) 5.0 else 0.0)
                    val orderBias = (visibleCases.size - idx) * 0.01
                    Triple(
                        HomeFeedEntry.ClinicalCaseRecord(clinicalCase = clinicalCase),
                        engagement + specialtyBoost + followBoost + orderBias,
                        Long.MAX_VALUE - idx.toLong()
                    )
                }

                (scoredPosts + scoredCases)
                    .sortedWith(compareByDescending<Triple<HomeFeedEntry, Double, Long>> { it.second }.thenByDescending { it.third })
                    .map { it.first }
            }

            HomeFeedFilter.LATEST -> {
                val postEntries = visiblePosts.sortedByDescending { it.createdAtMillis }.map { toFeedEntry(it) }
                val caseEntries = visibleCases.mapIndexed { idx, clinicalCase ->
                    HomeFeedEntry.ClinicalCaseRecord(
                        clinicalCase = clinicalCase,
                        createdAtMillis = Long.MAX_VALUE - idx.toLong()
                    )
                }
                // Interleave newest clinical cases cleanly alongside latest peer posts
                buildList {
                    val maxSize = maxOf(postEntries.size, caseEntries.size)
                    for (i in 0 until maxSize) {
                        postEntries.getOrNull(i)?.let(::add)
                        caseEntries.getOrNull(i)?.let(::add)
                    }
                }
            }

            HomeFeedFilter.CLINICAL_CASES -> {
                val caseRecords = visibleCases.mapIndexed { idx, clinicalCase ->
                    HomeFeedEntry.ClinicalCaseRecord(
                        clinicalCase = clinicalCase,
                        createdAtMillis = Long.MAX_VALUE - idx.toLong()
                    )
                }
                val clinicalPosts = visiblePosts
                    .filter { isClinicalCasePost(it) }
                    .sortedByDescending { it.createdAtMillis }
                    .map { HomeFeedEntry.ClinicalDiscussionPost(it) }
                caseRecords + clinicalPosts
            }

            HomeFeedFilter.FOLLOWING -> {
                val followedPosts = visiblePosts
                    .filter { it.isFollowingAuthor || followingUserIds.contains(it.author.id) }
                    .sortedByDescending { it.createdAtMillis }
                    .map { toFeedEntry(it) }
                val followedCases = visibleCases
                    .filter { followingUserIds.contains(it.author.id) }
                    .map { HomeFeedEntry.ClinicalCaseRecord(it) }
                followedCases + followedPosts
            }
        }
    }

    fun buildUnifiedSearchResults(
        query: String,
        currentUser: User,
        publicBadgeDirectory: List<PublicBadgeProfile>,
        posts: List<Post>,
        clinicalCases: List<ClinicalCase>,
        trainings: List<Training>,
        listings: List<MarketplaceListing>,
        blockedUserIds: Set<String> = emptySet(),
        mutedUserIds: Set<String> = emptySet(),
        reportedPostIds: Set<String> = emptySet(),
        badgeResolver: (User) -> List<ProfessionalBadge> = {
            BadgeSanitizer.filterActivePublicBadges(it.professionalBadges)
        }
    ): HomeSearchResults {
        val q = query.trim()
        if (q.isBlank()) return HomeSearchResults()

        val matchingColleagues = publicBadgeDirectory
            .asSequence()
            .filter { !blockedUserIds.contains(it.uid) && !mutedUserIds.contains(it.uid) }
            .map { sanitizePublicProfile(it) }
            .filter { profile ->
                profile.badges.isNotEmpty() && (
                    profile.displayName.contains(q, ignoreCase = true) ||
                        profile.title.contains(q, ignoreCase = true) ||
                        profile.verifiedSpecialties.any { it.contains(q, ignoreCase = true) } ||
                        profile.badges.any { it.searchableText().contains(q, ignoreCase = true) }
                    )
            }
            .take(5)
            .toList()

        val matchingPosts = posts.filter { post ->
            !post.isReported &&
                !reportedPostIds.contains(post.id) &&
                !blockedUserIds.contains(post.author.id) &&
                !mutedUserIds.contains(post.author.id) &&
                matchesPostQuery(post, q, badgeResolver)
        }

        val matchingCases = clinicalCases.filter { clinicalCase ->
            !clinicalCase.isReported &&
                !blockedUserIds.contains(clinicalCase.author.id) &&
                !mutedUserIds.contains(clinicalCase.author.id) &&
                (clinicalCase.author.id.isBlank() ||
                    currentUser.id.isBlank() ||
                    clinicalCase.canUserAccessDiscussion(currentUser.id)) &&
                matchesCaseQuery(clinicalCase, q, badgeResolver)
        }

        val matchingTrainings = trainings.filter { training ->
            val isApprovedOrOwner = training.approvalStatus == TrainingApprovalStatus.APPROVED ||
                (currentUser.id.isNotBlank() &&
                    (training.providerUserId == currentUser.id || training.trainer.id == currentUser.id))
            isApprovedOrOwner &&
                !blockedUserIds.contains(training.trainer.id) &&
                !mutedUserIds.contains(training.trainer.id) &&
                (training.title.contains(q, ignoreCase = true) ||
                    training.titleAr.contains(q, ignoreCase = true) ||
                    training.description.contains(q, ignoreCase = true) ||
                    training.specialty.contains(q, ignoreCase = true) ||
                    training.category.displayName.contains(q, ignoreCase = true) ||
                    training.trainer.name.contains(q, ignoreCase = true) ||
                    training.organization.contains(q, ignoreCase = true))
        }.take(4)

        val matchingListings = listings.filter { listing ->
            listing.status == ListingStatus.ACTIVE &&
                !blockedUserIds.contains(listing.sellerId) &&
                !mutedUserIds.contains(listing.sellerId) &&
                (listing.title.contains(q, ignoreCase = true) ||
                    listing.description.contains(q, ignoreCase = true) ||
                    (listing.brand?.contains(q, ignoreCase = true) == true) ||
                    (listing.model?.contains(q, ignoreCase = true) == true) ||
                    listing.category.displayName.contains(q, ignoreCase = true) ||
                    listing.sellerName.contains(q, ignoreCase = true) ||
                    listing.location.contains(q, ignoreCase = true))
        }.take(4)

        return HomeSearchResults(
            colleagues = matchingColleagues,
            posts = matchingPosts,
            clinicalCases = matchingCases,
            trainings = matchingTrainings,
            listings = matchingListings
        )
    }

    private fun matchesPostQuery(
        post: Post,
        query: String,
        badgeResolver: (User) -> List<ProfessionalBadge>
    ): Boolean {
        if (query.isBlank()) return true
        return post.title.contains(query, ignoreCase = true) ||
            post.content.contains(query, ignoreCase = true) ||
            post.author.name.contains(query, ignoreCase = true) ||
            post.author.title.contains(query, ignoreCase = true) ||
            post.author.verifiedSpecialties.any { it.contains(query, ignoreCase = true) } ||
            post.hashtags.any { it.contains(query, ignoreCase = true) } ||
            (post.species?.displayName?.contains(query, ignoreCase = true) == true) ||
            (post.patientBreed?.contains(query, ignoreCase = true) == true) ||
            badgeResolver(post.author).any { it.searchableText().contains(query, ignoreCase = true) }
    }

    private fun matchesCaseQuery(
        clinicalCase: ClinicalCase,
        query: String,
        badgeResolver: (User) -> List<ProfessionalBadge>
    ): Boolean {
        if (query.isBlank()) return true
        return clinicalCase.title.contains(query, ignoreCase = true) ||
            clinicalCase.chiefComplaint.contains(query, ignoreCase = true) ||
            clinicalCase.breed.contains(query, ignoreCase = true) ||
            clinicalCase.species.displayName.contains(query, ignoreCase = true) ||
            clinicalCase.discussionQuestion.contains(query, ignoreCase = true) ||
            clinicalCase.author.name.contains(query, ignoreCase = true) ||
            clinicalCase.author.verifiedSpecialties.any { it.contains(query, ignoreCase = true) } ||
            clinicalCase.hashtags.any { it.contains(query, ignoreCase = true) } ||
            badgeResolver(clinicalCase.author).any { it.searchableText().contains(query, ignoreCase = true) }
    }
}
