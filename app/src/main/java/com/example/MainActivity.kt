package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AppTab
import com.example.ui.MainViewModel
import com.example.ui.ads.AdManager
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.ForYouReelScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.SeriesDetailScreen
import com.example.ui.theme.MeloReelsTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val adManager = AdManager()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        adManager.initialize(this)
        val firestore = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val auth = remember { Firebase.auth }
            var currentUser by remember { mutableStateOf(auth.currentUser) }
            val scope = rememberCoroutineScope()

            DisposableEffect(auth) {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                }
                auth.addAuthStateListener(listener)
                onDispose { auth.removeAuthStateListener(listener) }
            }

            MeloReelsTheme {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        onSignedIn = { signedInUser ->
                            currentUser = signedInUser
                        },
                    )
                } else {
                    key(user.uid) {
                        val viewModel: MainViewModel = viewModel(
                            key = user.uid,
                            factory = MainViewModel.factory(
                                context = this@MainActivity,
                                user = user,
                                db = firestore,
                            ),
                        )
                        MeloReelsAppShell(
                            activity = this@MainActivity,
                            adManager = adManager,
                            viewModel = viewModel,
                            onSignOut = {
                                scope.launch {
                                    signOutFromGoogle(this@MainActivity)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

private data class MeloNavItem(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val MeloNavItems = listOf(
    MeloNavItem(AppTab.DISCOVER, R.string.nav_discover, Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_discover"),
    MeloNavItem(AppTab.FOR_YOU, R.string.nav_for_you, Icons.Rounded.SmartDisplay, Icons.Outlined.SmartDisplay, "nav_for_you"),
    MeloNavItem(AppTab.REWARDS, R.string.nav_rewards, Icons.Rounded.MonetizationOn, Icons.Outlined.MonetizationOn, "nav_rewards"),
    MeloNavItem(AppTab.MY_LIST, R.string.nav_my_list, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_my_list"),
    MeloNavItem(AppTab.PROFILE, R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
)

@Composable
private fun MeloReelsAppShell(
    activity: ComponentActivity,
    adManager: AdManager,
    viewModel: MainViewModel,
    onSignOut: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val adUiState by adManager.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short,
            )
        }
    }

    val detailSeries = uiState.detailSeries()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = if (uiState.currentTab == AppTab.FOR_YOU && detailSeries == null) {
            Color.Black
        } else {
            MaterialTheme.colorScheme.background
        },
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (detailSeries == null && !uiState.isCreatorStudioOpen) {
                NavigationBar(
                    containerColor = if (uiState.currentTab == AppTab.FOR_YOU) {
                        Color(0xFF0B0B10)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    tonalElevation = 0.dp,
                ) {
                    MeloNavItems.forEach { item ->
                        val selected = uiState.currentTab == item.tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(item.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = stringResource(item.labelRes),
                                )
                            },
                            label = { Text(stringResource(item.labelRes), maxLines = 1) },
                            modifier = Modifier.testTag(item.testTag),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (uiState.isCreatorStudioOpen) {
                CreatorStudioScreen(
                    uiState = uiState,
                    onBack = { viewModel.closeCreatorStudio() },
                    onSubmitDrama = { input, cb -> viewModel.submitDrama(input, cb) },
                    onPublishDirect = { input, cb -> viewModel.publishDirectAsAdmin(input, cb) },
                    onDeleteSubmission = { viewModel.deleteSubmission(it) },
                    onApproveSubmission = { sub, note -> viewModel.approveSubmission(sub, note) },
                    onRejectSubmission = { id, note -> viewModel.rejectSubmission(id, note) },
                    onUnpublishDrama = { viewModel.unpublishDrama(it) },
                )
            } else if (detailSeries != null) {
                SeriesDetailScreen(
                    series = detailSeries,
                    seriesState = uiState.seriesStates[detailSeries.id],
                    episodeStates = uiState.episodeStates,
                    onBack = { viewModel.closeSeriesDetail() },
                    onPlayEpisode = { ep -> viewModel.playEpisode(ep, seriesOnly = true) },
                    onToggleSave = { viewModel.toggleSaveSeries(detailSeries) },
                    onToggleLike = { viewModel.toggleLikeEpisode(it) },
                    onToggleOffline = { viewModel.toggleOfflineEpisode(it) },
                )
            } else {
                when (uiState.currentTab) {
                    AppTab.DISCOVER -> DiscoverScreen(
                        uiState = uiState,
                        onSelectGenre = { viewModel.setGenre(it) },
                        onSearchChange = { viewModel.setSearchQuery(it) },
                        onOpenSeries = { viewModel.openSeriesDetail(it.id) },
                        onPlaySeries = { viewModel.resumeSeries(it) },
                        onToggleSave = { viewModel.toggleSaveSeries(it) },
                        onOpenRewards = { viewModel.selectTab(AppTab.REWARDS) },
                    )

                    AppTab.FOR_YOU -> ForYouReelScreen(
                        uiState = uiState,
                        onActiveEpisodeChanged = { viewModel.setActiveReelEpisode(it) },
                        onSaveProgress = { ep, prog -> viewModel.saveWatchProgress(ep, prog) },
                        onWatchTick = { sec, completed -> viewModel.recordWatchTick(sec, completed) },
                        onToggleSaveSeries = { viewModel.toggleSaveSeries(it) },
                        onToggleLike = { viewModel.toggleLikeEpisode(it) },
                        onDoubleTapLike = { viewModel.markEpisodeLiked(it) },
                        onToggleOffline = { viewModel.toggleOfflineEpisode(it) },
                        onPostComment = { epId, text -> viewModel.addComment(epId, text) },
                        onDeleteComment = { viewModel.deleteComment(it) },
                        onSubtitleChange = { viewModel.setSubtitleLanguage(it) },
                        onAudioChange = { viewModel.setAudioTrack(it) },
                        onSpeedChange = { viewModel.setPlaybackSpeed(it) },
                        onShareEpisode = { s, e -> viewModel.shareEpisode(s, e) },
                        onOpenSeriesDetail = { viewModel.openSeriesDetail(it.id) },
                        onOpenRewards = { viewModel.selectTab(AppTab.REWARDS) },
                    )

                    AppTab.REWARDS -> RewardsScreen(
                        uiState = uiState,
                        adUiState = adUiState,
                        onWatchRewardedAd = {
                            adManager.showRewardedAd(
                                activity = activity,
                                onUserEarnedReward = { viewModel.onRewardedAdCompleted() },
                                onUnavailable = { msg -> viewModel.showMessage(msg) },
                            )
                        },
                        onClaimCheckIn = { viewModel.claimDailyCheckIn() },
                        onClaimMilestone = { viewModel.claimMilestone(it) },
                        onClaimStarterTask = { viewModel.claimStarterTask(it) },
                        onBindReferral = { code, cb -> viewModel.bindReferralCode(code, cb) },
                        onShareReferral = { viewModel.shareReferralCode() },
                        onConvertCoins = { coins, cb -> viewModel.convertCoins(coins, cb) },
                        onRequestWithdraw = { amt, method, acct, cb ->
                            viewModel.requestDemoWithdrawal(amt, method, acct, cb)
                        },
                        onCopiedCode = { viewModel.notifyCopiedReferral() },
                        onWatchNow = { viewModel.selectTab(AppTab.FOR_YOU) },
                    )

                    AppTab.MY_LIST -> MyListScreen(
                        uiState = uiState,
                        onSelectFilter = { viewModel.setMyListFilter(it) },
                        onOpenSeries = { viewModel.openSeriesDetail(it.id) },
                        onPlaySeries = { viewModel.resumeSeries(it) },
                        onPlayEpisode = { ep -> viewModel.playEpisode(ep, seriesOnly = true) },
                        onToggleSave = { viewModel.toggleSaveSeries(it) },
                        onToggleLike = { viewModel.toggleLikeEpisode(it) },
                        onToggleOffline = { viewModel.toggleOfflineEpisode(it) },
                        onBrowseDramas = { viewModel.selectTab(AppTab.DISCOVER) },
                    )

                    AppTab.PROFILE -> ProfileScreen(
                        uiState = uiState,
                        onOpenRewards = { viewModel.selectTab(AppTab.REWARDS) },
                        onOpenCreatorStudio = { viewModel.openCreatorStudio() },
                        onSubtitleChange = { viewModel.setSubtitleLanguage(it) },
                        onAudioChange = { viewModel.setAudioTrack(it) },
                        onAutoPlayChange = { viewModel.setAutoPlayNext(it) },
                        onShowCaptionsChange = { viewModel.setShowCaptions(it) },
                        onSpeedChange = { viewModel.setPlaybackSpeed(it) },
                        onResetData = { viewModel.resetWatchData() },
                        onSignOut = onSignOut,
                    )
                }
            }
        }
    }
}
