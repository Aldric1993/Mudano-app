package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DramaGenre(val label: String) {
    ALL("All"),
    ROMANCE("Romance"),
    REVENGE("Revenge"),
    FANTASY("Fantasy"),
    THRILLER("Thriller"),
    MYSTERY("Mystery"),
    DRAMA("Drama"),
}

enum class SubtitleLanguage(val label: String, val code: String) {
    ENGLISH("English", "EN"),
    TAGALOG("Tagalog", "TL"),
    SPANISH("Español", "ES"),
    OFF("Off", "OFF"),
}

enum class AudioTrack(val label: String) {
    ORIGINAL("Original"),
    TAGALOG_DUB("Tagalog Dub"),
    ENGLISH_DUB("English Dub"),
}

enum class AppTab {
    DISCOVER,
    FOR_YOU,
    REWARDS,
    MY_LIST,
    PROFILE,
}

enum class MyListFilter(val label: String) {
    SAVED("Saved"),
    HISTORY("Continue"),
    LIKED("Liked"),
    OFFLINE("Offline"),
}

enum class PayoutMethod(val label: String) {
    GCASH("GCash"),
    MAYA("Maya"),
    BANK("Bank"),
}

enum class RewardTxType {
    EARNED,
    CONVERTED,
    WITHDRAWAL,
}

data class CaptionLine(
    val startFraction: Float,
    val speaker: String,
    val english: String,
    val tagalog: String,
    val spanish: String,
) {
    fun textFor(language: SubtitleLanguage): String = when (language) {
        SubtitleLanguage.ENGLISH -> english
        SubtitleLanguage.TAGALOG -> tagalog
        SubtitleLanguage.SPANISH -> spanish
        SubtitleLanguage.OFF -> ""
    }
}

data class DramaEpisode(
    val id: String,
    val seriesId: String,
    val episodeNumber: Int,
    val title: String,
    val durationSec: Int,
    val baseLikes: Int,
    val hookLine: String,
    val captions: List<CaptionLine>,
    val tintHex: Long,
    val videoUrl: String = "",
)

data class DramaSeries(
    val id: String,
    val title: String,
    val tagline: String,
    val synopsis: String,
    val genres: List<DramaGenre>,
    val rating: Float,
    val viewsLabel: String,
    val rank: Int?,
    val audioBadge: String,
    val cast: List<String>,
    val accentColorHex: Long,
    @param:DrawableRes val posterResId: Int,
    val episodes: List<DramaEpisode>,
    val sourceLabel: String = "",
    val isCloudPublished: Boolean = false,
)

data class WatchMilestone(
    val id: String,
    val title: String,
    val targetSeconds: Int,
    val rewardCoins: Int,
)

data class StarterTask(
    val id: String,
    val title: String,
    val subtitle: String,
    val rewardCoins: Int,
)

object EarningsRules {
    const val COINS_PER_PHP = 10_000L // Melolo-style conversion: 10,000 coins = ₱1.00
    const val WATCH_CYCLE_SECONDS = 12
    const val WATCH_CYCLE_COINS = 350L
    const val REFERRAL_BIND_BONUS = 5_000L

    val dailyCheckInRewards: List<Long> = listOf(
        500L,   // Day 1
        800L,   // Day 2
        1_200L, // Day 3
        1_500L, // Day 4
        2_000L, // Day 5
        2_500L, // Day 6
        5_000L, // Day 7
    )

    val watchMilestones: List<WatchMilestone> = listOf(
        WatchMilestone("ms_1m", "Watch 30 seconds", 30, 1_000),
        WatchMilestone("ms_2m", "Watch 1 minute", 60, 2_500),
        WatchMilestone("ms_3m", "Watch 2 minutes", 120, 4_000),
        WatchMilestone("ms_5m", "Watch 4 minutes", 240, 7_500),
    )

    val starterTasks: List<StarterTask> = listOf(
        StarterTask("task_save", "Save a drama series", "Add any title to My List", 1_500),
        StarterTask("task_like", "Like an episode", "Tap the heart in For You", 1_000),
        StarterTask("task_comment", "Post a reaction", "Leave a comment on an episode", 1_200),
        StarterTask("task_offline", "Bookmark offline", "Queue an episode for offline viewing", 1_500),
        StarterTask("task_subs", "Switch subtitles", "Try EN, TL, or ES captions", 800),
    )

    val withdrawAmountsPhp: List<Int> = listOf(1, 5, 10, 20, 50)
}

@Entity(tableName = "series_state")
data class SeriesStateEntity(
    @PrimaryKey val seriesId: String,
    val isSaved: Boolean = false,
    val lastEpisodeNumber: Int = 1,
    val lastProgress: Float = 0f,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "episode_state")
data class EpisodeStateEntity(
    @PrimaryKey val episodeId: String,
    val seriesId: String,
    val isLiked: Boolean = false,
    val isOfflineSaved: Boolean = false,
    val progress: Float = 0f,
    val isCompleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "episode_comments")
data class EpisodeCommentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeId: String,
    val author: String,
    val text: String,
    val likesCount: Int = 0,
    val isMine: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "wallet_state")
data class WalletStateEntity(
    @PrimaryKey val id: Int = 1,
    val coinsBalance: Long = 12_500L, // Welcome starter bonus
    val lifetimeCoinsEarned: Long = 12_500L,
    val cashBalancePhp: Double = 0.0,
    val checkInStreak: Int = 0,
    val lastCheckInDayKey: String = "",
    val watchSecondsToday: Int = 0,
    val lastWatchDayKey: String = "",
    val claimedMilestoneIdsCsv: String = "",
    val claimedTaskIdsCsv: String = "",
    val myReferralCode: String = "MELO-7K42",
    val boundReferralCode: String = "",
    val inviteCount: Int = 0,
    val switchedSubtitlesOnce: Boolean = false,
) {
    fun claimedMilestones(): Set<String> =
        claimedMilestoneIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun claimedTasks(): Set<String> =
        claimedTaskIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

@Entity(tableName = "reward_transactions")
data class RewardTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val coinsDelta: Long = 0L,
    val cashDeltaPhp: Double = 0.0,
    val statusLabel: String = "Credited",
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun typeEnum(): RewardTxType =
        runCatching { RewardTxType.valueOf(type) }.getOrDefault(RewardTxType.EARNED)
}
