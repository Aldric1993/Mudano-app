package com.example.data.remote

import com.example.data.model.EarningsRules
import com.example.data.model.EpisodeStateEntity
import com.example.data.model.PayoutMethod
import com.example.data.model.RewardTxType
import com.example.data.model.SeriesStateEntity
import com.example.data.model.WalletStateEntity
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val userIdProvider: () -> String?,
) {
    private fun requireUserId(): String =
        userIdProvider()?.takeIf { it.isNotBlank() }
            ?: error("You must sign in to sync your Mudano AI Box account.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun walletDoc(uid: String) = userDoc(uid).collection("wallet").document("main")
    private fun seriesStatesCol(uid: String) = userDoc(uid).collection("seriesStates")
    private fun episodeStatesCol(uid: String) = userDoc(uid).collection("episodeStates")
    private fun transactionsCol(uid: String) = userDoc(uid).collection("transactions")
    private fun commentsCol(episodeId: String) =
        db.collection("episodes").document(episodeId).collection("comments")
    private fun submissionsCol() = db.collection("dramaSubmissions")
    private fun publishedDramasCol() = db.collection("publishedDramas")

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun yesterdayKey(): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun referralCodeFor(uid: String): String {
        val suffix = uid.filter { it.isLetterOrDigit() }.take(6).uppercase(Locale.US)
            .ifEmpty { "WATCH1" }
        return "MU-$suffix"
    }

    // ------------------------------------------------------------------
    // Live Streams
    // ------------------------------------------------------------------
    fun observeWallet(): Flow<WalletStateEntity?> {
        val uid = userIdProvider()?.takeIf { it.isNotBlank() } ?: return flowOf(null)
        val path = "users/$uid/wallet/main"
        val fallbackCode = referralCodeFor(uid)
        return walletDoc(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                if (!snapshot.exists()) return@map null
                snapshot.toObject(
                    FirestoreWallet::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )?.toEntity(fallbackCode)
            }
            .catch { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err as? Exception ?: RuntimeException(err), OperationType.GET, path)
                emit(null)
            }
    }

    fun observeSeriesStates(): Flow<List<SeriesStateEntity>> {
        val uid = userIdProvider()?.takeIf { it.isNotBlank() } ?: return flowOf(emptyList())
        val path = "users/$uid/seriesStates"
        return seriesStatesCol(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreSeriesState::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )?.toEntity()
                }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err as? Exception ?: RuntimeException(err), OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeEpisodeStates(): Flow<List<EpisodeStateEntity>> {
        val uid = userIdProvider()?.takeIf { it.isNotBlank() } ?: return flowOf(emptyList())
        val path = "users/$uid/episodeStates"
        return episodeStatesCol(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreEpisodeState::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )?.toEntity()
                }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err as? Exception ?: RuntimeException(err), OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeTransactions(): Flow<List<FirestoreTransaction>> {
        val uid = userIdProvider()?.takeIf { it.isNotBlank() } ?: return flowOf(emptyList())
        val path = "users/$uid/transactions"
        return transactionsCol(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(80)
            .snapshots(MetadataChanges.INCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err as? Exception ?: RuntimeException(err), OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeComments(episodeId: String): Flow<List<FirestoreComment>> {
        if (userIdProvider().isNullOrBlank() || episodeId.isBlank()) return flowOf(emptyList())
        val path = "episodes/$episodeId/comments"
        return commentsCol(episodeId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .snapshots(MetadataChanges.INCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err as? Exception ?: RuntimeException(err), OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observePublishedDramas(): Flow<List<FirestorePublishedDrama>> {
        if (userIdProvider().isNullOrBlank()) return flowOf(emptyList())
        val path = "publishedDramas"
        return publishedDramasCol()
            .snapshots(MetadataChanges.INCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestorePublishedDrama::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err as? Exception ?: RuntimeException(err), OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeMySubmissions(): Flow<List<FirestoreDramaSubmission>> {
        val uid = userIdProvider()?.takeIf { it.isNotBlank() } ?: return flowOf(emptyList())
        val path = "dramaSubmissions"
        return submissionsCol()
            .whereEqualTo("creatorId", uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreDramaSubmission::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err as? Exception ?: RuntimeException(err), OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeAllSubmissionsForAdmin(): Flow<List<FirestoreDramaSubmission>> {
        if (userIdProvider().isNullOrBlank()) return flowOf(emptyList())
        val path = "dramaSubmissions"
        return submissionsCol()
            .snapshots(MetadataChanges.INCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreDramaSubmission::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err as? Exception ?: RuntimeException(err), OperationType.LIST, path)
                emit(emptyList())
            }
    }

    // ------------------------------------------------------------------
    // Account bootstrap
    // ------------------------------------------------------------------
    suspend fun ensureAccountInitialized(
        displayName: String,
        email: String,
        photoUrl: String,
    ): Result<Unit> {
        val uid = requireUserId()
        val refCode = referralCodeFor(uid)
        val cleanName = displayName.trim().ifEmpty { "Mudano Watcher" }.take(80)
        val cleanEmail = email.trim().take(160)
        val cleanPhoto = photoUrl.trim().take(512)
        val userPath = "users/$uid"
        val walletPath = "users/$uid/wallet/main"

        return try {
            val existingUser = userDoc(uid).get().await()
            if (!existingUser.exists()) {
                val profileData = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to cleanEmail,
                    "photoUrl" to cleanPhoto,
                    "referralCode" to refCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userDoc(uid).set(profileData).await()
            } else {
                val currentName = existingUser.getString("displayName").orEmpty()
                val currentEmail = existingUser.getString("email").orEmpty()
                val currentPhoto = existingUser.getString("photoUrl").orEmpty()
                if (currentName != cleanName || currentEmail != cleanEmail || currentPhoto != cleanPhoto) {
                    userDoc(uid).update(
                        mapOf(
                            "displayName" to cleanName,
                            "email" to cleanEmail,
                            "photoUrl" to cleanPhoto,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            }

            val existingWallet = walletDoc(uid).get().await()
            if (!existingWallet.exists()) {
                val walletData = newWalletCreateMap(refCode, todayKey())
                val txId = "welcome_${UUID.randomUUID().toString().take(8)}"
                val txData = transactionCreateMap(
                    type = RewardTxType.EARNED,
                    title = "New viewer welcome bonus",
                    coinsDelta = 12_500L,
                    cashDeltaPhp = 0.0,
                    statusLabel = "Credited",
                )
                db.runBatch { batch ->
                    batch.set(walletDoc(uid), walletData)
                    batch.set(transactionsCol(uid).document(txId), txData)
                }.await()
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$userPath | $walletPath")
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------
    // Series & Episode state mutations
    // ------------------------------------------------------------------
    suspend fun toggleSaveSeries(seriesId: String): Result<Boolean> {
        val uid = requireUserId()
        val path = "users/$uid/seriesStates/$seriesId"
        return try {
            val docRef = seriesStatesCol(uid).document(seriesId)
            val saved = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val nextSaved = !(snap.getBoolean("saved") ?: false)
                if (!snap.exists()) {
                    tx.set(
                        docRef,
                        mapOf(
                            "seriesId" to seriesId,
                            "saved" to nextSaved,
                            "lastEpisodeNumber" to 1L,
                            "lastProgress" to 0.0,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    tx.update(
                        docRef,
                        mapOf(
                            "saved" to nextSaved,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                nextSaved
            }.await()
            Result.success(saved)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLikeEpisode(seriesId: String, episodeId: String): Result<Boolean> {
        val uid = requireUserId()
        val path = "users/$uid/episodeStates/$episodeId"
        return try {
            val docRef = episodeStatesCol(uid).document(episodeId)
            val liked = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val nextLiked = !(snap.getBoolean("liked") ?: false)
                if (!snap.exists()) {
                    tx.set(
                        docRef,
                        mapOf(
                            "episodeId" to episodeId,
                            "seriesId" to seriesId,
                            "liked" to nextLiked,
                            "offlineSaved" to false,
                            "progress" to 0.0,
                            "completed" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    tx.update(
                        docRef,
                        mapOf(
                            "liked" to nextLiked,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                nextLiked
            }.await()
            Result.success(liked)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleOfflineEpisode(seriesId: String, episodeId: String): Result<Boolean> {
        val uid = requireUserId()
        val path = "users/$uid/episodeStates/$episodeId"
        return try {
            val docRef = episodeStatesCol(uid).document(episodeId)
            val offlineSaved = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val nextOffline = !(snap.getBoolean("offlineSaved") ?: false)
                if (!snap.exists()) {
                    tx.set(
                        docRef,
                        mapOf(
                            "episodeId" to episodeId,
                            "seriesId" to seriesId,
                            "liked" to false,
                            "offlineSaved" to nextOffline,
                            "progress" to 0.0,
                            "completed" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    tx.update(
                        docRef,
                        mapOf(
                            "offlineSaved" to nextOffline,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                nextOffline
            }.await()
            Result.success(offlineSaved)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWatchProgress(
        seriesId: String,
        episodeId: String,
        episodeNumber: Int,
        progress: Float,
    ): Result<Unit> {
        val uid = requireUserId()
        val clamped = progress.coerceIn(0f, 1f).toDouble()
        val safeProgress = if (clamped < 0.05) 0.0 else clamped
        val path = "users/$uid/episodeStates/$episodeId"
        return try {
            val epRef = episodeStatesCol(uid).document(episodeId)
            val srRef = seriesStatesCol(uid).document(seriesId)
            db.runTransaction { tx ->
                val epSnap = tx.get(epRef)
                val srSnap = tx.get(srRef)
                val completed = (epSnap.getBoolean("completed") == true) || clamped >= 0.96
                if (!epSnap.exists()) {
                    tx.set(
                        epRef,
                        mapOf(
                            "episodeId" to episodeId,
                            "seriesId" to seriesId,
                            "liked" to false,
                            "offlineSaved" to false,
                            "progress" to safeProgress,
                            "completed" to completed,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    val prev = epSnap.getDouble("progress") ?: 0.0
                    tx.update(
                        epRef,
                        mapOf(
                            "progress" to maxOf(safeProgress, prev),
                            "completed" to completed,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                if (!srSnap.exists()) {
                    tx.set(
                        srRef,
                        mapOf(
                            "seriesId" to seriesId,
                            "saved" to false,
                            "lastEpisodeNumber" to episodeNumber.toLong().coerceAtLeast(1L),
                            "lastProgress" to clamped,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    tx.update(
                        srRef,
                        mapOf(
                            "lastEpisodeNumber" to episodeNumber.toLong().coerceAtLeast(1L),
                            "lastProgress" to clamped,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------
    // Demo wallet mutations
    // ------------------------------------------------------------------
    private fun loadOrInitWallet(
        tx: com.google.firebase.firestore.Transaction,
        uid: String,
    ): Pair<FirestoreWallet, Boolean> {
        val ref = walletDoc(uid)
        val snap = tx.get(ref)
        val today = todayKey()
        if (!snap.exists()) {
            return FirestoreWallet(
                myReferralCode = referralCodeFor(uid),
                lastWatchDayKey = today,
            ) to false
        }
        val current = snap.toObject(FirestoreWallet::class.java)
            ?: FirestoreWallet(myReferralCode = referralCodeFor(uid), lastWatchDayKey = today)
        val normalized = if (current.lastWatchDayKey != today) {
            current.copy(
                watchSecondsToday = 0L,
                lastWatchDayKey = today,
                claimedMilestoneIds = emptyList(),
            )
        } else {
            current
        }
        return normalized to true
    }

    suspend fun recordWatchSeconds(seconds: Int, awardCycleCoins: Boolean): Result<Long> {
        val uid = requireUserId()
        val path = "users/$uid/wallet/main"
        val coinsToAdd = if (awardCycleCoins) EarningsRules.WATCH_CYCLE_COINS else 0L
        return try {
            val earned = db.runTransaction { tx ->
                val (wallet, exists) = loadOrInitWallet(tx, uid)
                val nextWatch = (wallet.watchSecondsToday + seconds).coerceAtMost(86_400L)
                val nextCoins = (wallet.coinsBalance + coinsToAdd).coerceAtMost(100_000_000L)
                val nextLifetime = (wallet.lifetimeCoinsEarned + coinsToAdd).coerceAtMost(100_000_000L)
                if (!exists) {
                    tx.set(
                        walletDoc(uid),
                        walletCreateMap(
                            wallet.copy(
                                watchSecondsToday = nextWatch,
                                coinsBalance = nextCoins,
                                lifetimeCoinsEarned = nextLifetime,
                                lastWatchDayKey = todayKey(),
                            ),
                        ),
                    )
                } else {
                    tx.update(
                        walletDoc(uid),
                        mapOf(
                            "watchSecondsToday" to nextWatch,
                            "coinsBalance" to nextCoins,
                            "lifetimeCoinsEarned" to nextLifetime,
                            "lastWatchDayKey" to todayKey(),
                            "claimedMilestoneIds" to wallet.claimedMilestoneIds,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                if (coinsToAdd > 0L) {
                    tx.set(
                        transactionsCol(uid).document(),
                        transactionCreateMap(
                            type = RewardTxType.EARNED,
                            title = "Watch-to-earn coin ring",
                            coinsDelta = coinsToAdd,
                            cashDeltaPhp = 0.0,
                            statusLabel = "Credited",
                        ),
                    )
                }
                coinsToAdd
            }.await()
            Result.success(earned)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordRewardedAdBonus(coins: Long): Result<Long> {
        val uid = requireUserId()
        val path = "users/$uid/wallet/main"
        return try {
            db.runTransaction { tx ->
                val (wallet, exists) = loadOrInitWallet(tx, uid)
                val nextCoins = (wallet.coinsBalance + coins).coerceAtMost(100_000_000L)
                val nextLifetime = (wallet.lifetimeCoinsEarned + coins).coerceAtMost(100_000_000L)
                if (!exists) {
                    tx.set(walletDoc(uid), walletCreateMap(wallet.copy(coinsBalance = nextCoins, lifetimeCoinsEarned = nextLifetime)))
                } else {
                    tx.update(
                        walletDoc(uid),
                        mapOf(
                            "coinsBalance" to nextCoins,
                            "lifetimeCoinsEarned" to nextLifetime,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                tx.set(
                    transactionsCol(uid).document(),
                    transactionCreateMap(
                        type = RewardTxType.EARNED,
                        title = "Rewarded video ad",
                        coinsDelta = coins,
                        cashDeltaPhp = 0.0,
                        statusLabel = "Credited",
                    ),
                )
            }.await()
            Result.success(coins)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun claimDailyCheckIn(): Result<Long> {
        val uid = requireUserId()
        val path = "users/$uid/wallet/main"
        val today = todayKey()
        val yesterday = yesterdayKey()
        return try {
            val reward = db.runTransaction { tx ->
                val (wallet, exists) = loadOrInitWallet(tx, uid)
                if (wallet.lastCheckInDayKey == today) {
                    throw IllegalStateException("Already checked in today")
                }
                val nextStreak = if (wallet.lastCheckInDayKey == yesterday) {
                    ((wallet.checkInStreak % 7L) + 1L)
                } else {
                    1L
                }
                val bonus = EarningsRules.dailyCheckInRewards[(nextStreak.toInt() - 1).coerceIn(0, 6)]
                val nextCoins = (wallet.coinsBalance + bonus).coerceAtMost(100_000_000L)
                val nextLifetime = (wallet.lifetimeCoinsEarned + bonus).coerceAtMost(100_000_000L)
                if (!exists) {
                    tx.set(
                        walletDoc(uid),
                        walletCreateMap(
                            wallet.copy(
                                coinsBalance = nextCoins,
                                lifetimeCoinsEarned = nextLifetime,
                                checkInStreak = nextStreak,
                                lastCheckInDayKey = today,
                            ),
                        ),
                    )
                } else {
                    tx.update(
                        walletDoc(uid),
                        mapOf(
                            "coinsBalance" to nextCoins,
                            "lifetimeCoinsEarned" to nextLifetime,
                            "checkInStreak" to nextStreak,
                            "lastCheckInDayKey" to today,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                tx.set(
                    transactionsCol(uid).document(),
                    transactionCreateMap(
                        type = RewardTxType.EARNED,
                        title = "Day $nextStreak daily check-in",
                        coinsDelta = bonus,
                        cashDeltaPhp = 0.0,
                        statusLabel = "Credited",
                    ),
                )
                bonus
            }.await()
            Result.success(reward)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (e !is IllegalStateException) {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
            Result.failure(e)
        }
    }

    suspend fun claimMilestone(milestoneId: String): Result<Long> {
        val milestone = EarningsRules.watchMilestones.firstOrNull { it.id == milestoneId }
            ?: return Result.failure(IllegalArgumentException("Milestone not found"))
        val uid = requireUserId()
        val path = "users/$uid/wallet/main"
        return try {
            val bonus = db.runTransaction { tx ->
                val (wallet, exists) = loadOrInitWallet(tx, uid)
                if (milestoneId in wallet.claimedMilestoneIds) {
                    throw IllegalStateException("Already claimed today")
                }
                if (wallet.watchSecondsToday < milestone.targetSeconds) {
                    throw IllegalStateException("Keep watching to unlock this bonus")
                }
                val reward = milestone.rewardCoins.toLong()
                val nextClaimed = (wallet.claimedMilestoneIds + milestoneId).distinct().take(20)
                val nextCoins = (wallet.coinsBalance + reward).coerceAtMost(100_000_000L)
                val nextLifetime = (wallet.lifetimeCoinsEarned + reward).coerceAtMost(100_000_000L)
                if (!exists) {
                    tx.set(
                        walletDoc(uid),
                        walletCreateMap(
                            wallet.copy(
                                coinsBalance = nextCoins,
                                lifetimeCoinsEarned = nextLifetime,
                                claimedMilestoneIds = nextClaimed,
                            ),
                        ),
                    )
                } else {
                    tx.update(
                        walletDoc(uid),
                        mapOf(
                            "coinsBalance" to nextCoins,
                            "lifetimeCoinsEarned" to nextLifetime,
                            "claimedMilestoneIds" to nextClaimed,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                tx.set(
                    transactionsCol(uid).document(),
                    transactionCreateMap(
                        type = RewardTxType.EARNED,
                        title = milestone.title,
                        coinsDelta = reward,
                        cashDeltaPhp = 0.0,
                        statusLabel = "Credited",
                    ),
                )
                reward
            }.await()
            Result.success(bonus)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (e !is IllegalStateException) {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
            Result.failure(e)
        }
    }

    suspend fun claimStarterTask(taskId: String): Result<Long> {
        val task = EarningsRules.starterTasks.firstOrNull { it.id == taskId }
            ?: return Result.failure(IllegalArgumentException("Task not found"))
        val uid = requireUserId()
        val path = "users/$uid/wallet/main"
        return try {
            val bonus = db.runTransaction { tx ->
                val (wallet, exists) = loadOrInitWallet(tx, uid)
                if (taskId in wallet.claimedTaskIds) {
                    throw IllegalStateException("Task already claimed")
                }
                val reward = task.rewardCoins.toLong()
                val nextClaimed = (wallet.claimedTaskIds + taskId).distinct().take(20)
                val nextCoins = (wallet.coinsBalance + reward).coerceAtMost(100_000_000L)
                val nextLifetime = (wallet.lifetimeCoinsEarned + reward).coerceAtMost(100_000_000L)
                if (!exists) {
                    tx.set(
                        walletDoc(uid),
                        walletCreateMap(
                            wallet.copy(
                                coinsBalance = nextCoins,
                                lifetimeCoinsEarned = nextLifetime,
                                claimedTaskIds = nextClaimed,
                            ),
                        ),
                    )
                } else {
                    tx.update(
                        walletDoc(uid),
                        mapOf(
                            "coinsBalance" to nextCoins,
                            "lifetimeCoinsEarned" to nextLifetime,
                            "claimedTaskIds" to nextClaimed,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                tx.set(
                    transactionsCol(uid).document(),
                    transactionCreateMap(
                        type = RewardTxType.EARNED,
                        title = "Task: ${task.title}",
                        coinsDelta = reward,
                        cashDeltaPhp = 0.0,
                        statusLabel = "Credited",
                    ),
                )
                reward
            }.await()
            Result.success(bonus)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (e !is IllegalStateException) {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
            Result.failure(e)
        }
    }

    suspend fun bindReferralCode(rawCode: String): Result<Long> {
        val code = rawCode.trim().uppercase(Locale.US).take(24)
        if (code.length < 5) {
            return Result.failure(IllegalArgumentException("Enter a valid invite code (at least 5 characters)."))
        }
        val uid = requireUserId()
        val path = "users/$uid/wallet/main"
        return try {
            val bonus = db.runTransaction { tx ->
                val (wallet, exists) = loadOrInitWallet(tx, uid)
                if (wallet.boundReferralCode.isNotEmpty()) {
                    throw IllegalStateException("Invite code already applied.")
                }
                if (code == wallet.myReferralCode.uppercase(Locale.US)) {
                    throw IllegalArgumentException("You cannot use your own invite code.")
                }
                val reward = EarningsRules.REFERRAL_BIND_BONUS
                val nextCoins = (wallet.coinsBalance + reward).coerceAtMost(100_000_000L)
                val nextLifetime = (wallet.lifetimeCoinsEarned + reward).coerceAtMost(100_000_000L)
                if (!exists) {
                    tx.set(
                        walletDoc(uid),
                        walletCreateMap(
                            wallet.copy(
                                coinsBalance = nextCoins,
                                lifetimeCoinsEarned = nextLifetime,
                                boundReferralCode = code,
                            ),
                        ),
                    )
                } else {
                    tx.update(
                        walletDoc(uid),
                        mapOf(
                            "coinsBalance" to nextCoins,
                            "lifetimeCoinsEarned" to nextLifetime,
                            "boundReferralCode" to code,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                tx.set(
                    transactionsCol(uid).document(),
                    transactionCreateMap(
                        type = RewardTxType.EARNED,
                        title = "Referral code ($code)",
                        coinsDelta = reward,
                        cashDeltaPhp = 0.0,
                        statusLabel = "Credited",
                    ),
                )
                reward
            }.await()
            Result.success(bonus)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (e !is IllegalStateException && e !is IllegalArgumentException) {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
            Result.failure(e)
        }
    }

    suspend fun convertCoinsToCash(coinsToConvert: Long): Result<Double> {
        if (coinsToConvert < EarningsRules.COINS_PER_PHP) {
            return Result.failure(IllegalArgumentException("Minimum conversion is 10,000 coins (₱1.00)."))
        }
        val uid = requireUserId()
        val path = "users/$uid/wallet/main"
        return try {
            val cashAdded = db.runTransaction { tx ->
                val (wallet, exists) = loadOrInitWallet(tx, uid)
                val usableCoins = (coinsToConvert / EarningsRules.COINS_PER_PHP) * EarningsRules.COINS_PER_PHP
                if (usableCoins > wallet.coinsBalance) {
                    throw IllegalArgumentException("Not enough coins.")
                }
                val added = usableCoins.toDouble() / EarningsRules.COINS_PER_PHP.toDouble()
                val nextCoins = (wallet.coinsBalance - usableCoins).coerceAtLeast(0L)
                val nextCash = (wallet.cashBalancePhp + added).coerceAtMost(1_000_000.0)
                if (!exists) {
                    tx.set(walletDoc(uid), walletCreateMap(wallet.copy(coinsBalance = nextCoins, cashBalancePhp = nextCash)))
                } else {
                    tx.update(
                        walletDoc(uid),
                        mapOf(
                            "coinsBalance" to nextCoins,
                            "cashBalancePhp" to nextCash,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                tx.set(
                    transactionsCol(uid).document(),
                    transactionCreateMap(
                        type = RewardTxType.CONVERTED,
                        title = "Converted ${"%,d".format(usableCoins)} coins",
                        coinsDelta = -usableCoins,
                        cashDeltaPhp = added,
                        statusLabel = "Converted",
                    ),
                )
                added
            }.await()
            Result.success(cashAdded)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (e !is IllegalArgumentException) {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
            Result.failure(e)
        }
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
        val uid = requireUserId()
        val path = "users/$uid/wallet/main"
        return try {
            db.runTransaction { tx ->
                val (wallet, exists) = loadOrInitWallet(tx, uid)
                if (amountPhp <= 0.0 || amountPhp > wallet.cashBalancePhp + 0.0001) {
                    throw IllegalArgumentException("Insufficient converted cash balance.")
                }
                val nextCash = (wallet.cashBalancePhp - amountPhp).coerceAtLeast(0.0)
                if (!exists) {
                    tx.set(walletDoc(uid), walletCreateMap(wallet.copy(cashBalancePhp = nextCash)))
                } else {
                    tx.update(
                        walletDoc(uid),
                        mapOf(
                            "cashBalancePhp" to nextCash,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                val masked = if (account.length > 4) "•••${account.takeLast(4)}" else account
                tx.set(
                    transactionsCol(uid).document(),
                    transactionCreateMap(
                        type = RewardTxType.WITHDRAWAL,
                        title = "${method.label} payout ($masked)",
                        coinsDelta = 0L,
                        cashDeltaPhp = -amountPhp,
                        statusLabel = "Demo Pending",
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (e !is IllegalArgumentException) {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
            Result.failure(e)
        }
    }

    suspend fun markSwitchedSubtitlesOnce(): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/wallet/main"
        return try {
            db.runTransaction { tx ->
                val (wallet, exists) = loadOrInitWallet(tx, uid)
                if (!wallet.switchedSubtitlesOnce) {
                    if (!exists) {
                        tx.set(walletDoc(uid), walletCreateMap(wallet.copy(switchedSubtitlesOnce = true)))
                    } else {
                        tx.update(
                            walletDoc(uid),
                            mapOf(
                                "switchedSubtitlesOnce" to true,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------
    // Shared episode comments (no email/PII)
    // ------------------------------------------------------------------
    suspend fun addComment(
        episodeId: String,
        authorName: String,
        text: String,
    ): Result<Unit> {
        val trimmed = text.trim().take(400)
        if (trimmed.isEmpty()) return Result.success(Unit)
        val uid = requireUserId()
        val safeAuthor = authorName.trim().ifEmpty { "Watcher" }.take(60)
        val path = "episodes/$episodeId/comments"
        return try {
            val payload = mapOf(
                "episodeId" to episodeId,
                "authorId" to uid,
                "authorName" to safeAuthor,
                "text" to trimmed,
                "likesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            commentsCol(episodeId).document().set(payload).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(episodeId: String, commentDocId: String): Result<Unit> {
        val path = "episodes/$episodeId/comments/$commentDocId"
        return try {
            commentsCol(episodeId).document(commentDocId).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------
    // Reset user data (preserves profile & wallet createdAt)
    // ------------------------------------------------------------------
    suspend fun resetAllData(): Result<Unit> {
        val uid = requireUserId()
        val refCode = referralCodeFor(uid)
        val path = "users/$uid"
        return try {
            val seriesDocs = seriesStatesCol(uid).get().await().documents
            val episodeDocs = episodeStatesCol(uid).get().await().documents
            val txDocs = transactionsCol(uid).get().await().documents
            val toDelete = (seriesDocs + episodeDocs + txDocs).map { it.reference }
            toDelete.chunked(400).forEach { chunk ->
                db.runBatch { batch ->
                    chunk.forEach { batch.delete(it) }
                }.await()
            }

            val walletSnap = walletDoc(uid).get().await()
            val today = todayKey()
            val welcomeTx = transactionCreateMap(
                type = RewardTxType.EARNED,
                title = "New viewer welcome bonus",
                coinsDelta = 12_500L,
                cashDeltaPhp = 0.0,
                statusLabel = "Credited",
            )
            db.runBatch { batch ->
                if (walletSnap.exists()) {
                    batch.update(
                        walletDoc(uid),
                        mapOf(
                            "coinsBalance" to 12_500L,
                            "lifetimeCoinsEarned" to 12_500L,
                            "cashBalancePhp" to 0.0,
                            "checkInStreak" to 0L,
                            "lastCheckInDayKey" to "",
                            "watchSecondsToday" to 0L,
                            "lastWatchDayKey" to today,
                            "claimedMilestoneIds" to emptyList<String>(),
                            "claimedTaskIds" to emptyList<String>(),
                            "myReferralCode" to refCode,
                            "boundReferralCode" to "",
                            "inviteCount" to 0L,
                            "switchedSubtitlesOnce" to false,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    batch.set(walletDoc(uid), newWalletCreateMap(refCode, today))
                }
                batch.set(transactionsCol(uid).document("welcome_${UUID.randomUUID().toString().take(8)}"), welcomeTx)
            }.await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------
    // Creator submissions & Admin catalog publishing
    // ------------------------------------------------------------------
    private fun validateSubmissionInput(input: DramaSubmissionInput): String? {
        val title = input.title.trim()
        val tagline = input.tagline.trim()
        val synopsis = input.synopsis.trim()
        val videoUrl = input.videoUrl.trim()
        val posterUrl = input.posterUrl.trim()
        return when {
            title.length < 2 -> "Enter a drama title (at least 2 characters)."
            tagline.length < 2 -> "Enter a short tagline."
            synopsis.length < 5 -> "Enter a brief synopsis."
            input.episodeTitle.trim().isEmpty() -> "Enter an episode title."
            input.episodeNumber !in 1..500 -> "Episode number must be between 1 and 500."
            input.durationSec !in 10..1800 -> "Duration must be between 10 and 1,800 seconds."
            !videoUrl.startsWith("https://") || videoUrl.length < 10 -> "Video URL must start with https://"
            posterUrl.isNotEmpty() && !posterUrl.startsWith("https://") -> "Poster URL must start with https://"
            !input.rightsConfirmed -> "Please confirm you own or hold rights to this video."
            else -> null
        }
    }

    suspend fun submitDrama(
        input: DramaSubmissionInput,
        creatorName: String,
    ): Result<Unit> {
        validateSubmissionInput(input)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        val uid = requireUserId()
        val safeGenre = if (input.genre.name == "ALL") "DRAMA" else input.genre.name
        val castList = input.castCsv.split(",")
            .map { it.trim().take(40) }
            .filter { it.isNotEmpty() }
            .take(10)
        val docRef = submissionsCol().document()
        val path = "dramaSubmissions/${docRef.id}"
        return try {
            val payload = mapOf(
                "title" to input.title.trim().take(80),
                "tagline" to input.tagline.trim().take(120),
                "synopsis" to input.synopsis.trim().take(600),
                "genre" to safeGenre,
                "audioBadge" to input.audioBadge.trim().ifEmpty { "Original · EN" }.take(40),
                "cast" to castList,
                "episodeNumber" to input.episodeNumber.toLong().coerceIn(1L, 500L),
                "episodeTitle" to input.episodeTitle.trim().take(80),
                "durationSec" to input.durationSec.toLong().coerceIn(10L, 1800L),
                "videoUrl" to input.videoUrl.trim().take(512),
                "posterUrl" to input.posterUrl.trim().take(512),
                "rightsConfirmed" to true,
                "creatorId" to uid,
                "creatorName" to creatorName.trim().ifEmpty { "Partner Creator" }.take(80),
                "status" to "pending",
                "reviewNote" to "",
                "publishedDramaId" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishDirectAsAdmin(
        input: DramaSubmissionInput,
        creatorName: String,
    ): Result<Unit> {
        validateSubmissionInput(input)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        val uid = requireUserId()
        val safeGenre = if (input.genre.name == "ALL") "DRAMA" else input.genre.name
        val castList = input.castCsv.split(",")
            .map { it.trim().take(40) }
            .filter { it.isNotEmpty() }
            .take(10)
        val docRef = publishedDramasCol().document()
        val path = "publishedDramas/${docRef.id}"
        return try {
            val payload = mapOf(
                "title" to input.title.trim().take(80),
                "tagline" to input.tagline.trim().take(120),
                "synopsis" to input.synopsis.trim().take(600),
                "genre" to safeGenre,
                "audioBadge" to input.audioBadge.trim().ifEmpty { "Original · EN" }.take(40),
                "cast" to castList,
                "episodeNumber" to input.episodeNumber.toLong().coerceIn(1L, 500L),
                "episodeTitle" to input.episodeTitle.trim().take(80),
                "durationSec" to input.durationSec.toLong().coerceIn(10L, 1800L),
                "videoUrl" to input.videoUrl.trim().take(512),
                "posterUrl" to input.posterUrl.trim().take(512),
                "creatorId" to uid,
                "creatorName" to creatorName.trim().ifEmpty { "Mudano Studio" }.take(80),
                "sourceType" to "STUDIO",
                "submissionId" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveSubmission(
        submission: FirestoreDramaSubmission,
        reviewNote: String,
    ): Result<Unit> {
        val subRef = submissionsCol().document(submission.id)
        val pubRef = publishedDramasCol().document()
        val path = "dramaSubmissions/${submission.id} -> publishedDramas/${pubRef.id}"
        return try {
            val publishedPayload = mapOf(
                "title" to submission.title.take(80),
                "tagline" to submission.tagline.take(120),
                "synopsis" to submission.synopsis.take(600),
                "genre" to if (submission.genre == "ALL") "DRAMA" else submission.genre,
                "audioBadge" to submission.audioBadge.ifBlank { "Original · EN" }.take(40),
                "cast" to submission.cast.take(10),
                "episodeNumber" to submission.episodeNumber.coerceIn(1L, 500L),
                "episodeTitle" to submission.episodeTitle.ifBlank { "Episode 1" }.take(80),
                "durationSec" to submission.durationSec.coerceIn(10L, 1800L),
                "videoUrl" to submission.videoUrl.take(512),
                "posterUrl" to submission.posterUrl.take(512),
                "creatorId" to submission.creatorId,
                "creatorName" to submission.creatorName.ifBlank { "Partner Creator" }.take(80),
                "sourceType" to "PARTNER",
                "submissionId" to submission.id,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.runBatch { batch ->
                batch.update(
                    subRef,
                    mapOf(
                        "status" to "approved",
                        "reviewNote" to reviewNote.trim().take(300),
                        "publishedDramaId" to pubRef.id,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.set(pubRef, publishedPayload)
            }.await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectSubmission(
        submissionId: String,
        reviewNote: String,
    ): Result<Unit> {
        val path = "dramaSubmissions/$submissionId"
        return try {
            submissionsCol().document(submissionId).update(
                mapOf(
                    "status" to "rejected",
                    "reviewNote" to reviewNote.trim().ifEmpty { "Did not meet publishing guidelines." }.take(300),
                    "publishedDramaId" to "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubmission(submissionId: String): Result<Unit> {
        val path = "dramaSubmissions/$submissionId"
        return try {
            submissionsCol().document(submissionId).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun unpublishDrama(dramaId: String): Result<Unit> {
        val path = "publishedDramas/$dramaId"
        return try {
            publishedDramasCol().document(dramaId).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun newWalletCreateMap(referralCode: String, today: String): Map<String, Any> =
        walletCreateMap(
            FirestoreWallet(
                myReferralCode = referralCode,
                lastWatchDayKey = today,
            ),
        )

    private fun walletCreateMap(w: FirestoreWallet): Map<String, Any> = mapOf(
        "coinsBalance" to w.coinsBalance.coerceIn(0L, 100_000_000L),
        "lifetimeCoinsEarned" to w.lifetimeCoinsEarned.coerceIn(0L, 100_000_000L),
        "cashBalancePhp" to w.cashBalancePhp.coerceIn(0.0, 1_000_000.0),
        "checkInStreak" to w.checkInStreak.coerceIn(0L, 7L),
        "lastCheckInDayKey" to w.lastCheckInDayKey.take(16),
        "watchSecondsToday" to w.watchSecondsToday.coerceIn(0L, 86_400L),
        "lastWatchDayKey" to w.lastWatchDayKey.take(16),
        "claimedMilestoneIds" to w.claimedMilestoneIds.take(20),
        "claimedTaskIds" to w.claimedTaskIds.take(20),
        "myReferralCode" to w.myReferralCode.take(24).ifBlank { "MU-WATCH" },
        "boundReferralCode" to w.boundReferralCode.take(24),
        "inviteCount" to w.inviteCount.coerceIn(0L, 100_000L),
        "switchedSubtitlesOnce" to w.switchedSubtitlesOnce,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun transactionCreateMap(
        type: RewardTxType,
        title: String,
        coinsDelta: Long,
        cashDeltaPhp: Double,
        statusLabel: String,
    ): Map<String, Any> = mapOf(
        "type" to type.name,
        "title" to title.trim().ifEmpty { "Activity" }.take(120),
        "coinsDelta" to coinsDelta.coerceIn(-100_000_000L, 100_000_000L),
        "cashDeltaPhp" to cashDeltaPhp.coerceIn(-1_000_000.0, 1_000_000.0),
        "statusLabel" to statusLabel.trim().ifEmpty { "Credited" }.take(40),
        "createdAt" to FieldValue.serverTimestamp(),
    )
}
