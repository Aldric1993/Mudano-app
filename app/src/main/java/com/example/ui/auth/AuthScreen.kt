package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonRose
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ObsidianBg
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

suspend fun signOutFromGoogle(context: Context) {
    withContext(NonCancellable) {
        runCatching {
            val credentialManager = CredentialManager.create(context)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }.onFailure { err ->
            Log.w("Auth", "Unable to clear credential state: ${err.message}")
        }
        Firebase.auth.signOut()
    }
}

private suspend fun exchangeGoogleIdToken(idToken: String): FirebaseUser? {
    val authCredential = GoogleAuthProvider.getCredential(idToken, null)
    val result = Firebase.auth.signInWithCredential(authCredential).await()
    return result.user
}

private suspend fun performInteractiveGoogleSignIn(context: Context): Result<FirebaseUser?> {
    val activity = context.findActivity()
        ?: return Result.failure(IllegalStateException("Unable to open Google Sign-In from this screen."))
    val webClientId = context.getString(R.string.default_web_client_id)
    val credentialManager = CredentialManager.create(context)
    val option = GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()

    return try {
        val response = credentialManager.getCredential(context = activity, request = request)
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
            Result.success(exchangeGoogleIdToken(googleIdCredential.idToken))
        } else {
            Result.failure(IllegalStateException("Unexpected sign-in credential received."))
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "User cancelled Google Sign-In: ${e.message}")
        Result.success(null)
    } catch (e: GetCredentialException) {
        Log.e("Auth", "Google Sign-In failed: ${e.message}", e)
        Result.failure(IllegalStateException(e.message ?: "Google Sign-In failed. Please try again."))
    } catch (e: Exception) {
        Log.e("Auth", "Firebase credential exchange failed: ${e.message}", e)
        Result.failure(IllegalStateException(e.message ?: "Could not complete sign-in."))
    }
}

private suspend fun attemptAutoSignIn(context: Context): FirebaseUser? {
    val activity = context.findActivity() ?: return null
    val webClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
        ?: return null
    val credentialManager = CredentialManager.create(context)
    val option = GetGoogleIdOption.Builder()
        .setServerClientId(webClientId)
        .setFilterByAuthorizedAccounts(true)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()

    return try {
        val response = credentialManager.getCredential(context = activity, request = request)
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
            exchangeGoogleIdToken(googleIdCredential.idToken)
        } else {
            null
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: NoCredentialException) {
        null
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "Auto sign-in dismissed: ${e.message}")
        null
    } catch (e: Exception) {
        Log.w("Auth", "Auto sign-in skipped: ${e.message}")
        null
    }
}

@Composable
fun AuthScreen(
    onSignedIn: (FirebaseUser) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }
    var isCheckingAutoSignIn by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val autoUser = attemptAutoSignIn(context)
        isCheckingAutoSignIn = false
        if (autoUser != null) {
            onSignedIn(autoUser)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ObsidianBg,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF1F0C1C),
                            ObsidianBg,
                            ObsidianBg,
                        ),
                    ),
                )
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .align(Alignment.Center)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // Featured poster triptych
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PosterTile(
                        resId = R.drawable.img_poster_moonlight_heir,
                        contentDescription = "Moonlight Heir drama poster",
                        modifier = Modifier.weight(0.9f),
                    )
                    PosterTile(
                        resId = R.drawable.img_poster_midnight_ceo,
                        contentDescription = "Midnight Umbrella drama poster",
                        modifier = Modifier.weight(1.15f),
                        accentBorder = true,
                    )
                    PosterTile(
                        resId = R.drawable.img_poster_crimson_vow,
                        contentDescription = "Crimson Vow drama poster",
                        modifier = Modifier.weight(0.9f),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = CrimsonRose.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CrimsonRose.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = "VERTICAL SHORT DRAMAS",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonRose,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                    Text(
                        text = "Mudano AI Box",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Create your free watcher account with Google to save dramas, sync progress across devices, and track your rewards wallet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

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
                        AuthFeatureRow(
                            icon = Icons.Rounded.Bookmark,
                            tint = CrimsonRose,
                            title = "Personal watchlist & history",
                            subtitle = "Pick up every episode right where you paused.",
                        )
                        AuthFeatureRow(
                            icon = Icons.Rounded.MonetizationOn,
                            tint = AmberGold,
                            title = "Synced demo rewards wallet",
                            subtitle = "Keep check-in streaks, tasks, and coin history safe.",
                        )
                        AuthFeatureRow(
                            icon = Icons.Rounded.CloudDone,
                            tint = EmeraldMint,
                            title = "Private & secure account",
                            subtitle = "Your profile stays private. Only your comments are shared.",
                        )
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isSigningIn) return@Button
                        errorMessage = null
                        isSigningIn = true
                        scope.launch {
                            val result = performInteractiveGoogleSignIn(context)
                            isSigningIn = false
                            result.fold(
                                onSuccess = { user ->
                                    if (user != null) onSignedIn(user)
                                },
                                onFailure = { err ->
                                    errorMessage = err.message ?: "Google Sign-In failed."
                                },
                            )
                        }
                    },
                    enabled = !isSigningIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF14141F),
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                ) {
                    if (isSigningIn || isCheckingAutoSignIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF14141F),
                        )
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            text = if (isCheckingAutoSignIn) "Checking account…" else "Signing in…",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            text = "Continue with Google",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Text(
                    text = "New watchers automatically receive 12,500 starter coins in their Demo Wallet.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun PosterTile(
    resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    accentBorder: Boolean = false,
) {
    Surface(
        modifier = modifier.aspectRatio(0.68f),
        shape = RoundedCornerShape(18.dp),
        border = if (accentBorder) {
            BorderStroke(1.5.dp, AmberGold.copy(alpha = 0.7f))
        } else {
            BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        },
        shadowElevation = if (accentBorder) 12.dp else 4.dp,
    ) {
        Image(
            painter = painterResource(resId),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(18.dp)),
        )
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = tint.copy(alpha = 0.14f),
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
