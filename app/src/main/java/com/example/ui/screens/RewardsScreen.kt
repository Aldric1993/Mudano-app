package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EarningsRules
import com.example.data.model.PayoutMethod
import com.example.data.model.RewardTransactionEntity
import com.example.data.model.RewardTxType
import com.example.ui.MeloUiState
import com.example.ui.ads.AdManager
import com.example.ui.ads.AdMobBannerSlot
import com.example.ui.ads.AdUiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldMint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RewardsScreen(
    uiState: MeloUiState,
    adUiState: AdUiState,
    onWatchRewardedAd: () -> Unit,
    onClaimCheckIn: () -> Unit,
    onClaimMilestone: (String) -> Unit,
    onClaimStarterTask: (String) -> Unit,
    onBindReferral: (String, (String?) -> Unit) -> Unit,
    onShareReferral: () -> Unit,
    onConvertCoins: (Long, (String?) -> Unit) -> Unit,
    onRequestWithdraw: (Double, PayoutMethod, String, (String?) -> Unit) -> Unit,
    onCopiedCode: () -> Unit,
    onWatchNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val wallet = uiState.wallet
    val checkedInToday = uiState.isCheckedInToday()
    val claimedMilestones = wallet.claimedMilestones()
    val claimedTasks = wallet.claimedTasks()

    var showConvertDialog by remember { mutableStateOf(false) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var referralDraft by remember { mutableStateOf("") }
    var referralError by remember { mutableStateOf<String?>(null) }

    val estValuePhp = wallet.coinsBalance.toDouble() / EarningsRules.COINS_PER_PHP.toDouble()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Rewards & Coins",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Watch short dramas, collect coins & convert",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = "DEMO WALLET",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // Wallet Hero Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f)),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF2B1C06),
                                    Color(0xFF1A1123),
                                    Color(0xFF12121B),
                                ),
                            ),
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Gold Coins Balance",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MonetizationOn,
                                    contentDescription = null,
                                    tint = AmberGold,
                                    modifier = Modifier.size(28.dp),
                                )
                                Text(
                                    text = "%,d".format(wallet.coinsBalance),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = AmberGold,
                                )
                            }
                            Text(
                                text = "Est. ≈ ₱${String.format(Locale.US, "%.2f", estValuePhp)}  (10,000 coins = ₱1.00)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.08f),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.End,
                            ) {
                                Text(
                                    text = "Cash Balance",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.65f),
                                )
                                Text(
                                    text = "₱${String.format(Locale.US, "%.2f", wallet.cashBalancePhp)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = EmeraldMint,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { showConvertDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberGold,
                                contentColor = Color(0xFF281900),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_convert_button"),
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Convert", fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = { showWithdrawDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_withdraw_button"),
                        ) {
                            Icon(Icons.Outlined.AccountBalanceWallet, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Withdraw")
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Simulated local wallet. AdMob SDK uses test ads until you add your own live AdMob IDs.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        }

        // Real Google AdMob Rewarded Video Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    AmberGold.copy(alpha = 0.08f),
                                ),
                            ),
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.OndemandVideo,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Watch Ad · +${"%,d".format(AdManager.REWARDED_AD_COIN_BONUS)} coins",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                adUiState.isRewardedReady -> "Google AdMob test video ready"
                                adUiState.isRewardedLoading -> "Loading Google AdMob test ad..."
                                else -> adUiState.lastError ?: "Tap to load Google AdMob test ad"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                    Button(
                        onClick = onWatchRewardedAd,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("watch_rewarded_ad_button"),
                    ) {
                        Text(if (adUiState.isRewardedReady) "Watch" else "Load")
                    }
                }
            }
        }

        // 7-Day Daily Check-In Streak
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "7-Day Check-In Streak",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Current streak: Day ${wallet.checkInStreak} of 7",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = onClaimCheckIn,
                            enabled = !checkedInToday,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("claim_checkin_button"),
                        ) {
                            Text(if (checkedInToday) "Claimed" else "Check in")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(EarningsRules.dailyCheckInRewards) { idx, reward ->
                            val dayNum = idx + 1
                            val isDone = dayNum <= wallet.checkInStreak
                            val isNext = !checkedInToday && dayNum == ((wallet.checkInStreak % 7) + 1)

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    isDone -> MaterialTheme.colorScheme.primaryContainer
                                    isNext -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    width = if (isNext) 1.5.dp else 1.dp,
                                    color = when {
                                        isNext -> AmberGold
                                        isDone -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                                modifier = Modifier.width(68.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Day $dayNum",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (isDone) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Checked in",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.MonetizationOn,
                                            contentDescription = null,
                                            tint = AmberGold,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Text(
                                        text = "+${if (reward >= 1000) "${reward / 1000.0}k".replace(".0k", "k") else "$reward"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDone) MaterialTheme.colorScheme.primary else AmberGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Watch Milestones
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Schedule, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Daily Watch Bonuses",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Text(
                            text = "${wallet.watchSecondsToday}s watched",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                        )
                    }

                    EarningsRules.watchMilestones.forEach { ms ->
                        val isClaimed = ms.id in claimedMilestones
                        val isReady = !isClaimed && wallet.watchSecondsToday >= ms.targetSeconds
                        val progress = (wallet.watchSecondsToday.toFloat() / ms.targetSeconds.toFloat()).coerceIn(0f, 1f)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(ms.title, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "+${"%,d".format(ms.rewardCoins)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AmberGold,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(CircleShape),
                                    color = if (isClaimed) EmeraldMint else AmberGold,
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    if (isReady) onClaimMilestone(ms.id) else onWatchNow()
                                },
                                enabled = !isClaimed,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = when {
                                        isClaimed -> "Done"
                                        isReady -> "Claim"
                                        else -> "Watch"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Referral / Invite Friends
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.CardGiftcard, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Invite Friends", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Share your code so friends unlock +5,000 starter coins, or enter a friend's invite code below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Your invite code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = wallet.myReferralCode,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AmberGold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Row {
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(wallet.myReferralCode))
                                    onCopiedCode()
                                }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy invite code")
                                }
                                IconButton(onClick = onShareReferral) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share invite code")
                                }
                            }
                        }
                    }

                    if (wallet.boundReferralCode.isNotEmpty()) {
                        Text(
                            text = "Friend code applied: ${wallet.boundReferralCode} (+5,000 coins)",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldMint,
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = referralDraft,
                                onValueChange = {
                                    referralDraft = it.uppercase(Locale.US)
                                    referralError = null
                                },
                                placeholder = { Text("Enter friend code") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("referral_code_input"),
                            )
                            Button(
                                onClick = {
                                    onBindReferral(referralDraft) { err ->
                                        if (err == null) referralDraft = "" else referralError = err
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("apply_referral_button"),
                            ) {
                                Text("Apply")
                            }
                        }
                        if (referralError != null) {
                            Text(
                                text = referralError!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        // Starter Tasks
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("New User Bonus Tasks", style = MaterialTheme.typography.titleMedium)
                    EarningsRules.starterTasks.forEachIndexed { idx, task ->
                        val isClaimed = task.id in claimedTasks
                        val isReady = !isClaimed && uiState.isTaskReady(task.id)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${task.subtitle} · +${"%,d".format(task.rewardCoins)} coins",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isClaimed) EmeraldMint else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(
                                onClick = { onClaimStarterTask(task.id) },
                                enabled = isReady,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = when {
                                        isClaimed -> "Claimed"
                                        isReady -> "Claim"
                                        else -> "Pending"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        if (idx < EarningsRules.starterTasks.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        // Earnings Ledger
        item {
            Text(
                text = "Earnings & Payout History",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (uiState.transactions.isEmpty()) {
            item {
                Text(
                    text = "Watch reels or check in to see your reward history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(uiState.transactions, key = { "tx_${it.id}" }) { tx ->
                TransactionRow(tx = tx)
            }
        }

        // AdMob Banner Ad Slot
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "AdMob Banner (Test Mode)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AdMobBannerSlot()
            }
        }
    }

    if (showConvertDialog) {
        ConvertCoinsDialog(
            availableCoins = wallet.coinsBalance,
            onDismiss = { showConvertDialog = false },
            onConvert = onConvertCoins,
        )
    }

    if (showWithdrawDialog) {
        DemoWithdrawDialog(
            cashBalancePhp = wallet.cashBalancePhp,
            onDismiss = { showWithdrawDialog = false },
            onWithdraw = onRequestWithdraw,
        )
    }
}

@Composable
private fun TransactionRow(tx: RewardTransactionEntity) {
    val dateStr = remember(tx.createdAt) {
        SimpleDateFormat("MMM d · h:mm a", Locale.US).format(Date(tx.createdAt))
    }
    val type = tx.typeEnum()
    val valueText = when (type) {
        RewardTxType.EARNED -> "+${"%,d".format(tx.coinsDelta)}"
        RewardTxType.CONVERTED -> "+₱${String.format(Locale.US, "%.2f", tx.cashDeltaPhp)}"
        RewardTxType.WITHDRAWAL -> "-₱${String.format(Locale.US, "%.2f", -tx.cashDeltaPhp)}"
    }
    val valueColor = when (type) {
        RewardTxType.EARNED -> AmberGold
        RewardTxType.CONVERTED -> EmeraldMint
        RewardTxType.WITHDRAWAL -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$dateStr · ${tx.statusLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                color = valueColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ConvertCoinsDialog(
    availableCoins: Long,
    onDismiss: () -> Unit,
    onConvert: (Long, (String?) -> Unit) -> Unit,
) {
    val maxConvertible = (availableCoins / EarningsRules.COINS_PER_PHP) * EarningsRules.COINS_PER_PHP
    val presets = remember(maxConvertible) {
        listOf(10_000L, 20_000L, 50_000L, maxConvertible).filter { it >= 10_000L }.distinct()
    }
    var selected by remember { mutableLongStateOf(presets.firstOrNull() ?: 10_000L) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Convert coins to cash") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Rate: 10,000 coins = ₱1.00\nAvailable: ${"%,d".format(availableCoins)} coins",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (maxConvertible < 10_000L) {
                    Text(
                        text = "Collect at least 10,000 coins to convert.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmberGold,
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets) { amount ->
                            FilterChip(
                                selected = selected == amount,
                                onClick = {
                                    selected = amount
                                    errorMsg = null
                                },
                                label = { Text("₱${amount / EarningsRules.COINS_PER_PHP}") },
                            )
                        }
                    }
                    Text(
                        text = "Convert ${"%,d".format(selected)} coins → ₱${String.format(Locale.US, "%.2f", selected / 10_000.0)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = EmeraldMint,
                    )
                }
                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConvert(selected) { err ->
                        if (err == null) onDismiss() else errorMsg = err
                    }
                },
                enabled = maxConvertible >= 10_000L,
                modifier = Modifier.testTag("confirm_convert_button"),
            ) { Text("Convert") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun DemoWithdrawDialog(
    cashBalancePhp: Double,
    onDismiss: () -> Unit,
    onWithdraw: (Double, PayoutMethod, String, (String?) -> Unit) -> Unit,
) {
    var method by remember { mutableStateOf(PayoutMethod.GCASH) }
    var amountPhp by remember { mutableDoubleStateOf(1.0) }
    var accountInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Withdraw (Demo Simulation)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Cash balance: ₱${String.format(Locale.US, "%.2f", cashBalancePhp)}\nThis logs a simulated payout request locally—no real transfer occurs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PayoutMethod.entries.forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(pm.label) },
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EarningsRules.withdrawAmountsPhp) { amt ->
                        FilterChip(
                            selected = amountPhp == amt.toDouble(),
                            onClick = {
                                amountPhp = amt.toDouble()
                                errorMsg = null
                            },
                            label = { Text("₱$amt") },
                        )
                    }
                }
                OutlinedTextField(
                    value = accountInput,
                    onValueChange = {
                        accountInput = it
                        errorMsg = null
                    },
                    label = { Text("${method.label} mobile / account") },
                    placeholder = { Text("0917 000 0000") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onWithdraw(amountPhp, method, accountInput) { err ->
                        if (err == null) onDismiss() else errorMsg = err
                    }
                },
                enabled = cashBalancePhp >= 1.0,
            ) { Text("Submit demo request") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
