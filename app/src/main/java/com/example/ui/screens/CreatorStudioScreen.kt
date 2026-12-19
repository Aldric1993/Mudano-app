package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.data.model.DramaGenre
import com.example.data.remote.DramaSubmissionInput
import com.example.data.remote.FirestoreDramaSubmission
import com.example.data.remote.FirestorePublishedDrama
import com.example.ui.MeloUiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonRose
import com.example.ui.theme.EmeraldMint

private enum class StudioTab(val label: String) {
    SUBMIT("Submit"),
    MY_SUBMISSIONS("My Uploads"),
    ADMIN_REVIEW("Review Queue"),
}

@Composable
fun CreatorStudioScreen(
    uiState: MeloUiState,
    onBack: () -> Unit,
    onSubmitDrama: (DramaSubmissionInput, (String?) -> Unit) -> Unit,
    onPublishDirect: (DramaSubmissionInput, (String?) -> Unit) -> Unit,
    onDeleteSubmission: (String) -> Unit,
    onApproveSubmission: (FirestoreDramaSubmission, String) -> Unit,
    onRejectSubmission: (String, String) -> Unit,
    onUnpublishDrama: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val tabs = remember(uiState.isAdmin) {
        if (uiState.isAdmin) StudioTab.entries else listOf(StudioTab.SUBMIT, StudioTab.MY_SUBMISSIONS)
    }
    var selectedTab by remember { mutableStateOf(StudioTab.SUBMIT) }
    val pendingCount = remember(uiState.adminSubmissions) {
        uiState.adminSubmissions.count { it.status == "pending" }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("studio_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to profile",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Creator Studio",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (uiState.isAdmin) "Owner / Admin mode · Direct publish & review"
                    else "Partner creator portal · Admin approval required",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.isAdmin) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEach { tab ->
                val label = when (tab) {
                    StudioTab.MY_SUBMISSIONS -> "My Uploads (${uiState.mySubmissions.size})"
                    StudioTab.ADMIN_REVIEW -> if (pendingCount > 0) "Review ($pendingCount)" else "Review"
                    StudioTab.SUBMIT -> tab.label
                }
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("studio_tab_${tab.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when (selectedTab) {
            StudioTab.SUBMIT -> SubmitDramaForm(
                isAdmin = uiState.isAdmin,
                onSubmitForReview = { input, cb ->
                    onSubmitDrama(input) { err ->
                        cb(err)
                        if (err == null) selectedTab = StudioTab.MY_SUBMISSIONS
                    }
                },
                onPublishDirect = onPublishDirect,
            )

            StudioTab.MY_SUBMISSIONS -> MySubmissionsList(
                submissions = uiState.mySubmissions,
                onDelete = onDeleteSubmission,
                onStartSubmit = { selectedTab = StudioTab.SUBMIT },
            )

            StudioTab.ADMIN_REVIEW -> AdminReviewQueue(
                submissions = uiState.adminSubmissions,
                publishedDramas = uiState.publishedCloudDramas,
                onApprove = onApproveSubmission,
                onReject = onRejectSubmission,
                onUnpublish = onUnpublishDrama,
            )
        }
    }
}

@Composable
private fun SubmitDramaForm(
    isAdmin: Boolean,
    onSubmitForReview: (DramaSubmissionInput, (String?) -> Unit) -> Unit,
    onPublishDirect: (DramaSubmissionInput, (String?) -> Unit) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var tagline by remember { mutableStateOf("") }
    var synopsis by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf(DramaGenre.ROMANCE) }
    var audioBadge by remember { mutableStateOf("Original · EN") }
    var castCsv by remember { mutableStateOf("") }
    var episodeNumberText by remember { mutableStateOf("1") }
    var episodeTitle by remember { mutableStateOf("") }
    var durationText by remember { mutableStateOf("90") }
    var videoUrl by remember { mutableStateOf("") }
    var posterUrl by remember { mutableStateOf("") }
    var rightsConfirmed by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    val availableGenres = remember { DramaGenre.entries.filter { it != DramaGenre.ALL } }

    fun buildInput(): DramaSubmissionInput = DramaSubmissionInput(
        title = title,
        tagline = tagline,
        synopsis = synopsis,
        genre = selectedGenre,
        audioBadge = audioBadge,
        castCsv = castCsv,
        episodeNumber = episodeNumberText.toIntOrNull() ?: 1,
        episodeTitle = episodeTitle,
        durationSec = durationText.toIntOrNull() ?: 90,
        videoUrl = videoUrl,
        posterUrl = posterUrl,
        rightsConfirmed = rightsConfirmed,
    )

    fun clearForm() {
        title = ""
        tagline = ""
        synopsis = ""
        castCsv = ""
        episodeNumberText = "1"
        episodeTitle = ""
        durationText = "90"
        videoUrl = ""
        posterUrl = ""
        rightsConfirmed = false
        formError = null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, CrimsonRose.copy(alpha = 0.4f)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MovieCreation,
                        contentDescription = null,
                        tint = CrimsonRose,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = if (isAdmin) {
                            "Publish studio originals directly to Discover & For You, or submit partner episodes to the review queue."
                        } else {
                            "Submit a licensed short drama using a direct HTTPS video link (MP4). All submissions are reviewed by the Mudano AI Box owner before appearing to watchers."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; formError = null },
                label = { Text("Series title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("studio_title_input"),
            )
        }
        item {
            OutlinedTextField(
                value = tagline,
                onValueChange = { tagline = it; formError = null },
                label = { Text("Short hook / tagline") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = synopsis,
                onValueChange = { synopsis = it; formError = null },
                label = { Text("Synopsis") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Genre", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    availableGenres.forEach { genre ->
                        FilterChip(
                            selected = selectedGenre == genre,
                            onClick = { selectedGenre = genre },
                            label = { Text(genre.label) },
                        )
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = episodeNumberText,
                    onValueChange = { episodeNumberText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Ep #") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.32f),
                )
                OutlinedTextField(
                    value = episodeTitle,
                    onValueChange = { episodeTitle = it; formError = null },
                    label = { Text("Episode title") },
                    singleLine = true,
                    modifier = Modifier.weight(0.68f),
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Duration (sec)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.45f),
                )
                OutlinedTextField(
                    value = audioBadge,
                    onValueChange = { audioBadge = it },
                    label = { Text("Audio / language") },
                    singleLine = true,
                    modifier = Modifier.weight(0.55f),
                )
            }
        }
        item {
            OutlinedTextField(
                value = castCsv,
                onValueChange = { castCsv = it },
                label = { Text("Cast (comma-separated, optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = videoUrl,
                onValueChange = { videoUrl = it; formError = null },
                label = { Text("Direct HTTPS video URL (MP4)") },
                placeholder = { Text("https://example.com/episode1.mp4") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("studio_video_url_input"),
            )
        }
        item {
            OutlinedTextField(
                value = posterUrl,
                onValueChange = { posterUrl = it; formError = null },
                label = { Text("Optional poster URL (https://...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { rightsConfirmed = !rightsConfirmed }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = rightsConfirmed,
                    onCheckedChange = { rightsConfirmed = it; formError = null },
                    modifier = Modifier.testTag("studio_rights_checkbox"),
                )
                Text(
                    text = "I own or hold distribution rights to this drama and grant Mudano AI Box permission to stream it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (formError != null) {
            item {
                Text(
                    text = formError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (isBusy) return@Button
                        isBusy = true
                        formError = null
                        onSubmitForReview(buildInput()) { err ->
                            isBusy = false
                            if (err != null) formError = err else clearForm()
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("studio_submit_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBusy) "Submitting…" else "Submit for Review")
                }

                if (isAdmin) {
                    OutlinedButton(
                        onClick = {
                            if (isBusy) return@OutlinedButton
                            isBusy = true
                            formError = null
                            onPublishDirect(buildInput()) { err ->
                                isBusy = false
                                if (err != null) formError = err else clearForm()
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("studio_publish_direct_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.6f)),
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, null, tint = EmeraldMint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Publish Directly as Studio Original", color = EmeraldMint)
                    }
                }
            }
        }
    }
}

@Composable
private fun MySubmissionsList(
    submissions: List<FirestoreDramaSubmission>,
    onDelete: (String) -> Unit,
    onStartSubmit: () -> Unit,
) {
    val context = LocalContext.current
    if (submissions.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MovieCreation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(44.dp),
                )
                Text("No submissions yet", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Submit your first licensed short drama for owner review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onStartSubmit, shape = RoundedCornerShape(12.dp)) {
                    Text("Submit Drama")
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(submissions, key = { it.id }) { sub ->
            val (badgeColor, badgeText) = when (sub.status) {
                "approved" -> EmeraldMint to "Approved · Live"
                "rejected" -> MaterialTheme.colorScheme.error to "Rejected"
                else -> AmberGold to "Pending Review"
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = sub.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = badgeColor.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(
                        text = "Ep ${sub.episodeNumber}: ${sub.episodeTitle} · ${sub.genre} · ${sub.durationSec}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (sub.reviewNote.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = "Reviewer note: ${sub.reviewNote}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { openExternalUrl(context, sub.videoUrl) }) {
                            Icon(Icons.Outlined.OpenInNew, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Preview link")
                        }
                        if (sub.status != "approved") {
                            IconButton(onClick = { onDelete(sub.id) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete submission",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminReviewQueue(
    submissions: List<FirestoreDramaSubmission>,
    publishedDramas: List<FirestorePublishedDrama>,
    onApprove: (FirestoreDramaSubmission, String) -> Unit,
    onReject: (String, String) -> Unit,
    onUnpublish: (String) -> Unit,
) {
    val context = LocalContext.current
    var unpublishTarget by remember { mutableStateOf<FirestorePublishedDrama?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.AdminPanelSettings, null, tint = AmberGold, modifier = Modifier.size(20.dp))
                Text("Partner Submissions (${submissions.size})", style = MaterialTheme.typography.titleMedium)
            }
        }

        if (submissions.isEmpty()) {
            item {
                Text(
                    text = "No creator submissions in the queue yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(submissions, key = { it.id }) { sub ->
                var noteDraft by remember(sub.id) { mutableStateOf(sub.reviewNote) }
                val isPending = sub.status == "pending"
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isPending) AmberGold.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sub.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "By ${sub.creatorName} · Ep ${sub.episodeNumber}: ${sub.episodeTitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = sub.status.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = when (sub.status) {
                                    "approved" -> EmeraldMint
                                    "rejected" -> MaterialTheme.colorScheme.error
                                    else -> AmberGold
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(sub.synopsis, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        TextButton(
                            onClick = { openExternalUrl(context, sub.videoUrl) },
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Icon(Icons.Outlined.OpenInNew, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(sub.videoUrl, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        if (isPending) {
                            OutlinedTextField(
                                value = noteDraft,
                                onValueChange = { noteDraft = it },
                                label = { Text("Optional review note") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = { onApprove(sub, noteDraft) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldMint, contentColor = Color(0xFF041C14)),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Approve")
                                }
                                OutlinedButton(
                                    onClick = { onReject(sub.id, noteDraft) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                ) {
                                    Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Reject", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(6.dp))
            Text("Live Cloud Dramas (${publishedDramas.size})", style = MaterialTheme.typography.titleMedium)
        }

        if (publishedDramas.isEmpty()) {
            item {
                Text(
                    text = "No cloud-published dramas yet. Approved partner uploads and Studio originals appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(publishedDramas, key = { it.id }) { drama ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(drama.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${drama.sourceType} · ${drama.creatorName} · Ep ${drama.episodeNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { unpublishTarget = drama }) {
                            Text("Unpublish", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    unpublishTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { unpublishTarget = null },
            title = { Text("Unpublish drama?") },
            text = { Text("Remove \"${target.title}\" from Discover and For You for all watchers?") },
            confirmButton = {
                TextButton(onClick = {
                    val id = target.id
                    unpublishTarget = null
                    onUnpublish(id)
                }) { Text("Unpublish", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { unpublishTarget = null }) { Text("Cancel") }
            },
        )
    }
}

private fun openExternalUrl(context: android.content.Context, rawUrl: String) {
    if (!rawUrl.startsWith("https://")) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, rawUrl.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
