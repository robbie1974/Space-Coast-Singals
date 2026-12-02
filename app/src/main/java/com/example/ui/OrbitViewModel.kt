package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OrbitRepository
import com.example.data.SpaceCoastAiRepository
import com.example.model.AiTaskState
import com.example.model.BrevardDateIdea
import com.example.model.ChatMessage
import com.example.model.DatingMatch
import com.example.model.DatingProfile
import com.example.model.DiscoverCandidate
import com.example.model.LikeSignal
import com.example.model.SwipeRecord
import com.example.model.UiState
import com.example.model.UserPreferences
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OrbitDashboardData(
    val myProfile: DatingProfile?,
    val preferences: UserPreferences,
    val preferencesExistInDb: Boolean,
    val discoverDeck: List<DiscoverCandidate>,
    val totalDiscoverableCount: Int,
    val passedProfilesCount: Int,
    val passedTargetIds: List<String>,
    val incomingAdmirers: List<DatingProfile>,
    val matches: List<DatingMatch>,
    val incomingLikeUids: Set<String>
)

@OptIn(ExperimentalCoroutinesApi::class)
class OrbitViewModel(
    private val repository: OrbitRepository,
    private val aiRepository: SpaceCoastAiRepository,
    val currentUserId: String
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _celebratedMatch = MutableStateFlow<DatingMatch?>(null)
    val celebratedMatch: StateFlow<DatingMatch?> = _celebratedMatch.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _icebreakersState = MutableStateFlow<AiTaskState<List<String>>>(AiTaskState.Idle)
    val icebreakersState: StateFlow<AiTaskState<List<String>>> = _icebreakersState.asStateFlow()

    private val _dateIdeasState = MutableStateFlow<AiTaskState<List<BrevardDateIdea>>>(AiTaskState.Idle)
    val dateIdeasState: StateFlow<AiTaskState<List<BrevardDateIdea>>> = _dateIdeasState.asStateFlow()

    private val _bioPolishState = MutableStateFlow<AiTaskState<Pair<String, List<String>>>>(AiTaskState.Idle)
    val bioPolishState: StateFlow<AiTaskState<Pair<String, List<String>>>> = _bioPolishState.asStateFlow()

    private val _activeMatchId = MutableStateFlow<String?>(null)

    private data class CoreStreams(
        val myProfile: DatingProfile?,
        val allProfiles: List<DatingProfile>,
        val rawPrefs: UserPreferences?,
        val swipes: List<SwipeRecord>,
        val blockedIds: Set<String>
    )

    private val coreStreamsFlow: Flow<CoreStreams> = combine(
        repository.observeOwnProfile(currentUserId),
        repository.observeDiscoverableProfiles(currentUserId),
        repository.observeUserPreferences(currentUserId),
        repository.observeSwipes(currentUserId),
        repository.observeBlockedIds(currentUserId)
    ) { myProfile, allProfiles, rawPrefs, swipes, blockedIds ->
        CoreStreams(myProfile, allProfiles, rawPrefs, swipes, blockedIds)
    }

    val dashboardState: StateFlow<UiState<OrbitDashboardData>> = combine(
        coreStreamsFlow,
        repository.observeIncomingLikes(currentUserId),
        repository.observeMatches(currentUserId)
    ) { core, incomingLikes, matches ->
        val prefs = core.rawPrefs ?: UserPreferences(userId = currentUserId)
        val swipedIds = core.swipes.map { it.targetId }.toSet()
        val passTargetIds = core.swipes.filter { it.decision == "PASS" }.map { it.targetId }
        val matchedPartnerIds = matches.map { it.partnerUid(currentUserId) }.toSet()
        val incomingLikeUids = incomingLikes.map { it.fromUid }.toSet()

        val myInterests = core.myProfile?.allInterests().orEmpty()
        val activeFilterInterests = prefs.selectedFilterInterests.map { it.trim() }.filter { it.isNotEmpty() }
        val activeCities = prefs.selectedCities.map { it.trim() }.filter { it.isNotEmpty() }

        val eligibleOthers = core.allProfiles.filter { candidate ->
            candidate.userId != currentUserId &&
                candidate.userId !in core.blockedIds &&
                candidate.userId !in matchedPartnerIds
        }

        val unswiped = eligibleOthers.filter { it.userId !in swipedIds }

        val filtered = unswiped.filter { candidate ->
            val ageOk = candidate.age in prefs.minAge..prefs.maxAge
            val cityOk = activeCities.isEmpty() || activeCities.any { it.equals(candidate.city, ignoreCase = true) }
            val candidateInterests = candidate.allInterests()
            val interestOk = if (activeFilterInterests.isEmpty()) {
                true
            } else if (prefs.filterMatchAll) {
                activeFilterInterests.all { filterTag ->
                    candidateInterests.any { it.equals(filterTag, ignoreCase = true) }
                }
            } else {
                activeFilterInterests.any { filterTag ->
                    candidateInterests.any { it.equals(filterTag, ignoreCase = true) }
                }
            }
            ageOk && cityOk && interestOk
        }.map { candidate ->
            val shared = candidate.allInterests().filter { tag ->
                myInterests.any { it.equals(tag, ignoreCase = true) }
            }
            DiscoverCandidate(
                profile = candidate,
                sharedInterests = shared,
                likedMe = candidate.userId in incomingLikeUids
            )
        }.sortedWith(
            compareByDescending<DiscoverCandidate> { it.likedMe }
                .thenByDescending { it.sharedInterests.size }
        )

        val admirers = eligibleOthers.filter { candidate ->
            candidate.userId in incomingLikeUids && candidate.userId !in matchedPartnerIds
        }

        UiState.Success(
            OrbitDashboardData(
                myProfile = core.myProfile,
                preferences = prefs,
                preferencesExistInDb = core.rawPrefs != null,
                discoverDeck = filtered,
                totalDiscoverableCount = unswiped.size,
                passedProfilesCount = passTargetIds.size,
                passedTargetIds = passTargetIds,
                incomingAdmirers = admirers,
                matches = matches,
                incomingLikeUids = incomingLikeUids
            )
        ) as UiState<OrbitDashboardData>
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing Orbit dashboard", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load Space Coast data."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> = _activeMatchId
        .flatMapLatest { matchId ->
            if (matchId.isNullOrBlank()) {
                flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(matchId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing chat messages", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load messages."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun setActiveMatchId(matchId: String?) {
        if (_activeMatchId.value != matchId) {
            _activeMatchId.value = matchId
            _icebreakersState.value = AiTaskState.Idle
            _dateIdeasState.value = AiTaskState.Idle
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun dismissCelebratedMatch() {
        _celebratedMatch.value = null
    }

    fun saveProfile(profile: DatingProfile, existsAlready: Boolean, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProfile(profile.copy(userId = currentUserId), existsAlready)
            _isSaving.value = false
            result.onSuccess {
                _statusMessage.value = "Space Coast profile saved!"
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not save profile."
            }
        }
    }

    fun updateDiscoveryActive(active: Boolean) {
        val successData = (dashboardState.value as? UiState.Success)?.data ?: return
        val profile = successData.myProfile ?: return
        saveProfile(profile.copy(discoveryActive = active), existsAlready = true)
    }

    fun savePreferences(updated: UserPreferences) {
        val successData = (dashboardState.value as? UiState.Success)?.data
        val existsInDb = successData?.preferencesExistInDb ?: false
        viewModelScope.launch {
            val result = repository.savePreferences(updated.copy(userId = currentUserId), existsInDb)
            result.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not update filters."
            }
        }
    }

    fun toggleFilterInterest(interest: String) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val prefs = data.preferences
        val existing = prefs.selectedFilterInterests
        val updatedList = if (existing.any { it.equals(interest, ignoreCase = true) }) {
            existing.filterNot { it.equals(interest, ignoreCase = true) }
        } else {
            (existing + interest).take(25)
        }
        savePreferences(prefs.copy(selectedFilterInterests = updatedList))
    }

    fun addCustomFilterInterest(rawInput: String) {
        val cleaned = rawInput.trim().take(32)
        if (cleaned.length < 2) {
            _statusMessage.value = "Enter at least 2 characters for a custom interest."
            return
        }
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val prefs = data.preferences
        val updatedCustom = (prefs.customInterests + cleaned).distinctBy { it.lowercase() }.take(20)
        val updatedSelected = (prefs.selectedFilterInterests + cleaned).distinctBy { it.lowercase() }.take(25)
        savePreferences(
            prefs.copy(
                customInterests = updatedCustom,
                selectedFilterInterests = updatedSelected
            )
        )
    }

    fun removeCustomFilterInterest(interest: String) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val prefs = data.preferences
        savePreferences(
            prefs.copy(
                customInterests = prefs.customInterests.filterNot { it.equals(interest, ignoreCase = true) },
                selectedFilterInterests = prefs.selectedFilterInterests.filterNot { it.equals(interest, ignoreCase = true) }
            )
        )
    }

    fun toggleCityFilter(city: String) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val prefs = data.preferences
        val updated = if (prefs.selectedCities.any { it.equals(city, ignoreCase = true) }) {
            prefs.selectedCities.filterNot { it.equals(city, ignoreCase = true) }
        } else {
            (prefs.selectedCities + city).take(15)
        }
        savePreferences(prefs.copy(selectedCities = updated))
    }

    fun setFilterMatchAll(matchAll: Boolean) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        savePreferences(data.preferences.copy(filterMatchAll = matchAll))
    }

    fun setAgeRange(minAge: Long, maxAge: Long) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        savePreferences(data.preferences.copy(minAge = minAge, maxAge = maxAge))
    }

    fun clearAllFilters() {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        savePreferences(
            data.preferences.copy(
                selectedFilterInterests = emptyList(),
                selectedCities = emptyList(),
                filterMatchAll = false,
                minAge = 18L,
                maxAge = 65L
            )
        )
    }

    fun swipeProfile(targetProfile: DatingProfile, decision: String) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val myProfile = data.myProfile ?: return
        viewModelScope.launch {
            val result = repository.recordSwipeAndMaybeMatch(
                myProfile = myProfile,
                targetProfile = targetProfile,
                decision = decision,
                incomingLikeUids = data.incomingLikeUids
            )
            result.onSuccess { match ->
                if (match != null) {
                    _celebratedMatch.value = match
                }
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Swipe failed."
            }
        }
    }

    fun resetPasses() {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        if (data.passedTargetIds.isEmpty()) return
        viewModelScope.launch {
            val result = repository.clearPassSwipes(data.passedTargetIds)
            result.onSuccess {
                _statusMessage.value = "Passed profiles are back in your Space Coast deck."
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to reset passed profiles."
            }
        }
    }

    fun sendMessage(match: DatingMatch, text: String, onSent: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.sendMessage(match, text)
            result.onSuccess {
                onSent()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not send message."
            }
        }
    }

    fun unmatch(matchId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.unmatch(matchId).onSuccess {
                _statusMessage.value = "Unmatched."
                onComplete()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to unmatch."
            }
        }
    }

    fun blockAndReport(
        targetUid: String,
        matchId: String?,
        reason: String,
        details: String,
        submitReport: Boolean,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.blockAndMaybeReport(targetUid, matchId, reason, details, submitReport)
                .onSuccess {
                    _statusMessage.value = if (submitReport) "User blocked and report submitted." else "User blocked."
                    onComplete()
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Action failed."
                }
        }
    }

    fun requestIcebreakers(match: DatingMatch) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val myProfile = data.myProfile ?: return
        viewModelScope.launch {
            _icebreakersState.value = AiTaskState.Loading
            val res = aiRepository.generateIcebreakers(
                myName = myProfile.displayName,
                myCity = myProfile.city,
                partnerName = match.partnerName(currentUserId),
                partnerCity = match.partnerCity(currentUserId),
                sharedInterests = match.sharedInterests
            )
            res.onSuccess { starters ->
                _icebreakersState.value = AiTaskState.Success(starters)
            }.onFailure { err ->
                _icebreakersState.value = AiTaskState.Error(
                    err.localizedMessage ?: "Gemini could not generate icebreakers."
                )
            }
        }
    }

    fun requestDateIdeas(match: DatingMatch) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val myProfile = data.myProfile ?: return
        viewModelScope.launch {
            _dateIdeasState.value = AiTaskState.Loading
            val res = aiRepository.generateBrevardDateIdeas(
                myCity = myProfile.city,
                partnerCity = match.partnerCity(currentUserId),
                sharedInterests = match.sharedInterests
            )
            res.onSuccess { ideas ->
                _dateIdeasState.value = AiTaskState.Success(ideas)
            }.onFailure { err ->
                _dateIdeasState.value = AiTaskState.Error(
                    err.localizedMessage ?: "Gemini could not generate Brevard date ideas."
                )
            }
        }
    }

    fun polishBioWithGemini(
        displayName: String,
        city: String,
        interests: List<String>,
        draftBio: String
    ) {
        viewModelScope.launch {
            _bioPolishState.value = AiTaskState.Loading
            val res = aiRepository.polishBioAndSuggestInterests(displayName, city, interests, draftBio)
            res.onSuccess { pair ->
                _bioPolishState.value = AiTaskState.Success(pair)
            }.onFailure { err ->
                _bioPolishState.value = AiTaskState.Error(
                    err.localizedMessage ?: "Gemini could not polish your bio."
                )
            }
        }
    }

    fun resetBioPolishState() {
        _bioPolishState.value = AiTaskState.Idle
    }

    fun deleteAccount(onComplete: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteAccountAndData()
            _isSaving.value = false
            result.onSuccess {
                onComplete()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage
                    ?: "Please sign out and sign back in before deleting your account."
            }
        }
    }

    private companion object {
        const val TAG = "OrbitVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
