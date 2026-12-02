package com.example.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object BrevardConstants {
    val BREVARD_CITIES = listOf(
        "Cocoa Beach",
        "Melbourne",
        "Titusville",
        "Palm Bay",
        "Cape Canaveral",
        "Viera",
        "Merritt Island",
        "Satellite Beach",
        "Indialantic",
        "Eau Gallie",
        "Rockledge",
        "Melbourne Beach",
        "Cocoa",
        "West Melbourne"
    )

    val PREDEFINED_INTERESTS = listOf(
        "Beaches",
        "Space Coast activities",
        "Surfing",
        "Live Music",
        "Rocket Launches",
        "Kayaking & Paddleboarding",
        "Stargazing",
        "Craft Coffee",
        "Fishing & Boating",
        "Hiking & Trails",
        "Foodie & Local Eats",
        "Art & EGAD Murals",
        "Sunrise Yoga",
        "Fitness & Running",
        "Photography",
        "Board Games & Trivia"
    )

    val LOOKING_FOR_OPTIONS = listOf(
        "Long-term",
        "Casual Dating",
        "New Friends & Dates",
        "Activity Partner"
    )

    val REPORT_REASONS = listOf(
        "Spam or promotional profile",
        "Harassment or disrespectful messages",
        "Inappropriate profile content",
        "Fake or impersonating profile",
        "Under 18 / safety concern"
    )
}

enum class AvatarPreset(
    val key: String,
    val label: String,
    @DrawableRes val drawableRes: Int
) {
    COCOA_SURF("cocoa_surf", "Cocoa Surf", R.drawable.img_cocoa_surf),
    BREVARD_LAGOON("brevard_lagoon", "Lagoon Glow", R.drawable.img_brevard_lagoon),
    EAU_GALLIE("eau_gallie", "EGAD Patio", R.drawable.img_eau_gallie_arts),
    SPACE_COAST("space_coast", "Launch Horizon", R.drawable.img_space_coast_hero);

    companion object {
        fun fromKey(key: String?): AvatarPreset =
            entries.firstOrNull { it.key == key } ?: COCOA_SURF
    }
}

@Keep
@IgnoreExtraProperties
data class DatingProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val age: Long = 24L,
    val city: String = "Cocoa Beach",
    val bio: String = "",
    val occupation: String = "",
    val lookingFor: String = "Long-term",
    val interests: List<String> = emptyList(),
    val customInterests: List<String> = emptyList(),
    val avatarPreset: String = AvatarPreset.COCOA_SURF.key,
    val photoBase64: String? = null,
    val discoveryActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun allInterests(): List<String> =
        (interests + customInterests).map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val selectedFilterInterests: List<String> = emptyList(),
    val customInterests: List<String> = emptyList(),
    val selectedCities: List<String> = emptyList(),
    val filterMatchAll: Boolean = false,
    val minAge: Long = 18L,
    val maxAge: Long = 65L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SwipeRecord(
    @DocumentId val id: String = "",
    val targetId: String = "",
    val decision: String = "PASS",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LikeSignal(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val type: String = "LIKE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DatingMatch(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val uidA: String = "",
    val uidB: String = "",
    val userAName: String = "",
    val userBName: String = "",
    val userACity: String = "",
    val userBCity: String = "",
    val userAAvatar: String = AvatarPreset.COCOA_SURF.key,
    val userBAvatar: String = AvatarPreset.EAU_GALLIE.key,
    val sharedInterests: List<String> = emptyList(),
    val lastMessage: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun partnerName(myUid: String): String = if (uidA == myUid) userBName else userAName
    fun partnerCity(myUid: String): String = if (uidA == myUid) userBCity else userACity
    fun partnerAvatar(myUid: String): String = if (uidA == myUid) userBAvatar else userAAvatar
    fun partnerUid(myUid: String): String = if (uidA == myUid) uidB else uidA
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class BrevardDateIdea(
    val title: String,
    val spot: String,
    val city: String,
    val vibe: String,
    val estimatedCost: String
)

data class DiscoverCandidate(
    val profile: DatingProfile,
    val sharedInterests: List<String>,
    val likedMe: Boolean
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}
