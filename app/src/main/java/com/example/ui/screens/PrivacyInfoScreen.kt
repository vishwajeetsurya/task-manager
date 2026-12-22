package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.UdayaCard
import com.example.ui.theme.UdayaThemeExtras

@Composable
fun PrivacyInfoScreen(
    modifier: Modifier = Modifier
) {
    val extended = UdayaThemeExtras.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "privacy_hero") {
            UdayaCard(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                containerColor = extended.successContainer.copy(alpha = 0.7f),
                borderColor = null,
                contentPadding = PaddingValues(20.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = extended.success,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.privacy_hero_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = extended.onSuccessContainer
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.privacy_hero_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = extended.onSuccessContainer.copy(alpha = 0.9f)
                )
            }
        }

        item(key = "privacy_storage") {
            PrivacySectionCard(
                icon = Icons.Outlined.PhoneAndroid,
                title = stringResource(R.string.privacy_section_storage_title),
                body = stringResource(R.string.privacy_section_storage_body)
            )
        }

        item(key = "privacy_backup") {
            PrivacySectionCard(
                icon = Icons.Outlined.FolderOpen,
                title = stringResource(R.string.privacy_section_backup_title),
                body = stringResource(R.string.privacy_section_backup_body)
            )
        }

        item(key = "privacy_notif") {
            PrivacySectionCard(
                icon = Icons.Outlined.NotificationsActive,
                title = stringResource(R.string.privacy_section_notif_title),
                body = stringResource(R.string.privacy_section_notif_body)
            )
        }

        item(key = "privacy_control") {
            PrivacySectionCard(
                icon = Icons.Outlined.DeleteForever,
                title = stringResource(R.string.privacy_section_control_title),
                body = stringResource(R.string.privacy_section_control_body)
            )
        }
    }
}

@Composable
private fun PrivacySectionCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    UdayaCard(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
