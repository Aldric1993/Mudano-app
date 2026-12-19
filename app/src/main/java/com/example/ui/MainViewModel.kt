package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DramaCatalog
import com.example.data.local.MeloDatabase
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
import com.example.data.repository.MeloRepository
import com.example.ui.ads.AdManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MeloUiState(
    val allSeries: List<DramaSeries> = DramaCatalog.allSeries,
    val allEpisodes: List<DramaEpisode> = DramaCatalog.allEpisodes,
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

    fun detailSeries(): DramaSeries? = detailSeriesId?.let { DramaCatalog.seriesById(it) }

    fun savedSeries(): List<DramaSeries> =
        allSeries.filter { seriesStates[it.id]?.isSaved == true }

    fun continueWatchingSeries(): List<Pair<DramaSeries, SeriesStateEntity>> =
        seriesStates.values
            .filter { it.lastProgress > 0.02f }
            .sortedByDescending { it.updatedAt }
            .mapNotNull { state ->
                DramaCatalog.seriesById(state.seriesId)?.let { it to state }
            }

    fun likedEpisodes(): List<Pair<DramaSeries, DramaEpisode>> =
        episodeStates.values
            .filter { it.isLiked }
            .sortedByDescending { it.updatedAt }
            .mapNotNull { state ->
                val ep = DramaCatalog.episodeById(state.episodeId) ?: return@mapNotNull null
                val series = DramaCatalog.seriesById(ep.seriesId) ?: return@mapNotNull null
                series to ep
            }

    fun offlineEpisodes(): List<Pair<DramaSeries, DramaEpisode>> =
        episodeStates.values
            .filter { it.isOfflineSaved }
            .sortedByDescending { it.updatedAt }
            .mapNotNull { state ->
                val ep = DramaCatalog.episodeById(state.episodeId) ?: return@mapNotNull null
                val series = DramaCatalog.seriesById(ep.seriesId) ?: return@mapNotNull null
                series to ep
            }

    fun reelFeedEpisodes(): List<DramaEpisode> {
        val activeEp = DramaCatalog.episodeById(activeReelEpisodeId)
        return if (isReelSeriesOnly && activeEp != null) {
            DramaCatalog.seriesById(activeEp.seriesId)?.episodes ?: allEpisodes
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
    val activeReelEpisodeId: String = DramaCatalog.allEpisodes.first().id,
    val isReelSeriesOnly: Boolean = false,
)

private data class DbBundle(
    val seriesStates: List<SeriesStateEntity>,
    val episodeStates: List<EpisodeStateEntity>,
    val comments: List<EpisodeCommentEntity>,
    val wallet: WalletStateEntity,
    val transactions: List<RewardTransactionEntity>,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MeloRepository(
        dao = MeloDatabase.getInstance(application).meloDao(),
        prefs = PlayerPreferencesRepository(application),
    )

    private val navState = MutableStateFlow(LocalNavState())
    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val dbBundle = combine(
        repository.seriesStates,
        repository.episodeStates,
        repository.comments,
        repository.wallet,
        repository.transactions,
    ) { seriesList, episodeList, commentList, wallet, txList ->
        DbBundle(
            seriesStates = seriesList,
            episodeStates = episodeList,
            comments = commentList,
            wallet = wallet ?: WalletStateEntity(),
            transactions = txList,
        )
    }

    val uiState: StateFlow<MeloUiState> = combine(
        dbBundle,
        repository.preferences,
        navState,
    ) { bundle, prefs, nav ->
        MeloUiState(
            seriesStates = bundle.seriesStates.associateBy { it.seriesId },
            episodeStates = bundle.episodeStates.associateBy { it.episodeId },
            commentsByEpisode = bundle.comments.groupBy { it.episodeId },
            wallet = bundle.wallet,
            transactions = bundle.transactions,
            preferences = prefs,
            currentTab = nav.tab,
            selectedGenre = nav.selectedGenre,
            searchQuery = nav.searchQuery,
            myListFilter = nav.myListFilter,
            detailSeriesId = nav.detailSeriesId,
            activeReelEpisodeId = nav.activeReelEpisodeId,
            isReelSeriesOnly = nav.isReelSeriesOnly,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MeloUiState(),
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun selectTab(tab: AppTab) {
        navState.update {
            it.copy(
                tab = tab,
                detailSeriesId = null,
                isReelSeriesOnly = if (tab == AppTab.FOR_YOU && it.tab != AppTab.FOR_YOU) false else it.isReelSeriesOnly,
            )
        }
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
            val saved = repository.toggleSaveSeries(series.id)
            _toastMessage.tryEmit(
                if (saved) "Saved \"${series.title}\" to My List"
                else "Removed \"${series.title}\" from My List",
            )
        }
    }

    fun toggleLikeEpisode(episode: DramaEpisode) {
        viewModelScope.launch {
            repository.toggleLikeEpisode(episode.seriesId, episode.id)
        }
    }

    fun markEpisodeLiked(episode: DramaEpisode) {
        if (uiState.value.episodeStates[episode.id]?.isLiked != true) {
            toggleLikeEpisode(episode)
        }
    }

    fun toggleOfflineEpisode(episode: DramaEpisode) {
        viewModelScope.launch {
            val saved = repository.toggleOfflineEpisode(episode.seriesId, episode.id)
            _toastMessage.tryEmit(
                if (saved) "Bookmarked Ep ${episode.episodeNumber} for offline queue"
                else "Removed Ep ${episode.episodeNumber} from offline queue",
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
            val earned = repository.recordWatchSeconds(seconds, completedRing)
            if (earned > 0L) {
                _toastMessage.tryEmit("+$earned coins earned!")
            }
        }
    }

    fun onRewardedAdCompleted() {
        viewModelScope.launch {
            val earned = repository.recordRewardedAdBonus(AdManager.REWARDED_AD_COIN_BONUS)
            _toastMessage.tryEmit("+${"%,d".format(earned)} coins from rewarded ad!")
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
            repository.addComment(episodeId, text)
            _toastMessage.tryEmit("Comment posted")
        }
    }

    fun deleteComment(id: Long) {
        viewModelScope.launch { repository.deleteComment(id) }
    }

    fun setSubtitleLanguage(lang: SubtitleLanguage) {
        viewModelScope.launch {
            repository.setSubtitleLanguage(lang)
            repository.markSwitchedSubtitlesOnce()
            _toastMessage.tryEmit("Subtitles: ${lang.label}")
        }
    }

    fun setAudioTrack(track: AudioTrack) {
        viewModelScope.launch {
            repository.setAudioTrack(track)
            _toastMessage.tryEmit("Audio: ${track.label}")
        }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoPlayNext(enabled) }
    }

    fun setShowCaptions(enabled: Boolean) {
        viewModelScope.launch { repository.setShowCaptions(enabled) }
    }

    fun setPlaybackSpeed(speed: Float) {
        viewModelScope.launch { repository.setPlaybackSpeed(speed) }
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
            getApplication<Application>().startActivity(chooser)
        }.onFailure {
            _toastMessage.tryEmit("Unable to open share menu")
        }
    }

    fun resetWatchData() {
        viewModelScope.launch {
            repository.resetAllData()
            _toastMessage.tryEmit("Watch data and demo wallet reset")
        }
    }
}
