package com.gfreeman.takeme.home.view.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.gfreeman.takeme.R
import com.gfreeman.takeme.home.viewmodel.profile.ProfileViewModel

/**
 * ProfileScreen Composable.
 *
 * REPLACING CUSTOM VIEWS:
 * In XML, ProfileSectionItem was a custom ConstraintLayout view. In Compose, we replace it with
 * lightweight, stateless, reusable Composable functions (ProfileOptionItem & ProfileCardSection).
 */
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onLogoutClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isLoggedOut) {
        if (uiState.isLoggedOut){
            onLogoutClick()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        // Screen Title
        Text(
            text = stringResource(R.string.profile_screen_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        // User Header Card
        val displayName = if (uiState.isGuest) {
            stringResource(R.string.profile_guest_name)
        } else {
            uiState.name.ifBlank { stringResource(R.string.profile_default_user_name) }
        }
        val displayEmail = if (uiState.isGuest) {
            stringResource(R.string.profile_not_signed_in)
        } else {
            uiState.email
        }
        UserProfileCard(
            name = displayName,
            email = displayEmail,
            photoUrl = uiState.profilePic
        )

        Spacer(modifier = Modifier.height(16.dp))

        // General Settings Card
        ProfileCardSection(title = stringResource(R.string.profile_section_general)) {
            ProfileOptionItem(
                iconRes = R.drawable.user_settings_item,
                title = stringResource(R.string.profile_edit_title),
                subtitle = stringResource(R.string.profile_edit_subtitle),
                onClick = { /* Handle Edit Profile */ },
                enabled = !uiState.isLoggingOut
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            ProfileOptionItem(
                iconRes = R.drawable.key_password_settings,
                title = stringResource(R.string.profile_change_password_title),
                subtitle = stringResource(R.string.profile_change_password_subtitle),
                onClick = { /* Handle Change Password */ },
                enabled = !uiState.isLoggingOut
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            ProfileOptionItem(
                iconRes = R.drawable.user_terms_settings,
                title = stringResource(R.string.profile_terms_title),
                subtitle = stringResource(R.string.profile_terms_subtitle),
                onClick = { /* Handle Terms */ },
                enabled = !uiState.isLoggingOut
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            ProfileOptionItem(
                iconRes = R.drawable.credit_card_settings,
                title = stringResource(R.string.profile_add_card_title),
                subtitle = stringResource(R.string.profile_add_card_subtitle),
                onClick = { /* Handle Add Card */ },
                enabled = !uiState.isLoggingOut
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Preferences Settings Card
        ProfileCardSection(title = stringResource(R.string.profile_section_preferences)) {
            ProfileOptionItem(
                iconRes = R.drawable.notification_settings,
                title = stringResource(R.string.profile_notifications_title),
                subtitle = stringResource(R.string.profile_notifications_subtitle),
                onClick = { /* Handle Notifications */ },
                enabled = !uiState.isLoggingOut
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            ProfileOptionItem(
                iconRes = R.drawable.help_settings,
                title = stringResource(R.string.profile_faq_title),
                subtitle = stringResource(R.string.profile_faq_subtitle),
                onClick = { /* Handle FAQ */ },
                enabled = !uiState.isLoggingOut
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            ProfileOptionItem(
                iconRes = R.drawable.user_logout_settings,
                title = stringResource(R.string.profile_logout_title),
                subtitle = if (uiState.isLoggingOut) {
                    stringResource(R.string.profile_logging_out_subtitle)
                } else {
                    stringResource(R.string.profile_logout_subtitle)
                },
                onClick = {
                    viewModel.logOut()
                },
                enabled = !uiState.isLoggingOut,
                isLoading = uiState.isLoggingOut
            )
        }
    }
}

/**
 * Header card showing User picture, name, and email.
 */
@Composable
fun UserProfileCard(
    name: String,
    email: String,
    photoUrl: String?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val defaultAvatar = painterResource(id = R.drawable.user_circle_profile_com)
            AsyncImage(
                model = photoUrl,
                contentDescription = stringResource(R.string.profile_picture_cd),
                placeholder = defaultAvatar, // shown while downloading
                error = defaultAvatar,       // shown if offline or download fails
                fallback = defaultAvatar,    // shown when photoUrl is null (email/guest users)
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Reusable Card container for a section of options.
 */
@Composable
fun ProfileCardSection(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)
            )
            content()
        }
    }
}

/**
 * Reusable Composable replacing legacy ProfileSectionItem custom view.
 */
@Composable
fun ProfileOptionItem(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled && !isLoading) { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isLoading){
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline
            )
        }
    }
}
