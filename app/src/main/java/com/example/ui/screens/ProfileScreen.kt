package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DatingProfile
import com.example.model.UserPreferences
import com.example.ui.components.ProfilePortraitImage
import com.example.ui.theme.AtlanticTeal
import com.example.ui.theme.SunsetCoral

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: DatingProfile,
    preferences: UserPreferences,
    isSaving: Boolean,
    onEditProfile: () -> Unit,
    onToggleDiscovery: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    var showSafetyDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Your Space Coast Profile",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 4.dp)
            )

            // Profile Card Summary
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ProfilePortraitImage(
                            photoBase64 = profile.photoBase64,
                            avatarPresetKey = profile.avatarPreset,
                            contentDescription = "Your profile photo",
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${profile.displayName}, ${profile.age}",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = SunsetCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${profile.city}, FL • ${profile.lookingFor}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (profile.occupation.isNotBlank()) {
                                Text(
                                    text = profile.occupation,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AtlanticTeal
                                )
                            }
                        }
                    }

                    if (profile.bio.isNotBlank()) {
                        Text(
                            text = profile.bio,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }

                    val allInterests = profile.allInterests()
                    if (allInterests.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Interests & Custom Hobbies",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                allInterests.forEach { tag ->
                                    val isCustom = profile.customInterests.any { it.equals(tag, ignoreCase = true) }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (isCustom) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        }
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onEditProfile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Edit Profile, Photos & Hobbies")
                    }
                }
            }

            // Discovery Visibility Toggle
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Visible in Brevard Discovery", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (profile.discoveryActive) {
                                "Other Orbit 321 members can discover your card."
                            } else {
                                "Discovery paused. Existing matches can still chat."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = profile.discoveryActive,
                        onCheckedChange = onToggleDiscovery,
                        modifier = Modifier.testTag("discovery_visibility_switch")
                    )
                }
            }

            // Saved Filter Summary
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, tint = AtlanticTeal)
                        Text("Active Discovery Filters", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Ages ${preferences.minAge}–${preferences.maxAge} • " +
                            if (preferences.selectedCities.isEmpty()) "All Brevard County" else preferences.selectedCities.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (preferences.selectedFilterInterests.isEmpty()) {
                            "Interests: Any Space Coast interest"
                        } else {
                            "Filtering (${if (preferences.filterMatchAll) "All" else "Any"}): ${preferences.selectedFilterInterests.joinToString(", ")}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SunsetCoral
                    )
                }
            }

            // Safety, Community Guidelines & Account Controls
            OutlinedButton(
                onClick = { showSafetyDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("safety_guidelines_button")
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = AtlanticTeal)
                Spacer(Modifier.width(8.dp))
                Text("Safety & Community Guidelines")
            }

            OutlinedButton(
                onClick = onSignOut,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }

            TextButton(
                onClick = { showDeleteConfirm = true },
                enabled = !isSaving,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("delete_account_button")
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Delete Profile & Account Data")
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showSafetyDialog) {
        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            title = { Text("Space Coast Safety & Privacy") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• 18+ Community: All Orbit 321 members must be 18 or older.")
                    Text("• Respectful & PG-13: Keep profiles, photos, and chats friendly and respectful.")
                    Text("• Meet Safely: Always meet first dates in public Brevard County spots like Cocoa Beach Pier, EGAD, or Viera.")
                    Text("• Privacy: Your email and preferences stay private; only your public Space Coast card appears in Discover when enabled.")
                    Text("• Moderation: Use Block & Report anytime from any profile card or conversation.")
                }
            },
            confirmButton = {
                Button(onClick = { showSafetyDialog = false }) {
                    Text("Got it")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Profile & Account?") },
            text = {
                Text("This permanently removes your Orbit 321 dating profile, saved filters, likes, matches, and account. This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
