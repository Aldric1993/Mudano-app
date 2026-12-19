package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.model.EpisodeStateEntity
import com.example.data.model.RewardTransactionEntity
import com.example.data.model.SeriesStateEntity
import com.example.data.model.WalletStateEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val referralCode: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreWallet(
    val coinsBalance: Long = 12_500L,
    val lifetimeCoinsEarned: Long = 12_500L,
    val cashBalancePhp: Double = 0.0,
    val checkInStreak: Long = 0L,
    val lastCheckInDayKey: String = "",
    val watchSecondsToday: Long = 0L,
    val lastWatchDayKey: String = "",
    val claimedMilestoneIds: List<String> = emptyList(),
    val claimedTaskIds: List<String> = emptyList(),
    val myReferralCode: String = "",
    val boundReferralCode: String = "",
    val inviteCount: Long = 0L,
    val switchedSubtitlesOnce: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toEntity(fallbackReferralCode: String): WalletStateEntity = WalletStateEntity(
        id = 1,
        coinsBalance = coinsBalance.coerceAtLeast(0L),
        lifetimeCoinsEarned = lifetimeCoinsEarned.coerceAtLeast(0L),
        cashBalancePhp = cashBalancePhp.coerceAtLeast(0.0),
        checkInStreak = checkInStreak.toInt().coerceIn(0, 7),
        lastCheckInDayKey = lastCheckInDayKey,
        watchSecondsToday = watchSecondsToday.toInt().coerceAtLeast(0),
        lastWatchDayKey = lastWatchDayKey,
        claimedMilestoneIdsCsv = claimedMilestoneIds.joinToString(","),
        claimedTaskIdsCsv = claimedTaskIds.joinToString(","),
        myReferralCode = myReferralCode.ifBlank { fallbackReferralCode },
        boundReferralCode = boundReferralCode,
        inviteCount = inviteCount.toInt().coerceAtLeast(0),
        switchedSubtitlesOnce = switchedSubtitlesOnce,
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreSeriesState(
    @DocumentId val id: String = "",
    val seriesId: String = "",
    val saved: Boolean = false,
    val lastEpisodeNumber: Long = 1L,
    val lastProgress: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toEntity(): SeriesStateEntity = SeriesStateEntity(
        seriesId = seriesId.ifBlank { id },
        isSaved = saved,
        lastEpisodeNumber = lastEpisodeNumber.toInt().coerceAtLeast(1),
        lastProgress = lastProgress.toFloat().coerceIn(0f, 1f),
        updatedAt = updatedAt?.toDate()?.time ?: 0L,
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreEpisodeState(
    @DocumentId val id: String = "",
    val episodeId: String = "",
    val seriesId: String = "",
    val liked: Boolean = false,
    val offlineSaved: Boolean = false,
    val progress: Double = 0.0,
    val completed: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toEntity(): EpisodeStateEntity = EpisodeStateEntity(
        episodeId = episodeId.ifBlank { id },
        seriesId = seriesId,
        isLiked = liked,
        isOfflineSaved = offlineSaved,
        progress = progress.toFloat().coerceIn(0f, 1f),
        isCompleted = completed,
        updatedAt = updatedAt?.toDate()?.time ?: 0L,
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreTransaction(
    @DocumentId val id: String = "",
    val type: String = "EARNED",
    val title: String = "",
    val coinsDelta: Long = 0L,
    val cashDeltaPhp: Double = 0.0,
    val statusLabel: String = "Credited",
    val createdAt: Timestamp? = null,
) {
    fun toEntity(localId: Long): RewardTransactionEntity = RewardTransactionEntity(
        id = localId,
        type = type,
        title = title,
        coinsDelta = coinsDelta,
        cashDeltaPhp = cashDeltaPhp,
        statusLabel = statusLabel,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreComment(
    @DocumentId val id: String = "",
    val episodeId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    val likesCount: Long = 0L,
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreDramaSubmission(
    @DocumentId val id: String = "",
    val title: String = "",
    val tagline: String = "",
    val synopsis: String = "",
    val genre: String = "DRAMA",
    val audioBadge: String = "Original · EN",
    val cast: List<String> = emptyList(),
    val episodeNumber: Long = 1L,
    val episodeTitle: String = "",
    val durationSec: Long = 90L,
    val videoUrl: String = "",
    val posterUrl: String = "",
    val rightsConfirmed: Boolean = false,
    val creatorId: String = "",
    val creatorName: String = "",
    val status: String = "pending",
    val reviewNote: String = "",
    val publishedDramaId: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestorePublishedDrama(
    @DocumentId val id: String = "",
    val title: String = "",
    val tagline: String = "",
    val synopsis: String = "",
    val genre: String = "DRAMA",
    val audioBadge: String = "Original · EN",
    val cast: List<String> = emptyList(),
    val episodeNumber: Long = 1L,
    val episodeTitle: String = "",
    val durationSec: Long = 90L,
    val videoUrl: String = "",
    val posterUrl: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val sourceType: String = "PARTNER",
    val submissionId: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toDramaSeries(): com.example.data.model.DramaSeries {
        val genreEnum = runCatching {
            com.example.data.model.DramaGenre.valueOf(genre)
        }.getOrDefault(com.example.data.model.DramaGenre.DRAMA).let {
            if (it == com.example.data.model.DramaGenre.ALL) com.example.data.model.DramaGenre.DRAMA else it
        }
        val (posterRes, accentHex) = when (genreEnum) {
            com.example.data.model.DramaGenre.ROMANCE -> com.example.R.drawable.img_poster_midnight_ceo to 0xFFFF3366L
            com.example.data.model.DramaGenre.FANTASY -> com.example.R.drawable.img_poster_moonlight_heir to 0xFF8B5CF6L
            com.example.data.model.DramaGenre.THRILLER,
            com.example.data.model.DramaGenre.MYSTERY -> com.example.R.drawable.img_poster_last_alibi to 0xFF10B981L
            com.example.data.model.DramaGenre.REVENGE -> com.example.R.drawable.img_poster_crimson_vow to 0xFFFFB020L
            else -> com.example.R.drawable.img_poster_midnight_ceo to 0xFFFF3366L
        }
        val seriesId = "cloud_$id"
        val epNum = episodeNumber.toInt().coerceAtLeast(1)
        val ep = com.example.data.model.DramaEpisode(
            id = "${seriesId}_ep$epNum",
            seriesId = seriesId,
            episodeNumber = epNum,
            title = episodeTitle.ifBlank { "Episode $epNum" },
            durationSec = durationSec.toInt().coerceIn(10, 1800),
            baseLikes = 120,
            hookLine = tagline.ifBlank { title },
            captions = emptyList(),
            tintHex = accentHex,
            videoUrl = videoUrl,
        )
        return com.example.data.model.DramaSeries(
            id = seriesId,
            title = title.ifBlank { "Untitled Drama" },
            tagline = tagline.ifBlank { "By $creatorName" },
            synopsis = synopsis,
            genres = listOf(genreEnum),
            rating = 4.8f,
            viewsLabel = if (sourceType == "STUDIO") "Studio" else "Partner",
            rank = null,
            audioBadge = audioBadge.ifBlank { "Original" },
            cast = if (cast.isNotEmpty()) cast else listOf(creatorName.ifBlank { "Partner Creator" }),
            accentColorHex = accentHex,
            posterResId = posterRes,
            episodes = listOf(ep),
            sourceLabel = if (sourceType == "STUDIO") "Studio Original" else "Partner · $creatorName",
            isCloudPublished = true,
        )
    }
}

data class DramaSubmissionInput(
    val title: String,
    val tagline: String,
    val synopsis: String,
    val genre: com.example.data.model.DramaGenre,
    val audioBadge: String,
    val castCsv: String,
    val episodeNumber: Int,
    val episodeTitle: String,
    val durationSec: Int,
    val videoUrl: String,
    val posterUrl: String,
    val rightsConfirmed: Boolean,
)
