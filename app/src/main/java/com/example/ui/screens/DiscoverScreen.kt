package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BrevardConstants
import com.example.model.DatingMatch
import com.example.model.DatingProfile
import com.example.model.DiscoverCandidate
import com.example.ui.OrbitDashboardData
import com.example.ui.components.FilterModalSheet
import com.example.ui.components.ProfilePortraitImage
import com.example.ui.theme.AtlanticTeal
import com.example.ui.theme.RocketGold
import com.example.ui.theme.SpaceIndigo
import com.example.ui.theme.SunsetCoral

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    data: OrbitDashboardData,
    celebratedMatch: DatingMatch?,
    onDismissMatchCelebration: () -> Unit,
    onOpenChat: (String) -> Unit,
    onSwipe: (DatingProfile, String) -> Unit,
    onToggleFilterInterest: (String) -> Unit,
    onAddCustomFilterInterest: (String) -> Unit,
    onRemoveCustomFilterInterest: (String) -> Unit,
    onToggleCityFilter: (String) -> Unit,
    onSetMatchAll: (Boolean) -> Unit,
    onSetAgeRange: (Long, Long) -> Unit,
    onClearAllFilters: () -> Unit,
    onResetPasses: () -> Unit,
    onBlockAndReport: (targetUid: String, reason: String, details: String, report: Boolean) -> Unit,
    onEditMyInterests: () -> Unit
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    var showQuickCustomDialog by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<DatingProfile?>(null) }

    val prefs = data.preferences
    val activeFilterCount = prefs.selectedFilterInterests.size +
        prefs.selectedCities.size +
        if (prefs.minAge > 18L || prefs.maxAge < 65L) 1 else 0

    val allAvailableInterests = remember(prefs.customInterests) {
        (BrevardConstants.PREDEFINED_INTERESTS + prefs.customInterests).distinctBy { it.lowercase() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Orbit 321",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (prefs.selectedCities.isEmpty()) "All Brevard County, FL"
                    else prefs.selectedCities.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledTonalButton(
                onClick = { showFilterSheet = true },
                modifier = Modifier.testTag("open_filters_button")
            ) {
                BadgedBox(
                    badge = {
                        if (activeFilterCount > 0) {
                            Badge(containerColor = SunsetCoral, contentColor = Color.White) {
                                Text(activeFilterCount.toString())
                            }
                        }
                    }
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = "Filter matches")
                }
                Spacer(Modifier.width(8.dp))
                Text("Filters")
            }
        }

        // Quick Horizontal Interest & Hobby Filter Strip
        LazyRow(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "add_custom_quick") {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, RocketGold.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .clickable { showQuickCustomDialog = true }
                        .testTag("quick_add_custom_interest")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Custom", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            items(allAvailableInterests, key = { it.lowercase() }) { interest ->
                val selected = prefs.selectedFilterInterests.any { it.equals(interest, ignoreCase = true) }
                FilterChip(
                    selected = selected,
                    onClick = { onToggleFilterInterest(interest) },
                    label = { Text(interest) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SunsetCoral,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        // Main Card Deck Area
        Box(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            val topCandidate = data.discoverDeck.firstOrNull()
            AnimatedContent(
                targetState = topCandidate,
                label = "discover_card_transition"
            ) { candidate ->
                if (candidate == null) {
                    EmptyDiscoverState(
                        hasActiveFilters = activeFilterCount > 0,
                        passedCount = data.passedProfilesCount,
                        onClearFilters = onClearAllFilters,
                        onResetPasses = onResetPasses,
                        onEditMyInterests = onEditMyInterests
                    )
                } else {
                    DiscoverProfileCard(
                        candidate = candidate,
                        activeFilterInterests = prefs.selectedFilterInterests,
                        onPass = { onSwipe(candidate.profile, "PASS") },
                        onSpark = { onSwipe(candidate.profile, "SPARK") },
                        onLike = { onSwipe(candidate.profile, "LIKE") },
                        onReportUser = { reportTarget = candidate.profile }
                    )
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterModalSheet(
            preferences = prefs,
            onToggleInterest = onToggleFilterInterest,
            onAddCustomInterest = onAddCustomFilterInterest,
            onRemoveCustomInterest = onRemoveCustomFilterInterest,
            onToggleCity = onToggleCityFilter,
            onSetMatchAll = onSetMatchAll,
            onSetAgeRange = onSetAgeRange,
            onClearAll = onClearAllFilters,
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showQuickCustomDialog) {
        var customText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickCustomDialog = false },
            title = { Text("Add Custom Interest Filter") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Filter potential Space Coast matches by any custom hobby or passion.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = customText,
                        onValueChange = { if (it.length <= 32) customText = it },
                        placeholder = { Text("e.g. Bioluminescent Kayaking") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_custom_interest_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCustomFilterInterest(customText)
                        showQuickCustomDialog = false
                    },
                    enabled = customText.trim().length >= 2,
                    modifier = Modifier.testTag("confirm_quick_custom_interest")
                ) {
                    Text("Add & Filter")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickCustomDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (reportTarget != null) {
        ReportBlockDialog(
            targetName = reportTarget!!.displayName,
            onDismiss = { reportTarget = null },
            onConfirm = { reason, details, submitReport ->
                onBlockAndReport(reportTarget!!.userId, reason, details, submitReport)
                reportTarget = null
            }
        )
    }

    if (celebratedMatch != null) {
        val partnerName = celebratedMatch.partnerName(data.myProfile?.userId ?: "")
        val partnerCity = celebratedMatch.partnerCity(data.myProfile?.userId ?: "")
        AlertDialog(
            onDismissRequest = onDismissMatchCelebration,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = SunsetCoral,
                    modifier = Modifier.size(40.dp)
                )
            },
            title = { Text("Liftoff! It's a Match!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("You and $partnerName ($partnerCity) both sparked on Orbit 321!")
                    if (celebratedMatch.sharedInterests.isNotEmpty()) {
                        Text(
                            "Shared interests: ${celebratedMatch.sharedInterests.joinToString(", ")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = celebratedMatch.id
                        onDismissMatchCelebration()
                        onOpenChat(id)
                    }
                ) {
                    Text("Say Hello")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissMatchCelebration) {
                    Text("Keep Exploring")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoverProfileCard(
    candidate: DiscoverCandidate,
    activeFilterInterests: List<String>,
    onPass: () -> Unit,
    onSpark: () -> Unit,
    onLike: () -> Unit,
    onReportUser: () -> Unit
) {
    val profile = candidate.profile
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxSize()
            .testTag("discover_profile_card")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Hero Image Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.1f)
            ) {
                ProfilePortraitImage(
                    photoBase64 = profile.photoBase64,
                    avatarPresetKey = profile.avatarPreset,
                    contentDescription = "${profile.displayName}'s Space Coast portrait",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    SpaceIndigo.copy(alpha = 0.86f)
                                )
                            )
                        )
                )

                // Top Badges + Safety Menu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (candidate.likedMe) {
                        Surface(
                            color = RocketGold,
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SpaceIndigo, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "Likes You",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SpaceIndigo,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    Box {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.38f)
                        ) {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "Profile safety options",
                                    tint = Color.White
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Block or Report") },
                                onClick = {
                                    menuExpanded = false
                                    onReportUser()
                                }
                            )
                        }
                    }
                }

                // Name, Age, Brevard City overlay
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${profile.displayName}, ${profile.age}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                    if (profile.occupation.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WorkOutline,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = profile.occupation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // Details + Interests + Action Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.9f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (profile.bio.isNotBlank()) {
                    Text(
                        text = profile.bio,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                val interests = profile.allInterests()
                if (interests.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        interests.forEach { tag ->
                            val isMatchedFilter = activeFilterInterests.any { it.equals(tag, ignoreCase = true) }
                            val isShared = candidate.sharedInterests.any { it.equals(tag, ignoreCase = true) }
                            val bgColor = when {
                                isMatchedFilter -> SunsetCoral.copy(alpha = 0.16f)
                                isShared -> AtlanticTeal.copy(alpha = 0.15f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val textColor = when {
                                isMatchedFilter -> SunsetCoral
                                isShared -> AtlanticTeal
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = bgColor
                            ) {
                                Text(
                                    text = if (isShared) "★ $tag" else tag,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = textColor,
                                    fontWeight = if (isMatchedFilter || isShared) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Tactile Pass / Spark / Like Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(58.dp)
                ) {
                    IconButton(
                        onClick = onPass,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("pass_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Pass on ${profile.displayName}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = RocketGold,
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(54.dp)
                ) {
                    IconButton(
                        onClick = onSpark,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("spark_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Send Space Coast Spark to ${profile.displayName}",
                            tint = SpaceIndigo,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = SunsetCoral,
                    shadowElevation = 5.dp,
                    modifier = Modifier.size(64.dp)
                ) {
                    IconButton(
                        onClick = onLike,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("like_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Like ${profile.displayName}",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDiscoverState(
    hasActiveFilters: Boolean,
    passedCount: Int,
    onClearFilters: () -> Unit,
    onResetPasses: () -> Unit,
    onEditMyInterests: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("empty_discover_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Explore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = stringResource(R.string.empty_deck_title),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(R.string.empty_deck_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(4.dp))

            if (hasActiveFilters) {
                Button(
                    onClick = onClearFilters,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("empty_reset_filters_button")
                ) {
                    Text("Clear Interest & City Filters")
                }
            }
            if (passedCount > 0) {
                FilledTonalButton(
                    onClick = onResetPasses,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Review $passedCount Passed Profiles")
                }
            }
            OutlinedButton(
                onClick = onEditMyInterests,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Update My Brevard Profile & Hobbies")
            }
        }
    }
}

@Composable
fun ReportBlockDialog(
    targetName: String,
    onDismiss: () -> Unit,
    onConfirm: (reason: String, details: String, submitReport: Boolean) -> Unit
) {
    var selectedReason by remember { mutableStateOf(BrevardConstants.REPORT_REASONS.first()) }
    var details by remember { mutableStateOf("") }
    var submitReport by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Block or Report $targetName") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "$targetName will be removed from your deck and matches immediately.",
                    style = MaterialTheme.typography.bodyMedium
                )
                BrevardConstants.REPORT_REASONS.forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = reason }
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason }
                        )
                        Text(reason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { if (it.length <= 300) details = it },
                    label = { Text("Optional context") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedReason, details, submitReport) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Block & Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
