package com.example.data.repository

import com.example.data.local.DramaCatalog
import com.example.data.local.MeloDao
import com.example.data.local.PlayerPreferences
import com.example.data.local.PlayerPreferencesRepository
import com.example.data.model.AudioTrack
import com.example.data.model.EarningsRules
import com.example.data.model.EpisodeCommentEntity
import com.example.data.model.EpisodeStateEntity
import com.example.data.model.PayoutMethod
import com.example.data.model.RewardTransactionEntity
import com.example.data.model.RewardTxType
import com.example.data.model.SeriesStateEntity
import com.example.data.model.SubtitleLanguage
import com.example.data.model.WalletStateEntity
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MeloRepository(
    private val dao: MeloDao,
    private val prefs: PlayerPreferencesRepository,
) {
    val seriesStates: Flow<List<SeriesStateEntity>> = dao.observeSeriesStates()
    val episodeStates: Flow<List<EpisodeStateEntity>> = dao.observeEpisodeStates()
    val comments: Flow<List<EpisodeCommentEntity>> = dao.observeAllComments()
    val wallet: Flow<WalletStateEntity?> = dao.observeWallet()
    val transactions: Flow<List<RewardTransactionEntity>> = dao.observeTransactions()
    val preferences: Flow<PlayerPreferences> = prefs.preferences

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun yesterdayKey(): String {
        val cal = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, -1)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    suspend fun ensureSeeded() {
        if (dao.getCommentCount() == 0) {
            dao.insertComments(DramaCatalog.seedComments)
        }
        if (dao.getWallet() == null) {
            dao.upsertWallet(WalletStateEntity())
            dao.insertTransaction(
                RewardTransactionEntity(
                    type = RewardTxType.EARNED.name,
                    title = "New viewer welcome bonus",
                    coinsDelta = 12_500L,
                    statusLabel = "Credited",
                ),
            )
        }
    }

    private suspend fun getOrCreateWallet(): WalletStateEntity {
        val existing = dao.getWallet() ?: WalletStateEntity().also { dao.upsertWallet(it) }
        val today = todayKey()
        return if (existing.lastWatchDayKey != today) {
            existing.copy(
                watchSecondsToday = 0,
                lastWatchDayKey = today,
                claimedMilestoneIdsCsv = "",
            ).also { dao.upsertWallet(it) }
        } else {
            existing
        }
    }

    suspend fun toggleSaveSeries(seriesId: String): Boolean {
        val existing = dao.getSeriesState(seriesId)
        val nextSaved = !(existing?.isSaved ?: false)
        dao.upsertSeriesState(
            (existing ?: SeriesStateEntity(seriesId = seriesId)).copy(
                isSaved = nextSaved,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return nextSaved
    }

    suspend fun updateWatchProgress(
        seriesId: String,
        episodeId: String,
        episodeNumber: Int,
        progress: Float,
    ) {
        val clamped = progress.coerceIn(0f, 1f)
        val now = System.currentTimeMillis()
        val existingEpisode = dao.getEpisodeState(episodeId)
        dao.upsertEpisodeState(
            (existingEpisode ?: EpisodeStateEntity(episodeId = episodeId, seriesId = seriesId)).copy(
                progress = maxOf(clamped, if (clamped < 0.05f) 0f else clamped),
                isCompleted = (existingEpisode?.isCompleted == true) || clamped >= 0.96f,
                updatedAt = now,
            ),
        )
        val existingSeries = dao.getSeriesState(seriesId)
        dao.upsertSeriesState(
            (existingSeries ?: SeriesStateEntity(seriesId = seriesId)).copy(
                lastEpisodeNumber = episodeNumber,
                lastProgress = clamped,
                updatedAt = now,
            ),
        )
    }

    suspend fun recordWatchSeconds(seconds: Int, awardCycleCoins: Boolean): Long {
        val wallet = getOrCreateWallet()
        val coinsToAdd = if (awardCycleCoins) EarningsRules.WATCH_CYCLE_COINS else 0L
        val updated = wallet.copy(
            watchSecondsToday = wallet.watchSecondsToday + seconds,
            coinsBalance = wallet.coinsBalance + coinsToAdd,
            lifetimeCoinsEarned = wallet.lifetimeCoinsEarned + coinsToAdd,
            lastWatchDayKey = todayKey(),
        )
        dao.upsertWallet(updated)
        if (coinsToAdd > 0L) {
            dao.insertTransaction(
                RewardTransactionEntity(
                    type = RewardTxType.EARNED.name,
                    title = "Watch-to-earn coin ring",
                    coinsDelta = coinsToAdd,
                    statusLabel = "Credited",
                ),
            )
        }
        return coinsToAdd
    }

    suspend fun recordRewardedAdBonus(coins: Long): Long {
        val wallet = getOrCreateWallet()
        dao.upsertWallet(
            wallet.copy(
                coinsBalance = wallet.coinsBalance + coins,
                lifetimeCoinsEarned = wallet.lifetimeCoinsEarned + coins,
            ),
        )
        dao.insertTransaction(
            RewardTransactionEntity(
                type = RewardTxType.EARNED.name,
                title = "Rewarded video ad",
                coinsDelta = coins,
                statusLabel = "Credited",
            ),
        )
        return coins
    }

    suspend fun claimDailyCheckIn(): Result<Long> {
        val wallet = getOrCreateWallet()
        val today = todayKey()
        if (wallet.lastCheckInDayKey == today) {
            return Result.failure(IllegalStateException("Already checked in today"))
        }
        val nextStreak = if (wallet.lastCheckInDayKey == yesterdayKey()) {
            (wallet.checkInStreak % 7) + 1
        } else {
            1
        }
        val reward = EarningsRules.dailyCheckInRewards[(nextStreak - 1).coerceIn(0, 6)]
        dao.upsertWallet(
            wallet.copy(
                coinsBalance = wallet.coinsBalance + reward,
                lifetimeCoinsEarned = wallet.lifetimeCoinsEarned + reward,
                checkInStreak = nextStreak,
                lastCheckInDayKey = today,
            ),
        )
        dao.insertTransaction(
            RewardTransactionEntity(
                type = RewardTxType.EARNED.name,
                title = "Day $nextStreak daily check-in",
                coinsDelta = reward,
                statusLabel = "Credited",
            ),
        )
        return Result.success(reward)
    }

    suspend fun claimMilestone(milestoneId: String): Result<Long> {
        val milestone = EarningsRules.watchMilestones.firstOrNull { it.id == milestoneId }
            ?: return Result.failure(IllegalArgumentException("Milestone not found"))
        val wallet = getOrCreateWallet()
        val claimed = wallet.claimedMilestones()
        if (milestoneId in claimed) {
            return Result.failure(IllegalStateException("Already claimed today"))
        }
        if (wallet.watchSecondsToday < milestone.targetSeconds) {
            return Result.failure(IllegalStateException("Keep watching to unlock this bonus"))
        }
        val nextClaimed = (claimed + milestoneId).joinToString(",")
        dao.upsertWallet(
            wallet.copy(
                coinsBalance = wallet.coinsBalance + milestone.rewardCoins,
                lifetimeCoinsEarned = wallet.lifetimeCoinsEarned + milestone.rewardCoins,
                claimedMilestoneIdsCsv = nextClaimed,
            ),
        )
        dao.insertTransaction(
            RewardTransactionEntity(
                type = RewardTxType.EARNED.name,
                title = milestone.title,
                coinsDelta = milestone.rewardCoins.toLong(),
                statusLabel = "Credited",
            ),
        )
        return Result.success(milestone.rewardCoins.toLong())
    }

    suspend fun claimStarterTask(taskId: String): Result<Long> {
        val task = EarningsRules.starterTasks.firstOrNull { it.id == taskId }
            ?: return Result.failure(IllegalArgumentException("Task not found"))
        val wallet = getOrCreateWallet()
        val claimed = wallet.claimedTasks()
        if (taskId in claimed) {
            return Result.failure(IllegalStateException("Task already claimed"))
        }
        val nextClaimed = (claimed + taskId).joinToString(",")
        dao.upsertWallet(
            wallet.copy(
                coinsBalance = wallet.coinsBalance + task.rewardCoins,
                lifetimeCoinsEarned = wallet.lifetimeCoinsEarned + task.rewardCoins,
                claimedTaskIdsCsv = nextClaimed,
            ),
        )
        dao.insertTransaction(
            RewardTransactionEntity(
                type = RewardTxType.EARNED.name,
                title = "Task: ${task.title}",
                coinsDelta = task.rewardCoins.toLong(),
                statusLabel = "Credited",
            ),
        )
        return Result.success(task.rewardCoins.toLong())
    }

    suspend fun bindReferralCode(rawCode: String): Result<Long> {
        val code = rawCode.trim().uppercase(Locale.US)
        if (code.length < 5) {
            return Result.failure(IllegalArgumentException("Enter a valid invite code (at least 5 characters)."))
        }
        val wallet = getOrCreateWallet()
        if (wallet.boundReferralCode.isNotEmpty()) {
            return Result.failure(IllegalStateException("Invite code already applied."))
        }
        if (code == wallet.myReferralCode.uppercase(Locale.US)) {
            return Result.failure(IllegalArgumentException("You cannot use your own invite code."))
        }
        val bonus = EarningsRules.REFERRAL_BIND_BONUS
        dao.upsertWallet(
            wallet.copy(
                coinsBalance = wallet.coinsBalance + bonus,
                lifetimeCoinsEarned = wallet.lifetimeCoinsEarned + bonus,
                boundReferralCode = code,
            ),
        )
        dao.insertTransaction(
            RewardTransactionEntity(
                type = RewardTxType.EARNED.name,
                title = "Referral code ($code)",
                coinsDelta = bonus,
                statusLabel = "Credited",
            ),
        )
        return Result.success(bonus)
    }

    suspend fun convertCoinsToCash(coinsToConvert: Long): Result<Double> {
        if (coinsToConvert < EarningsRules.COINS_PER_PHP) {
            return Result.failure(IllegalArgumentException("Minimum conversion is 10,000 coins (₱1.00)."))
        }
        val wallet = getOrCreateWallet()
        val usableCoins = (coinsToConvert / EarningsRules.COINS_PER_PHP) * EarningsRules.COINS_PER_PHP
        if (usableCoins > wallet.coinsBalance) {
            return Result.failure(IllegalArgumentException("Not enough coins."))
        }
        val cashAdded = usableCoins.toDouble() / EarningsRules.COINS_PER_PHP.toDouble()
        dao.upsertWallet(
            wallet.copy(
                coinsBalance = wallet.coinsBalance - usableCoins,
                cashBalancePhp = wallet.cashBalancePhp + cashAdded,
            ),
        )
        dao.insertTransaction(
            RewardTransactionEntity(
                type = RewardTxType.CONVERTED.name,
                title = "Converted ${"%,d".format(usableCoins)} coins",
                coinsDelta = -usableCoins,
                cashDeltaPhp = cashAdded,
                statusLabel = "Converted",
            ),
        )
        return Result.success(cashAdded)
    }

    suspend fun requestDemoWithdrawal(
        amountPhp: Double,
        method: PayoutMethod,
        accountInput: String,
    ): Result<Unit> {
        val account = accountInput.trim()
        if (account.length < 7) {
            return Result.failure(IllegalArgumentException("Enter a valid ${method.label} mobile number or account."))
        }
        val wallet = getOrCreateWallet()
        if (amountPhp <= 0.0 || amountPhp > wallet.cashBalancePhp + 0.0001) {
            return Result.failure(IllegalArgumentException("Insufficient converted cash balance."))
        }
        val nextCash = (wallet.cashBalancePhp - amountPhp).coerceAtLeast(0.0)
        dao.upsertWallet(wallet.copy(cashBalancePhp = nextCash))
        val masked = if (account.length > 4) "•••${account.takeLast(4)}" else account
        dao.insertTransaction(
            RewardTransactionEntity(
                type = RewardTxType.WITHDRAWAL.name,
                title = "${method.label} payout ($masked)",
                cashDeltaPhp = -amountPhp,
                statusLabel = "Demo Pending",
            ),
        )
        return Result.success(Unit)
    }

    suspend fun markSwitchedSubtitlesOnce() {
        val wallet = getOrCreateWallet()
        if (!wallet.switchedSubtitlesOnce) {
            dao.upsertWallet(wallet.copy(switchedSubtitlesOnce = true))
        }
    }

    suspend fun toggleLikeEpisode(seriesId: String, episodeId: String): Boolean {
        val existing = dao.getEpisodeState(episodeId)
        val nextLiked = !(existing?.isLiked ?: false)
        dao.upsertEpisodeState(
            (existing ?: EpisodeStateEntity(episodeId = episodeId, seriesId = seriesId)).copy(
                isLiked = nextLiked,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return nextLiked
    }

    suspend fun toggleOfflineEpisode(seriesId: String, episodeId: String): Boolean {
        val existing = dao.getEpisodeState(episodeId)
        val nextOffline = !(existing?.isOfflineSaved ?: false)
        dao.upsertEpisodeState(
            (existing ?: EpisodeStateEntity(episodeId = episodeId, seriesId = seriesId)).copy(
                isOfflineSaved = nextOffline,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return nextOffline
    }

    suspend fun addComment(episodeId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        dao.insertComment(
            EpisodeCommentEntity(
                episodeId = episodeId,
                author = "You",
                text = trimmed,
                likesCount = 1,
                isMine = true,
            ),
        )
    }

    suspend fun deleteComment(id: Long) {
        dao.deleteCommentById(id)
    }

    suspend fun setSubtitleLanguage(lang: SubtitleLanguage) = prefs.setSubtitleLanguage(lang)
    suspend fun setAudioTrack(track: AudioTrack) = prefs.setAudioTrack(track)
    suspend fun setAutoPlayNext(enabled: Boolean) = prefs.setAutoPlayNext(enabled)
    suspend fun setShowCaptions(enabled: Boolean) = prefs.setShowCaptions(enabled)
    suspend fun setPlaybackSpeed(speed: Float) = prefs.setPlaybackSpeed(speed)

    suspend fun resetAllData() {
        dao.clearSeriesStates()
        dao.clearEpisodeStates()
        dao.clearComments()
        dao.clearWallet()
        dao.clearTransactions()
        dao.insertComments(DramaCatalog.seedComments)
        dao.upsertWallet(WalletStateEntity())
        dao.insertTransaction(
            RewardTransactionEntity(
                type = RewardTxType.EARNED.name,
                title = "New viewer welcome bonus",
                coinsDelta = 12_500L,
                statusLabel = "Credited",
            ),
        )
        prefs.resetAll()
    }
}
