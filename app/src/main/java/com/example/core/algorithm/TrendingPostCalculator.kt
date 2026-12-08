package com.example.core.algorithm

import com.example.models.Post

object TrendingPostCalculator {
    const val WEIGHT_LIKE = 1.0
    const val WEIGHT_COMMENT = 3.0
    const val WEIGHT_SHARE = 4.0
    const val WEIGHT_SAVE = 2.0

    /**
     * Calculates engagement score for a veterinary post.
     * Score = (likes * 1) + (comments * 3) + (shares * 4) + (saves * 2)
     */
    fun calculateScore(post: Post): Double {
        val engagementScore = (post.likesCount * WEIGHT_LIKE) +
                (post.commentsCount * WEIGHT_COMMENT) +
                (post.sharesCount * WEIGHT_SHARE) +
                (post.savesCount * WEIGHT_SAVE)

        // Bonus for references (evidence-based peer discussions have high veterinary value)
        val referenceBonus = if (post.references.isNotEmpty()) 5.0 else 0.0

        return engagementScore + referenceBonus
    }

    /**
     * Sorts posts in descending order of trending score.
     */
    fun rankPosts(posts: List<Post>): List<Post> {
        return posts.sortedByDescending { calculateScore(it) }
    }
}
