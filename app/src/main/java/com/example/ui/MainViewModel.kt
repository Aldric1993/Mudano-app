package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.DramaCatalog
import com.example.data.local.PlayerPreferences
import com.example.data.local.PlayerPreferencesRepository
import com.example.data.model.AppTab
import com.example.data.model.AudioTrack
import com.example.data.model.DramaEpisode
import com.example.data.model.DramaGenre
import com.example.data.model.DramaSeries
import com.example.data.model.EpisodeCommentEntity
import com.example.data.model.EpisodeStateEntity
import com.example.data.model.MyListFilter
import com.example.data.model.PayoutMethod
import com.example.data.model.RewardTransactionEntity
import com.example.data.model.SeriesStateEntity
import com.example.data.model.SubtitleLanguage
import com.example.data.model.WalletStateEntity
import com.example.data.remote.DramaSubmissionInput
import com.example.data.remote.FirestoreComment
import com.example.data.remote.FirestoreDramaSubmission
import com.example.data.remote.FirestorePublishedDrama
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.FirestoreTransaction
import com.example.ui.ads.AdManager
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

const val OWNER_ADMIN_EMAIL = "dstevenjean@gmail.com"

data class MeloUiState(
    val userDisplayName: String = "Mudano Watcher",
    val userEmail: String = "",
    val isAdmin: Boolean = false,
    val allSeries: List<DramaSeries> = DramaCatalog.allSeries,
    val allEpisodes: List<DramaEpisode> = DramaCatalog.allEpisodes,
    val publishedCloudDramas: List<FirestorePublishedDrama> = emptyList(),
    val mySubmissions: List<FirestoreDramaSubmission> = emptyList(),
    val adminSubmissions: List<FirestoreDramaSubmission> = emptyList(),
    val seriesStates: Map<String, SeriesStateEntity> = emptyMap(),
    val episodeStates: Map<String, EpisodeStateEntity> = emptyMap(),
    val commentsByEpisode: Map<String, List<EpisodeCommentEntity>> = emptyMap(),
    val wallet: WalletStateEntity = WalletStateEntity(),
    val transactions: List<RewardTransactionEntity> = emptyList(),
    val preferences: PlayerPreferences = PlayerPreferences(),
    val currentTab: AppTab = AppTab.DISCOVER,
    val selectedGenre: DramaGenre = DramaGenre.ALL,
    val searchQuery: String = "",
    val myListFilter: MyListFilter = MyListFilter.SAVED,
    val detailSeriesId: String? = null,
    val isCreatorStudioOpen: Boolean = false,
    val activeReelEpisodeId: String = DramaCatalog.allEpisodes.first().id,
    val isReelSeriesOnly: Boolean = false,
) {
    fun filteredSeries(): List<DramaSeries> {
        val query = searchQuery.trim().lowercase()
        return allSeries.filter { series ->
            val genreOk = selectedGenre == DramaGenre.ALL || selectedGenre in series.genres
            val queryOk = query.isEmpty() ||
                series.title.lowercase().contains(query) ||
                series.tagline.lowercase().contains(query) ||
                series.genres.any { it.label.lowercase().contains(query) } ||
                series.cast.any { it.lowercase().contains(query) }
            genreOk && queryOk
        }
    }

    fun detailSeries(): DramaSeries? = detailSeriesId?.let { id -> allSeries.firstOrNull { it.id == id } }

    fun savedSeries(): List<DramaSeries> =
        allSeries.filter { seriesStates[it.id]?.isSaved == true }

    fun continueWatchingSeries(): List<Pair<DramaSeries, SeriesStateEntity>> =
        seriesStates.values
            .filter { it.lastProgress > 0.02f }
            .sortedByDescending { it.updatedAt }
            .mapNotNull { state ->
                allSeries.firstOrNull { it.id == state.seriesId }?.let { it to state }
            }

    fun likedEpisodes(): List<Pair<DramaSeries, DramaEpisode>> =
        episodeStates.values
            .filter { it.isLiked }
            .sortedByDescending { it.updatedAt }
            .mapNotNull { state ->
                val ep = allEpisodes.firstOrNull { it.id == state.episodeId } ?: return@mapNotNull null
                val series = allSeries.firstOrNull { it.id == ep.seriesId } ?: return@mapNotNull null
                series to ep
            }

    fun offlineEpisodes(): List<Pair<DramaSeries, DramaEpisode>> =
        episodeStates.values
            .filter { it.isOfflineSaved }
            .sortedByDescending { it.updatedAt }
            .mapNotNull { state ->
                val ep = allEpisodes.firstOrNull { it.id == state.episodeId } ?: return@mapNotNull null
                val series = allSeries.firstOrNull { it.id == ep.seriesId } ?: return@mapNotNull null
                series to ep
            }

    fun reelFeedEpisodes(): List<DramaEpisode> {
        val activeEp = allEpisodes.firstOrNull { it.id == activeReelEpisodeId }
        return if (isReelSeriesOnly && activeEp != null) {
            allSeries.firstOrNull { it.id == activeEp.seriesId }?.episodes ?: allEpisodes
        } else {
            val firstPass = allSeries.flatMap { it.episodes.take(2) }
            val rest = allEpisodes.filter { it !in firstPass }
            firstPass + rest
        }
    }

    fun isCheckedInToday(): Boolean {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return wallet.lastCheckInDayKey == today
    }

    fun isTaskReady(taskId: String): Boolean = when (taskId) {
        "task_save" -> savedCount() > 0
        "task_like" -> likedCount() > 0
        "task_comment" -> commentsByEpisode.values.flatten().any { it.isMine }
        "task_offline" -> offlineCount() > 0
        "task_subs" -> wallet.switchedSubtitlesOnce
        else -> false
    }

    fun episodesWatchedCount(): Int =
        episodeStates.values.count { it.progress > 0.1f || it.isCompleted }

    fun savedCount(): Int = seriesStates.values.count { it.isSaved }
    fun likedCount(): Int = episodeStates.values.count { it.isLiked }
    fun offlineCount(): Int = episodeStates.values.count { it.isOfflineSaved }
}

private data class LocalNavState(
    val tab: AppTab = AppTab.DISCOVER,
    val selectedGenre: DramaGenre = DramaGenre.ALL,
    val searchQuery: String = "",
    val myListFilter: MyListFilter = MyListFilter.SAVED,
    val detailSeriesId: String? = null,
    val isCreatorStudioOpen: Boolean = false,
    val activeReelEpisodeId: String = DramaCatalog.allEpisodes.first().id,
    val isReelSeriesOnly: Boolean = false,
)

private data class CloudBundle(
    val seriesStates: List<SeriesStateEntity>,
    val episodeStates: List<EpisodeStateEntity>,
    val activeComments: List<FirestoreComment>,
    val wallet: WalletStateEntity,
    val transactions: List<FirestoreTransaction>,
)

private data class CreatorBundle(
    val publishedDramas: List<FirestorePublishedDrama> = emptyList(),
    val mySubmissions: List<FirestoreDramaSubmission> = emptyList(),
    val adminSubmissions: List<FirestoreDramaSubmission> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val appContext: Context,
    private val userId: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val userEmailVerified: Boolean,
    private val userPhotoUrl: String,
    private val repository: FirestoreRepository,
    private val prefs: PlayerPreferencesRepository,
) : ViewModel() {

    private val isAdmin: Boolean =
        userEmailVerified && userEmail.equals(OWNER_ADMIN_EMAIL, ignoreCase = true)

    private val navState = MutableStateFlow(LocalNavState())
    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    // Collision-free mapping between Firestore doc IDs and local Long keys required by UI lists.
    private val nextKey = AtomicLong(1L)
    private val keyLock = Any()
    private val docToLocalId = mutableMapOf<String, Long>()
    private val localIdToCommentRef = mutableMapOf<Long, Pair<String, String>>()

    private val activeCommentsFlow = navState
        .map { it.activeReelEpisodeId }
        .distinctUntilChanged()
        .flatMapLatest { episodeId -> repository.observeComments(episodeId) }

    private val defaultWallet = WalletStateEntity(
        myReferralCode = repository.referralCodeFor(userId),
    )

    private val cloudBundle = combine(
        repository.observeSeriesStates(),
        repository.observeEpisodeStates(),
        activeCommentsFlow,
        repository.observeWallet(),
        repository.observeTransactions(),
    ) { seriesList, episodeList, commentList, wallet, txList ->
        CloudBundle(
            seriesStates = seriesList,
            episodeStates = episodeList,
            activeComments = commentList,
            wallet = wallet ?: defaultWallet,
            transactions = txList,
        )
    }

    private val creatorBundle = combine(
        repository.observePublishedDramas(),
        repository.observeMySubmissions(),
        if (isAdmin) repository.observeAllSubmissionsForAdmin() else kotlinx.coroutines.flow.flowOf(emptyList()),
    ) { published, mine, allForAdmin ->
        CreatorBundle(
            publishedDramas = published,
            mySubmissions = mine,
            adminSubmissions = allForAdmin,
        )
    }

    val uiState: StateFlow<MeloUiState> = combine(
        cloudBundle,
        creatorBundle,
        prefs.preferences,
        navState,
    ) { bundle, creator, playerPrefs, nav ->
        val cloudSeries = creator.publishedDramas.map { it.toDramaSeries() }
        val mergedSeries = DramaCatalog.allSeries + cloudSeries
        val mergedEpisodes = mergedSeries.flatMap { it.episodes }

        val mappedComments = bundle.activeComments.map { c ->
            val localId = localKeyForComment(c.episodeId, c.id)
            EpisodeCommentEntity(
                id = localId,
                episodeId = c.episodeId.ifBlank { nav.activeReelEpisodeId },
                author = c.authorName.ifBlank { "Watcher" },
                text = c.text,
                likesCount = c.likesCount.toInt().coerceAtLeast(0),
                isMine = c.authorId == userId,
                createdAt = c.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            )
        }
        val mappedTx = bundle.transactions.map { tx ->
            val localId = localKeyForTx(tx.id)
            tx.toEntity(localId)
        }
        MeloUiState(
            userDisplayName = userDisplayName.ifBlank { "Mudano Watcher" },
            userEmail = userEmail,
            isAdmin = isAdmin,
            allSeries = mergedSeries,
            allEpisodes = mergedEpisodes,
            publishedCloudDramas = creator.publishedDramas,
            mySubmissions = creator.mySubmissions,
            adminSubmissions = creator.adminSubmissions,
            seriesStates = bundle.seriesStates.associateBy { it.seriesId },
            episodeStates = bundle.episodeStates.associateBy { it.episodeId },
            commentsByEpisode = if (mappedComments.isEmpty()) {
                emptyMap()
            } else {
                mapOf(nav.activeReelEpisodeId to mappedComments)
            },
            wallet = bundle.wallet,
            transactions = mappedTx,
            preferences = playerPrefs,
            currentTab = nav.tab,
            selectedGenre = nav.selectedGenre,
            searchQuery = nav.searchQuery,
            myListFilter = nav.myListFilter,
            detailSeriesId = nav.detailSeriesId,
            isCreatorStudioOpen = nav.isCreatorStudioOpen,
            activeReelEpisodeId = nav.activeReelEpisodeId,
            isReelSeriesOnly = nav.isReelSeriesOnly,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MeloUiState(
            userDisplayName = userDisplayName.ifBlank { "Mudano Watcher" },
            userEmail = userEmail,
            isAdmin = isAdmin,
            wallet = defaultWallet,
        ),
    )

    init {
        viewModelScope.launch {
            repository.ensureAccountInitialized(
                displayName = userDisplayName,
                email = userEmail,
                photoUrl = userPhotoUrl,
            ).onFailure { err ->
                _toastMessage.tryEmit(err.message ?: "Unable to sync your account right now.")
            }
        }
    }

    private fun localKeyForComment(episodeId: String, docId: String): Long = synchronized(keyLock) {
        val composite = "comment:$episodeId:$docId"
        docToLocalId.getOrPut(composite) {
            val id = nextKey.getAndIncrement()
            localIdToCommentRef[id] = episodeId to docId
            id
        }
    }

    private fun localKeyForTx(docId: String): Long = synchronized(keyLock) {
        docToLocalId.getOrPut("tx:$docId") { nextKey.getAndIncrement() }
    }

    fun selectTab(tab: AppTab) {
        navState.update {
            it.copy(
                tab = tab,
                detailSeriesId = null,
                isCreatorStudioOpen = false,
                isReelSeriesOnly = if (tab == AppTab.FOR_YOU && it.tab != AppTab.FOR_YOU) false else it.isReelSeriesOnly,
            )
        }
    }

    fun openCreatorStudio() {
        navState.update { it.copy(isCreatorStudioOpen = true, detailSeriesId = null) }
    }

    fun closeCreatorStudio() {
        navState.update { it.copy(isCreatorStudioOpen = false) }
    }

    fun setGenre(genre: DramaGenre) {
        navState.update { it.copy(selectedGenre = genre) }
    }

    fun setSearchQuery(query: String) {
        navState.update { it.copy(searchQuery = query) }
    }

    fun setMyListFilter(filter: MyListFilter) {
        navState.update { it.copy(myListFilter = filter) }
    }

    fun openSeriesDetail(seriesId: String) {
        navState.update { it.copy(detailSeriesId = seriesId) }
    }

    fun closeSeriesDetail() {
        navState.update { it.copy(detailSeriesId = null) }
    }

    fun playEpisode(episode: DramaEpisode, seriesOnly: Boolean = true) {
        navState.update {
            it.copy(
                tab = AppTab.FOR_YOU,
                detailSeriesId = null,
                activeReelEpisodeId = episode.id,
                isReelSeriesOnly = seriesOnly,
            )
        }
    }

    fun resumeSeries(series: DramaSeries) {
        val lastEpNum = uiState.value.seriesStates[series.id]?.lastEpisodeNumber ?: 1
        val episode = series.episodes.firstOrNull { it.episodeNumber == lastEpNum }
            ?: series.episodes.first()
        playEpisode(episode, seriesOnly = true)
    }

    fun setActiveReelEpisode(episodeId: String) {
        navState.update { it.copy(activeReelEpisodeId = episodeId) }
    }

    fun toggleSaveSeries(series: DramaSeries) {
        viewModelScope.launch {
            repository.toggleSaveSeries(series.id).fold(
                onSuccess = { saved ->
                    _toastMessage.tryEmit(
                        if (saved) "Saved \"${series.title}\" to My List"
                        else "Removed \"${series.title}\" from My List",
                    )
                },
                onFailure = { _toastMessage.tryEmit("Unable to update My List") },
            )
        }
    }

    fun toggleLikeEpisode(episode: DramaEpisode) {
        viewModelScope.launch {
            repository.toggleLikeEpisode(episode.seriesId, episode.id).onFailure {
                _toastMessage.tryEmit("Unable to update like")
            }
        }
    }

    fun markEpisodeLiked(episode: DramaEpisode) {
        if (uiState.value.episodeStates[episode.id]?.isLiked != true) {
            toggleLikeEpisode(episode)
        }
    }

    fun toggleOfflineEpisode(episode: DramaEpisode) {
        viewModelScope.launch {
            repository.toggleOfflineEpisode(episode.seriesId, episode.id).fold(
                onSuccess = { saved ->
                    _toastMessage.tryEmit(
                        if (saved) "Bookmarked Ep ${episode.episodeNumber} for offline queue"
                        else "Removed Ep ${episode.episodeNumber} from offline queue",
                    )
                },
                onFailure = { _toastMessage.tryEmit("Unable to update offline queue") },
            )
        }
    }

    fun saveWatchProgress(episode: DramaEpisode, progress: Float) {
        viewModelScope.launch {
            repository.updateWatchProgress(
                seriesId = episode.seriesId,
                episodeId = episode.id,
                episodeNumber = episode.episodeNumber,
                progress = progress,
            )
        }
    }

    fun recordWatchTick(seconds: Int, completedRing: Boolean) {
        viewModelScope.launch {
            repository.recordWatchSeconds(seconds, completedRing).onSuccess { earned ->
                if (earned > 0L) {
                    _toastMessage.tryEmit("+$earned coins earned!")
                }
            }
        }
    }

    fun onRewardedAdCompleted() {
        viewModelScope.launch {
            repository.recordRewardedAdBonus(AdManager.REWARDED_AD_COIN_BONUS).fold(
                onSuccess = { earned ->
                    _toastMessage.tryEmit("+${"%,d".format(earned)} coins from rewarded ad!")
                },
                onFailure = { _toastMessage.tryEmit("Unable to credit ad reward right now") },
            )
        }
    }

    fun showMessage(msg: String) {
        _toastMessage.tryEmit(msg)
    }

    fun claimDailyCheckIn() {
        viewModelScope.launch {
            repository.claimDailyCheckIn().fold(
                onSuccess = { reward -> _toastMessage.tryEmit("+${"%,d".format(reward)} daily check-in coins!") },
                onFailure = { err -> _toastMessage.tryEmit(err.message ?: "Already claimed") },
            )
        }
    }

    fun claimMilestone(milestoneId: String) {
        viewModelScope.launch {
            repository.claimMilestone(milestoneId).fold(
                onSuccess = { reward -> _toastMessage.tryEmit("+${"%,d".format(reward)} milestone coins!") },
                onFailure = { err -> _toastMessage.tryEmit(err.message ?: "Not unlocked yet") },
            )
        }
    }

    fun claimStarterTask(taskId: String) {
        viewModelScope.launch {
            repository.claimStarterTask(taskId).fold(
                onSuccess = { reward -> _toastMessage.tryEmit("+${"%,d".format(reward)} task coins!") },
                onFailure = { err -> _toastMessage.tryEmit(err.message ?: "Already claimed") },
            )
        }
    }

    fun bindReferralCode(code: String, onComplete: (String?) -> Unit) {
        viewModelScope.launch {
            repository.bindReferralCode(code).fold(
                onSuccess = { bonus ->
                    _toastMessage.tryEmit("+${"%,d".format(bonus)} referral bonus credited!")
                    onComplete(null)
                },
                onFailure = { err ->
                    onComplete(err.message ?: "Invalid invite code")
                },
            )
        }
    }

    fun convertCoins(coins: Long, onComplete: (String?) -> Unit) {
        viewModelScope.launch {
            repository.convertCoinsToCash(coins).fold(
                onSuccess = { added ->
                    _toastMessage.tryEmit("Converted to ₱${String.format(Locale.US, "%.2f", added)}")
                    onComplete(null)
                },
                onFailure = { err ->
                    onComplete(err.message ?: "Unable to convert coins")
                },
            )
        }
    }

    fun requestDemoWithdrawal(
        amountPhp: Double,
        method: PayoutMethod,
        account: String,
        onComplete: (String?) -> Unit,
    ) {
        viewModelScope.launch {
            repository.requestDemoWithdrawal(amountPhp, method, account).fold(
                onSuccess = {
                    _toastMessage.tryEmit("Demo payout request recorded (${method.label})")
                    onComplete(null)
                },
                onFailure = { err ->
                    onComplete(err.message ?: "Unable to submit payout")
                },
            )
        }
    }

    fun addComment(episodeId: String, text: String) {
        viewModelScope.launch {
            repository.addComment(
                episodeId = episodeId,
                authorName = userDisplayName.ifBlank { "Watcher" },
                text = text,
            ).fold(
                onSuccess = { _toastMessage.tryEmit("Comment posted") },
                onFailure = { _toastMessage.tryEmit("Unable to post comment") },
            )
        }
    }

    fun deleteComment(id: Long) {
        val ref = synchronized(keyLock) { localIdToCommentRef[id] } ?: return
        viewModelScope.launch {
            repository.deleteComment(ref.first, ref.second).onFailure {
                _toastMessage.tryEmit("Unable to delete comment")
            }
        }
    }

    fun setSubtitleLanguage(lang: SubtitleLanguage) {
        viewModelScope.launch {
            prefs.setSubtitleLanguage(lang)
            repository.markSwitchedSubtitlesOnce()
            _toastMessage.tryEmit("Subtitles: ${lang.label}")
        }
    }

    fun setAudioTrack(track: AudioTrack) {
        viewModelScope.launch {
            prefs.setAudioTrack(track)
            _toastMessage.tryEmit("Audio: ${track.label}")
        }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoPlayNext(enabled) }
    }

    fun setShowCaptions(enabled: Boolean) {
        viewModelScope.launch { prefs.setShowCaptions(enabled) }
    }

    fun setPlaybackSpeed(speed: Float) {
        viewModelScope.launch { prefs.setPlaybackSpeed(speed) }
    }

    fun notifyCopiedReferral() {
        _toastMessage.tryEmit("Invite code copied")
    }

    fun shareEpisode(series: DramaSeries, episode: DramaEpisode) {
        val code = uiState.value.wallet.myReferralCode
        val shareText = "Watching \"${series.title}\" — Ep ${episode.episodeNumber}: ${episode.title} on Mudano AI Box! Use my invite code $code."
        sharePlainText(shareText, "Share episode")
    }

    fun shareReferralCode() {
        val code = uiState.value.wallet.myReferralCode
        sharePlainText(
            "Join me on Mudano AI Box for bite-sized vertical short dramas! Enter my invite code $code for +5,000 starter coins.",
            "Invite friends",
        )
    }

    private fun sharePlainText(text: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
        }.onFailure {
            _toastMessage.tryEmit("Unable to open share menu")
        }
    }

    fun submitDrama(input: DramaSubmissionInput, onComplete: (String?) -> Unit) {
        viewModelScope.launch {
            repository.submitDrama(input, userDisplayName.ifBlank { "Partner Creator" }).fold(
                onSuccess = {
                    _toastMessage.tryEmit("Drama submitted for review!")
                    onComplete(null)
                },
                onFailure = { err -> onComplete(err.message ?: "Unable to submit drama") },
            )
        }
    }

    fun publishDirectAsAdmin(input: DramaSubmissionInput, onComplete: (String?) -> Unit) {
        viewModelScope.launch {
            repository.publishDirectAsAdmin(input, userDisplayName.ifBlank { "Mudano Studio" }).fold(
                onSuccess = {
                    _toastMessage.tryEmit("Studio original published live!")
                    onComplete(null)
                },
                onFailure = { err -> onComplete(err.message ?: "Unable to publish drama") },
            )
        }
    }

    fun approveSubmission(submission: FirestoreDramaSubmission, reviewNote: String) {
        viewModelScope.launch {
            repository.approveSubmission(submission, reviewNote).fold(
                onSuccess = { _toastMessage.tryEmit("Approved & published \"${submission.title}\"") },
                onFailure = { _toastMessage.tryEmit("Unable to approve submission") },
            )
        }
    }

    fun rejectSubmission(submissionId: String, reviewNote: String) {
        viewModelScope.launch {
            repository.rejectSubmission(submissionId, reviewNote).fold(
                onSuccess = { _toastMessage.tryEmit("Submission rejected") },
                onFailure = { _toastMessage.tryEmit("Unable to reject submission") },
            )
        }
    }

    fun deleteSubmission(submissionId: String) {
        viewModelScope.launch {
            repository.deleteSubmission(submissionId).fold(
                onSuccess = { _toastMessage.tryEmit("Submission deleted") },
                onFailure = { _toastMessage.tryEmit("Unable to delete submission") },
            )
        }
    }

    fun unpublishDrama(dramaId: String) {
        viewModelScope.launch {
            repository.unpublishDrama(dramaId).fold(
                onSuccess = { _toastMessage.tryEmit("Drama removed from live catalog") },
                onFailure = { _toastMessage.tryEmit("Unable to unpublish drama") },
            )
        }
    }

    fun resetWatchData() {
        viewModelScope.launch {
            repository.resetAllData().fold(
                onSuccess = {
                    prefs.resetAll()
                    _toastMessage.tryEmit("Watch data and demo wallet reset")
                },
                onFailure = { _toastMessage.tryEmit("Unable to reset data right now") },
            )
        }
    }

    companion object {
        fun factory(
            context: Context,
            user: FirebaseUser,
            db: FirebaseFirestore,
        ): ViewModelProvider.Factory {
            val appCtx = context.applicationContext
            val uid = user.uid
            val name = user.displayName.orEmpty().ifBlank {
                user.email?.substringBefore("@").orEmpty().ifBlank { "Mudano Watcher" }
            }
            val email = user.email.orEmpty()
            val emailVerified = user.isEmailVerified
            val photoUrl = user.photoUrl?.toString().orEmpty()
            return viewModelFactory {
                initializer {
                    MainViewModel(
                        appContext = appCtx,
                        userId = uid,
                        userDisplayName = name,
                        userEmail = email,
                        userEmailVerified = emailVerified,
                        userPhotoUrl = photoUrl,
                        repository = FirestoreRepository(db = db, userIdProvider = { uid }),
                        prefs = PlayerPreferencesRepository(appCtx),
                    )
                }
            }
        }
    }
}
