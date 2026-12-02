package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiTaskState
import com.example.model.AvatarPreset
import com.example.model.BrevardConstants
import com.example.model.DatingProfile

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileEditorForm(
    initialProfile: DatingProfile?,
    defaultDisplayName: String,
    isSaving: Boolean,
    bioPolishState: AiTaskState<Pair<String, List<String>>>,
    onPolishBioRequested: (name: String, city: String, interests: List<String>, draftBio: String) -> Unit,
    onResetBioPolish: () -> Unit,
    onSave: (DatingProfile) -> Unit,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var displayName by remember(initialProfile) {
        mutableStateOf(initialProfile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName)
    }
    var ageText by remember(initialProfile) {
        mutableStateOf((initialProfile?.age ?: 26L).toString())
    }
    var selectedCity by remember(initialProfile) {
        mutableStateOf(initialProfile?.city?.ifBlank { "Cocoa Beach" } ?: "Cocoa Beach")
    }
    var occupation by remember(initialProfile) {
        mutableStateOf(initialProfile?.occupation ?: "")
    }
    var lookingFor by remember(initialProfile) {
        mutableStateOf(initialProfile?.lookingFor?.ifBlank { "Long-term" } ?: "Long-term")
    }
    var bio by remember(initialProfile) {
        mutableStateOf(initialProfile?.bio ?: "")
    }
    var selectedAvatarPreset by remember(initialProfile) {
        mutableStateOf(initialProfile?.avatarPreset ?: AvatarPreset.COCOA_SURF.key)
    }
    var photoBase64 by remember(initialProfile) {
        mutableStateOf(initialProfile?.photoBase64)
    }

    val selectedInterests = remember(initialProfile) {
        mutableStateListOf<String>().apply {
            addAll(initialProfile?.interests ?: listOf("Beaches", "Space Coast activities"))
        }
    }
    val customInterests = remember(initialProfile) {
        mutableStateListOf<String>().apply {
            addAll(initialProfile?.customInterests ?: emptyList())
        }
    }
    var newCustomInterest by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = encodeUriToCompressedBase64(context, uri)
            if (encoded != null) {
                photoBase64 = encoded
            } else {
                validationError = "Could not process selected photo."
            }
        }
    }

    LaunchedEffect(bioPolishState) {
        if (bioPolishState is AiTaskState.Success) {
            bio = bioPolishState.data.first
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = if (initialProfile == null) "Join Orbit 321" else "Edit Space Coast Profile",
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = "Connect with verified 18+ locals across Brevard County through shared beaches, hobbies, and Space Coast vibes.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Photo Picker & Illustrated Coastal Avatar Presets
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ProfilePortraitImage(
                photoBase64 = photoBase64,
                avatarPresetKey = selectedAvatarPreset,
                contentDescription = "Your profile portrait",
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("pick_photo_button")
                ) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (photoBase64 == null) "Upload Photo" else "Change Photo")
                }
                if (photoBase64 != null) {
                    TextButton(onClick = { photoBase64 = null }) {
                        Text("Use Space Coast illustration instead")
                    }
                }
            }
        }

        Text(
            text = "Or pick a Space Coast vibe backdrop",
            style = MaterialTheme.typography.labelLarge
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AvatarPreset.entries.forEach { preset ->
                val isSelected = selectedAvatarPreset == preset.key && photoBase64 == null
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        selectedAvatarPreset = preset.key
                        photoBase64 = null
                    },
                    label = { Text(preset.label) },
                    leadingIcon = if (isSelected) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else null
                )
            }
        }

        // Name & Age
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 40) displayName = it },
                label = { Text("First / Display Name") },
                singleLine = true,
                modifier = Modifier
                    .weight(1.6f)
                    .testTag("profile_name_input")
            )
            OutlinedTextField(
                value = ageText,
                onValueChange = { input ->
                    if (input.length <= 2 && input.all { it.isDigit() }) ageText = input
                },
                label = { Text("Age (18+)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("profile_age_input")
            )
        }

        OutlinedTextField(
            value = occupation,
            onValueChange = { if (it.length <= 80) occupation = it },
            label = { Text("Work or Passion (optional)") },
            placeholder = { Text("e.g. Aerospace Engineer, Surf Instructor") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_occupation_input")
        )

        // Brevard County City Selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Brevard County City", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BrevardConstants.BREVARD_CITIES.forEach { city ->
                    FilterChip(
                        selected = selectedCity == city,
                        onClick = { selectedCity = city },
                        label = { Text(city) }
                    )
                }
            }
        }

        // Looking for
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Looking For", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BrevardConstants.LOOKING_FOR_OPTIONS.forEach { option ->
                    FilterChip(
                        selected = lookingFor == option,
                        onClick = { lookingFor = option },
                        label = { Text(option) }
                    )
                }
            }
        }

        // Predefined Interests
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Your Interests & Hobbies", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BrevardConstants.PREDEFINED_INTERESTS.forEach { interest ->
                    val active = selectedInterests.contains(interest)
                    FilterChip(
                        selected = active,
                        onClick = {
                            if (active) selectedInterests.remove(interest)
                            else if (selectedInterests.size < 20) selectedInterests.add(interest)
                        },
                        label = { Text(interest) },
                        leadingIcon = if (active) {
                            { Icon(Icons.Filled.Check, contentDescription = null) }
                        } else null
                    )
                }
            }
        }

        // Custom Interests Input
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Custom Interests", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newCustomInterest,
                    onValueChange = { if (it.length <= 32) newCustomInterest = it },
                    placeholder = { Text("Add custom hobby (e.g. Turtle Watching)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_custom_interest_input")
                )
                Button(
                    onClick = {
                        val cleaned = newCustomInterest.trim()
                        if (cleaned.length >= 2 && customInterests.none { it.equals(cleaned, ignoreCase = true) }) {
                            if (customInterests.size < 15) {
                                customInterests.add(cleaned)
                                newCustomInterest = ""
                            }
                        }
                    },
                    enabled = newCustomInterest.trim().length >= 2,
                    modifier = Modifier.testTag("profile_add_custom_interest_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add custom interest")
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }

            if (customInterests.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    customInterests.forEach { tag ->
                        InputChip(
                            selected = true,
                            onClick = { customInterests.remove(tag) },
                            label = { Text(tag) },
                            trailingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = "Remove $tag")
                            }
                        )
                    }
                }
            }
        }

        // Bio + Gemini Bio Polish
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Bio", style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = {
                        onPolishBioRequested(
                            displayName.ifBlank { "Space Coast Local" },
                            selectedCity,
                            (selectedInterests + customInterests).distinct(),
                            bio
                        )
                    },
                    enabled = bioPolishState !is AiTaskState.Loading,
                    modifier = Modifier.testTag("ai_polish_bio_button")
                ) {
                    if (bioPolishState is AiTaskState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Polishing…")
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.ai_bio_polish_label))
                    }
                }
            }

            OutlinedTextField(
                value = bio,
                onValueChange = { if (it.length <= 400) bio = it },
                placeholder = { Text("Share your favorite Brevard spot, weekend hobby, or launch viewing ritual...") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_bio_input")
            )

            when (bioPolishState) {
                is AiTaskState.Success -> {
                    val suggestions = bioPolishState.data.second
                    if (suggestions.isNotEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Gemini suggested custom hobbies (tap to add):",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    suggestions.forEach { tag ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.clickable {
                                                if (customInterests.none { it.equals(tag, ignoreCase = true) } && customInterests.size < 15) {
                                                    customInterests.add(tag)
                                                }
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Text(tag, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                is AiTaskState.Error -> {
                    Text(
                        text = bioPolishState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                else -> Unit
            }
        }

        if (validationError != null) {
            Text(
                text = validationError!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (onCancel != null) {
                OutlinedButton(
                    onClick = {
                        onResetBioPolish()
                        onCancel()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
            }
            Button(
                onClick = {
                    val trimmedName = displayName.trim()
                    val parsedAge = ageText.toLongOrNull() ?: 0L
                    when {
                        trimmedName.length < 2 -> validationError = "Please enter a name (at least 2 characters)."
                        parsedAge !in 18..99 -> validationError = "You must be 18 or older to join Orbit 321."
                        else -> {
                            validationError = null
                            onResetBioPolish()
                            onSave(
                                DatingProfile(
                                    id = initialProfile?.id ?: "",
                                    userId = initialProfile?.userId ?: "",
                                    displayName = trimmedName,
                                    age = parsedAge,
                                    city = selectedCity,
                                    bio = bio.trim(),
                                    occupation = occupation.trim(),
                                    lookingFor = lookingFor,
                                    interests = selectedInterests.toList(),
                                    customInterests = customInterests.toList(),
                                    avatarPreset = selectedAvatarPreset,
                                    photoBase64 = photoBase64,
                                    discoveryActive = initialProfile?.discoveryActive ?: true,
                                    createdAt = initialProfile?.createdAt
                                )
                            )
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .weight(1f)
                    .testTag("save_profile_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(if (initialProfile == null) "Launch My Profile" else "Save Changes")
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
