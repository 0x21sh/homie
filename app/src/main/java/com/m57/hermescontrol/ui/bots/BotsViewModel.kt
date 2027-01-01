package com.m57.hermescontrol.ui.bots

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.BotAvatarDiskCache
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.BOT_ICON_META_KEY
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.BotRosterMeta
import com.m57.hermescontrol.data.model.CreateProfileRequest
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.data.model.ModelRoute
import com.m57.hermescontrol.data.model.PinnedModel
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.UpdateProfileModelRequest
import com.m57.hermescontrol.data.model.iconMetadataWithoutPreference
import com.m57.hermescontrol.data.model.prefersIcon
import com.m57.hermescontrol.data.model.profileReasoningChoices
import com.m57.hermescontrol.data.model.profileReasoningFor
import com.m57.hermescontrol.data.model.storedIcon
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiCall
import com.m57.hermescontrol.data.remote.safeApiRead
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesHostedRoomsSource
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.HostedCapabilities
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.data.ws.HostedRoomsSource
import com.m57.hermescontrol.data.ws.ProfileAvatarAssets
import com.m57.hermescontrol.data.ws.WsEvent
import com.m57.hermescontrol.data.ws.contract.HermesRpcCaller
import com.m57.hermescontrol.data.ws.contract.ProfilesConfigureParams
import com.m57.hermescontrol.data.ws.contract.ProfilesGetAssetParams
import com.m57.hermescontrol.data.ws.contract.ProfilesSetAssetParams
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.data.ws.contract.TypedRpcCaller
import com.m57.hermescontrol.data.ws.toJsonElement
import com.m57.hermescontrol.ui.bots.group.HermesRemoteBotSource
import com.m57.hermescontrol.ui.bots.group.PeerJoinFailure
import com.m57.hermescontrol.ui.bots.group.PeerJoinNotice
import com.m57.hermescontrol.ui.bots.group.RemoteBot
import com.m57.hermescontrol.ui.bots.group.RemoteBotSource
import com.m57.hermescontrol.ui.bots.group.RemoteBotsCheck
import com.m57.hermescontrol.ui.bots.group.canonicalLocalHostedMember
import com.m57.hermescontrol.ui.bots.group.checkRemoteBots
import com.m57.hermescontrol.ui.bots.group.peerRosterMembers
import com.m57.hermescontrol.ui.bots.group.seatRemoteBots
import com.m57.hermescontrol.ui.common.ToastHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.util.UUID

enum class BotsTab {
    BOTS,
    GROUPS,
}

/** Marker returned by a photo lookup that failed (as opposed to "this bot has no photo"); compared by identity. */
private val AVATAR_FETCH_FAILED: String = String(charArrayOf('!'))

/** Drops the in-memory bot photo cache; tests share one process and must not see each other's bots. */
internal fun clearBotAvatarMemoryCache() = AvatarUrlCache.clear()

/**
 * Bot photos fetched over the gateway, kept for the process so the home screen shows them at once
 * when it is entered again. The view model is rebuilt per screen visit and would otherwise show the
 * stock logo until every photo has been downloaded again. Valid for one connection and install.
 */
private object AvatarUrlCache {
    private var owner: DataScope? = null
    private var installId: String? = null
    private var urls: Map<String, String> = emptyMap()
    private var resolved: Set<String> = emptySet()
    private var profiles: List<ProfileInfo> = emptyList()

    @Synchronized
    fun clear() {
        owner = null
        installId = null
        urls = emptyMap()
        resolved = emptySet()
        profiles = emptyList()
    }

    /** After a process restart memory is empty; fall back to the disk copy for this connection. */
    private fun hydrate(connection: DataScope?) {
        if (connection == null || connection == owner) return
        val stored = BotAvatarDiskCache.load(connection.persistentKey()) ?: return
        owner = connection
        installId = stored.installId
        urls = stored.urls
        resolved = stored.resolved
        profiles = stored.profiles
    }

    @Synchronized
    fun profiles(connection: DataScope?): List<ProfileInfo> {
        hydrate(connection)
        return if (connection != null && connection == owner) profiles else emptyList()
    }

    @Synchronized
    fun resolved(
        connection: DataScope?,
        install: String?,
    ): Set<String> {
        hydrate(connection)
        return if (get(connection, install).isNotEmpty() || connection == owner) resolved else emptySet()
    }

    @Synchronized
    fun get(
        connection: DataScope?,
        install: String?,
    ): Map<String, String> {
        hydrate(connection)
        return if (connection != null &&
            connection == owner &&
            (install == null || installId == null || install == installId)
        ) {
            urls
        } else {
            emptyMap()
        }
    }

    @Synchronized
    fun put(
        connection: DataScope?,
        install: String?,
        value: Map<String, String>,
        done: Set<String>,
    ) {
        owner = connection
        installId = install
        urls = value
        resolved = done
    }

    /** Writes the current photos to disk; called once a refresh has fetched them all. */
    fun persist(list: List<ProfileInfo>) {
        val snapshot =
            synchronized(this) {
                val connection = owner ?: return
                profiles = list
                BotAvatarDiskCache.Snapshot(connection.persistentKey(), installId, urls, resolved, list)
            }
        BotAvatarDiskCache.save(snapshot)
    }
}

data class BotsUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val profiles: List<ProfileInfo> = emptyList(),
    val activeProfileName: String? = null,
    val searchQuery: String = "",
    val showHidden: Boolean = false,
    val hiddenProfiles: Set<String> = emptySet(),
    val pinnedProfiles: Set<String> = emptySet(),
    val selectedTab: BotsTab = BotsTab.BOTS,
    val hostedCapabilities: HostedCapabilities? = null,
    val hostedRooms: List<HostedRoom> = emptyList(),
    val hostedRoomsLoading: Boolean = false,
    val hostedRoomsError: String? = null,
    val creatingHostedRoom: Boolean = false,
    val disbandingRoomIds: Set<String> = emptySet(),
    val errorMessage: String? = null,
    val toastMessage: String? = null,
    /** Fork (homie): a created group whose Bots of other machines did not all join. */
    val peerJoinFailure: PeerJoinNotice? = null,
    /** Server avatar data URLs, keyed by profile name. Filled from `profiles.get_asset` and bot meta. */
    val avatarDataUrls: Map<String, String> = emptyMap(),
    /** Bots whose photo lookup has finished, so the home screen shows no stock icon while it is pending. */
    val avatarResolved: Set<String> = emptySet(),
    val isSavingBotModel: Boolean = false,
    val modelProviders: List<ModelProvider> = emptyList(),
    val isLoadingModelOptions: Boolean = false,
    val modelPickerPinned: List<PinnedModel> = emptyList(),
    internal val connectionOwner: DataScope? = null,
    internal val iconInstallId: String? = null,
    val iconRosterReady: Boolean = false,
    val creatingBot: Boolean = false,
    val createdBotName: String? = null,
    val createError: String? = null,
    @StringRes val createIconError: Int? = null,
    val savingIcon: Boolean = false,
    @StringRes val editIconError: Int? = null,
) {
    // Lazy + cached per instance: `profiles` is unchanged by most .copy() calls (toggling
    // isLoading, savingIcon, ...), so there is no reason to re-sort/re-map it on every state
    // update. iconByBotName turns iconFor() from an O(n) scan into an O(1) lookup, which
    // otherwise runs once per visible bot row on every recomposition of the bots list.
    internal val iconOwners: Map<BotIcon, ProfileInfo> by lazy { iconOwners(profiles) }
    private val iconByBotName: Map<String, BotIcon> by lazy {
        iconOwners.entries.associate { (icon, profile) -> profile.name to icon }
    }

    private val iconPreferredBy: Set<String> by lazy {
        iconOwners.values.filter { it.prefersIcon }.mapTo(HashSet()) { it.name }
    }

    /**
     * The bot's pack icon, unless an uploaded photo replaces it. The photo wins, except when the
     * user explicitly picked a preset icon afterwards (`prefer_icon`, see [resolvedBotAvatar]).
     */
    internal fun iconFor(name: String): BotIcon? =
        if (avatarDataUrls[name].isNullOrBlank() || name in iconPreferredBy) iconByBotName[name] else null

    /** No picked icon: show the hoodie unless there is a photo, but not while the photo lookup is still running. */
    internal fun usesDefaultLogo(name: String): Boolean = name in avatarResolved && iconFor(name) == null

    val hasHiddenBots: Boolean
        get() = profiles.any { it.isHidden || it.name in hiddenProfiles }

    val activeHostedRooms: List<HostedRoom>
        get() = hostedRooms.filter { it.disbandedAt == null }

    val displayHostedRooms: List<HostedRoom>
        get() {
            val query = searchQuery.trim().lowercase()
            return activeHostedRooms.filter { room ->
                if (query.isBlank()) return@filter true
                room.name.lowercase().contains(query) ||
                    room.members.any { member ->
                        member.displayName?.lowercase()?.contains(query) == true ||
                            member.profile?.lowercase()?.contains(query) == true ||
                            member.handle?.lowercase()?.contains(query) == true
                    }
            }
        }

    val totalGroupsCount: Int
        get() = activeHostedRooms.size

    val canCreateHostedRooms: Boolean
        get() = hostedCapabilities?.supported == true && hostedCapabilities.createSupported

    val canDisbandHostedRooms: Boolean
        get() = hostedCapabilities?.supported == true && hostedCapabilities.disbandSupported

    val activeNowBots: List<ProfileInfo>
        get() {
            val nowSeconds = System.currentTimeMillis() / 1000.0
            return profiles.filter { profile ->
                profile.worker_session != null ||
                    profile.name == activeProfileName ||
                    ((profile.canonical_session?.last_active ?: 0.0) > nowSeconds - 90) ||
                    ((profile.last_session?.last_active ?: 0.0) > nowSeconds - 90)
            }
        }

    val displayProfiles: List<ProfileInfo>
        get() {
            val query = searchQuery.trim().lowercase()
            return profiles
                .filter { profile ->
                    val isHidden = profile.isHidden || profile.name in hiddenProfiles
                    if (!showHidden && isHidden) return@filter false
                    if (query.isBlank()) return@filter true
                    profile.name.lowercase().contains(query) ||
                        profile.effectiveTitle.lowercase().contains(query) ||
                        profile.effectiveDescription.lowercase().contains(query)
                }.sortedWith(
                    compareByDescending<ProfileInfo> { it.name == activeProfileName }
                        .thenByDescending { it.name in pinnedProfiles }
                        .thenByDescending {
                            it.canonical_session?.last_active
                                ?: it.last_session?.last_active
                                ?: 0.0
                        }.thenBy { it.name },
                )
        }
}

class BotsViewModel(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    autoLoad: Boolean = true,
    private val rpcCaller: TypedRpcCaller = HermesRpcCaller,
    private val hostedRoomsSource: HostedRoomsSource = HermesHostedRoomsSource(),
    private val hostedRoomIdFactory: () -> String = { UUID.randomUUID().toString() },
) : ViewModel(),
    ToastHost {
    private val _uiState = MutableStateFlow(BotsUiState())
    val uiState: StateFlow<BotsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var saveMetaJob: Job? = null

    @Volatile
    private var pendingCreate: PendingCreate? = null

    private data class PendingCreate(
        val owner: DataScope?,
        val installId: String?,
        val name: String,
        val metadataSynced: Boolean = false,
    )

    private data class PendingHostedCreate(
        val key: String,
        val roomId: String,
    )

    // Declared before init: the combine collector launched there runs inline on Main.immediate
    // and may touch these fields before later property initializers have executed.
    private var pendingHostedCreate: PendingHostedCreate? = null
    private val disbandCancelIds = mutableMapOf<String, String>()

    init {
        _uiState.update {
            it.copy(
                hiddenProfiles = AuthManager.getHiddenProfiles().toSet(),
                pinnedProfiles = AuthManager.getPinnedProfiles().toSet(),
            )
        }
        if (autoLoad) {
            viewModelScope.launch {
                var hostedOwner: DataScope? = null
                combine(AuthManager.dataScopeFlow, HermesWsClient.connectionStatus) { owner, status ->
                    owner to (status == ConnectionStatus.CONNECTED)
                }.distinctUntilChanged().collect { (owner, _) ->
                    if (owner != hostedOwner) {
                        // Hosted rooms belong to one gateway and profile; never carry them into another scope.
                        hostedOwner = owner
                        _uiState.update {
                            it.copy(hostedCapabilities = null, hostedRooms = emptyList(), hostedRoomsError = null)
                        }
                    }
                    val connection = owner?.connectionOwner()
                    if (connection != _uiState.value.connectionOwner) {
                        pendingCreate = null
                        pendingHostedCreate = null
                        disbandCancelIds.clear()
                        _uiState.update { state ->
                            state.copy(
                                connectionOwner = connection,
                                iconInstallId = null,
                                profiles = AvatarUrlCache.profiles(connection),
                                avatarDataUrls = AvatarUrlCache.get(connection, null),
                                avatarResolved = AvatarUrlCache.resolved(connection, null),
                                activeProfileName = null,
                                iconRosterReady = false,
                                modelProviders = emptyList(),
                                isLoadingModelOptions = false,
                                createdBotName = null,
                                createError = null,
                                createIconError = null,
                                editIconError = null,
                            )
                        }
                    }
                    loadBots()
                }
            }
            viewModelScope.launch {
                BotIconRoster.changes.collect { owner ->
                    if (AuthManager.currentDataScope()?.connectionOwner() == owner) loadBots()
                }
            }
            viewModelScope.launch {
                // The socket can open before the gateway is ready to return assigned icons.
                HermesWsClient.events.filterIsInstance<WsEvent.GatewayReady>().collect {
                    if (!_uiState.value.iconRosterReady && AuthManager.currentDataScope() != null) loadBots()
                }
            }
        }
    }

    @Synchronized
    fun loadBots(isRefresh: Boolean = false) {
        loadJob?.cancel()
        val owner = AuthManager.currentDataScope()
        _uiState.update {
            if (isRefresh) {
                it.copy(isRefreshing = true, errorMessage = null, hostedRoomsLoading = true)
            } else {
                it.copy(isLoading = true, errorMessage = null, hostedRoomsLoading = true)
            }
        }
        loadJob =
            viewModelScope.launch(ioDispatcher) {
                // Hosted group rooms (#2031) load alongside the bot list and show without waiting for it.
                launch { loadHostedRooms(owner) }
                val gateway = owner?.let(::BotIconGateway)
                val loaded =
                    BotIconRoster.lock.withLock {
                        if (AuthManager.currentDataScope() != owner) return@withLock null
                        val roster = gateway?.roster()
                        val rest = if (roster == null) safeApiRead { ApiClient.hermesApi.getProfiles(owner) } else null
                        if (AuthManager.currentDataScope() != owner) return@withLock null

                        val profiles = roster?.profiles ?: (rest as? NetworkResult.Success)?.data?.profiles
                        val connection = owner?.connectionOwner()
                        if (profiles.isNullOrEmpty()) {
                            _uiState.update {
                                val sameConnection = it.connectionOwner == connection
                                it.copy(
                                    isLoading = false,
                                    isRefreshing = false,
                                    profiles =
                                        if (sameConnection &&
                                            rest is NetworkResult.Failure
                                        ) {
                                            it.profiles
                                        } else {
                                            emptyList()
                                        },
                                    avatarDataUrls =
                                        if (sameConnection &&
                                            rest is NetworkResult.Failure
                                        ) {
                                            it.avatarDataUrls
                                        } else {
                                            emptyMap()
                                        },
                                    iconRosterReady = false,
                                    errorMessage = (rest as? NetworkResult.Failure)?.error?.message,
                                )
                            }
                            return@withLock null
                        }
                        // Only the gateway roster carries authoritative icon metadata.
                        val visibleProfiles =
                            if (roster !=
                                null
                            ) {
                                profiles.orEmpty()
                            } else {
                                preserveIconMetadata(profiles.orEmpty(), connection)
                            }
                        _uiState.update {
                            it.copy(
                                connectionOwner = owner?.connectionOwner(),
                                iconInstallId =
                                    if (roster != null) {
                                        roster.install_id
                                    } else if (connection == it.connectionOwner) {
                                        it.iconInstallId
                                    } else {
                                        null
                                    },
                                isLoading = false,
                                isRefreshing = false,
                                avatarDataUrls =
                                    if (connection != it.connectionOwner) {
                                        AvatarUrlCache.get(connection, roster?.install_id)
                                    } else if (roster != null && roster.install_id != it.iconInstallId) {
                                        AvatarUrlCache.get(connection, roster.install_id)
                                    } else {
                                        it.avatarDataUrls
                                    },
                                avatarResolved =
                                    if (connection != it.connectionOwner) {
                                        AvatarUrlCache.resolved(connection, roster?.install_id)
                                    } else if (roster != null && roster.install_id != it.iconInstallId) {
                                        AvatarUrlCache.resolved(connection, roster.install_id)
                                    } else {
                                        it.avatarResolved
                                    },
                                profiles = visibleProfiles,
                                activeProfileName = owner?.activeProfileId ?: it.activeProfileName,
                                hiddenProfiles = AuthManager.getHiddenProfiles().toSet(),
                                errorMessage = null,
                                iconRosterReady = roster != null,
                            )
                        }
                        visibleProfiles
                    }
                if (loaded != null) {
                    launch {
                        loadAvatarUrls(loaded, owner)
                        AvatarUrlCache.persist(loaded)
                    }
                }
            }
    }

    private fun preserveIconMetadata(
        profiles: List<ProfileInfo>,
        connection: DataScope?,
    ): List<ProfileInfo> {
        val previous =
            _uiState.value
                .takeIf { it.connectionOwner == connection }
                ?.profiles
                .orEmpty()
        // A non-authoritative response cannot release a claim or attach it to a possibly reused name.
        return if (previous.any { it.storedIcon != null }) previous else profiles
    }

    private suspend fun loadAvatarUrls(
        profiles: List<ProfileInfo>,
        owner: DataScope?,
    ) = coroutineScope {
        val fetchLimit = Semaphore(4)
        val gateway = owner?.let(::BotIconGateway)
        for (profile in profiles) {
            launch {
                val url =
                    fetchLimit.withPermit {
                        if (AuthManager.currentDataScope() != owner) return@launch
                        fetchAvatarUrl(gateway, profile)
                    }
                _uiState.update { state ->
                    if (AuthManager.currentDataScope() != owner || state.profiles.none { it.name == profile.name }) {
                        state
                    } else {
                        val urls =
                            if (url === AVATAR_FETCH_FAILED) {
                                state.avatarDataUrls
                            } else if (url == null) {
                                state.avatarDataUrls - profile.name
                            } else {
                                state.avatarDataUrls + (profile.name to url)
                            }
                        val done = state.avatarResolved + profile.name
                        AvatarUrlCache.put(state.connectionOwner, state.iconInstallId, urls, done)
                        state.copy(avatarDataUrls = urls, avatarResolved = done)
                    }
                }
            }
        }
    }

    private suspend fun fetchAvatarUrl(
        gateway: BotIconGateway?,
        profile: ProfileInfo,
    ): String? {
        val fallback =
            profile
                .botMeta()
                ?.avatar
                ?.image_url
                ?.takeIf { it.isNotBlank() }
        if (gateway == null || profile.has_avatar != true) return fallback
        return try {
            val result =
                gateway.call(
                    RpcMethods.PROFILES_GET_ASSET,
                    ProfilesGetAssetParams(name = profile.name, asset = "avatar"),
                )
            val data = result.data?.takeIf { result.found && it.isNotBlank() } ?: return fallback
            if (data.startsWith("data:")) data else "data:${result.mime ?: "image/png"};base64,$data"
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // A failed lookup must not erase a photo we already have; the caller keeps it.
            AVATAR_FETCH_FAILED
        }
    }

    private data class HostedRoomsFetchResult(
        val capabilities: HostedCapabilities? = null,
        val rooms: List<HostedRoom>? = null,
        val error: String? = null,
    )

    private fun currentHostedProfile(): String =
        AuthManager.currentDataScope()?.activeProfileId
            ?: _uiState.value.activeProfileName
            ?: "default"

    private suspend fun fetchHostedRoomsState(): HostedRoomsFetchResult =
        try {
            val profile = currentHostedProfile()
            val caps = hostedRoomsSource.capabilities(profile)
            if (!caps.supported) {
                HostedRoomsFetchResult(capabilities = caps, rooms = emptyList(), error = null)
            } else {
                val collected = mutableListOf<HostedRoom>()
                var offset = 0
                var pages = 0
                while (pages < 20) {
                    val page =
                        if (caps.listAllSupported) {
                            hostedRoomsSource.listAll(profile = profile, offset = offset)
                        } else {
                            hostedRoomsSource.list(profile = profile, offset = offset)
                        }
                    collected += page.rooms
                    val next = page.nextOffset
                    if (next == null || next <= offset) break
                    offset = next
                    pages++
                }
                HostedRoomsFetchResult(
                    capabilities = caps,
                    rooms = collected.distinctBy(HostedRoom::roomId).filter { it.disbandedAt == null },
                    error = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            HostedRoomsFetchResult(error = e.message ?: "Hosted room request failed")
        }

    /** Publishes the rooms of [owner]; a result that arrives after a scope change is dropped. */
    private suspend fun loadHostedRooms(owner: DataScope?) {
        val hostedResult = fetchHostedRoomsState()
        if (AuthManager.currentDataScope() != owner) return
        _uiState.update {
            it.copy(
                hostedCapabilities = hostedResult.capabilities ?: it.hostedCapabilities,
                hostedRooms = hostedResult.rooms ?: it.hostedRooms,
                hostedRoomsLoading = false,
                hostedRoomsError = hostedResult.error,
            )
        }
    }

    fun refreshHostedRooms() {
        val owner = AuthManager.currentDataScope()
        _uiState.update { it.copy(hostedRoomsLoading = true, hostedRoomsError = null) }
        viewModelScope.launch(ioDispatcher) { loadHostedRooms(owner) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setSelectedTab(tab: BotsTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    /** Pins or unpins [name] on the home list (local, on-device). */
    fun togglePinned(name: String) {
        AuthManager.togglePinnedProfile(name)
        _uiState.update { it.copy(pinnedProfiles = AuthManager.getPinnedProfiles().toSet()) }
    }

    /** Hides or reveals [name] on the home list (local, on-device). */
    fun toggleHidden(name: String) {
        if (AuthManager.isProfileHidden(name)) AuthManager.unhideProfile(name) else AuthManager.hideProfile(name)
        _uiState.update { it.copy(hiddenProfiles = AuthManager.getHiddenProfiles().toSet()) }
    }

    fun toggleShowHidden() {
        _uiState.update { it.copy(showHidden = !it.showHidden) }
    }

    suspend fun selectBot(bot: ProfileInfo): DataScope? {
        val owner = _uiState.value.connectionOwner ?: return null
        if (AuthManager.currentDataScope()?.connectionOwner() != owner) {
            return null
        }
        val result = ProfileSwitchCoordinator.switchProfile(bot.name, expectedConnection = owner)
        return AuthManager.currentDataScope()?.takeIf {
            result is NetworkResult.Success && it.connectionOwner() == owner && it.activeProfileId == bot.name
        }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    override fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun dismissCreateBot() {
        pendingCreate = null
        _uiState.update { it.copy(createdBotName = null, createError = null, createIconError = null) }
    }

    fun createBot(
        name: String,
        title: String,
        description: String,
        imageUrl: String?,
        selection: BotIcon?,
        onSuccess: () -> Unit,
    ) {
        if (_uiState.value.creatingBot) return
        val owner = AuthManager.currentDataScope()
        val initialState = _uiState.value
        val expectedInstall = initialState.iconInstallId
        _uiState.update { it.copy(creatingBot = true, createError = null, createIconError = null) }
        viewModelScope.launch(ioDispatcher) {
            try {
                val success =
                    BotIconRoster.lock.withLock {
                        if (AuthManager.currentDataScope() != owner ||
                            owner?.connectionOwner() != initialState.connectionOwner ||
                            expectedInstall != _uiState.value.iconInstallId
                        ) {
                            return@withLock failCreateIcon(R.string.bots_icon_roster_unavailable)
                        }
                        val gateway = owner?.let(::BotIconGateway)
                        val roster = gateway?.roster()
                        if (expectedInstall != null && roster != null && roster.install_id != expectedInstall) {
                            return@withLock failCreateIcon(R.string.bots_icon_roster_unavailable)
                        }
                        val pending = pendingCreate
                        val createdName = pending?.name ?: name.lowercase()
                        if (pending != null &&
                            (
                                pending.owner != owner?.connectionOwner() ||
                                    (pending.installId != null && pending.installId != roster?.install_id)
                            )
                        ) {
                            return@withLock failCreateIcon(R.string.bots_icon_roster_unavailable)
                        }
                        if (selection != null && roster == null) {
                            return@withLock failCreateIcon(R.string.bots_icon_roster_unavailable)
                        }
                        val occupiedBy = iconOwners(roster?.profiles.orEmpty())[selection]?.name
                        if (occupiedBy != null && (pending == null || occupiedBy != createdName)) {
                            return@withLock failCreateIcon(R.string.bots_icon_taken)
                        }

                        if (pending == null) {
                            val api = ApiClient.hermesApi
                            if (AuthManager.currentDataScope() != owner) {
                                return@withLock failCreateIcon(R.string.bots_icon_roster_unavailable)
                            }
                            val request =
                                CreateProfileRequest(
                                    name = name,
                                    description = description.ifBlank { null },
                                    clone_from_default = false,
                                )
                            val result = safeApiCall { api.createProfile(request, owner) }
                            if (result is NetworkResult.Failure) {
                                _uiState.update { it.copy(createError = result.error.message) }
                                return@withLock false
                            }
                            if (AuthManager.currentDataScope()?.connectionOwner() != owner?.connectionOwner()) {
                                return@withLock failCreateIcon(R.string.bots_icon_roster_unavailable)
                            }
                            pendingCreate = PendingCreate(owner?.connectionOwner(), roster?.install_id, createdName)
                            _uiState.update { it.copy(createdBotName = createdName) }
                        }
                        val draft = pendingCreate ?: return@withLock failCreateIcon(R.string.bots_icon_create_retry)
                        if (!draft.metadataSynced) {
                            if (gateway == null) return@withLock failCreateIcon(R.string.bots_icon_create_retry)
                            val cleanImage = imageUrl?.takeIf { it.isNotBlank() }
                            val botMeta =
                                BotRosterMeta(
                                    title = title.ifBlank { null },
                                    description = description.ifBlank { null },
                                    avatar =
                                        BotAvatarMeta(
                                            shape = BotAvatarMeta.SHAPE_CIRCLE,
                                            image_url = cleanImage?.takeUnless { it.startsWith("data:") },
                                        ),
                                )
                            try {
                                wsClientConfigureBot(
                                    createdName,
                                    botMeta,
                                    soul = composeBotSoul(createdName, title, description),
                                    gateway = gateway,
                                    hasAvatarAsset = cleanImage?.startsWith("data:") == true,
                                )
                                syncAvatarAsset(
                                    createdName,
                                    cleanImage,
                                    hadPreviousImage = false,
                                    gateway = gateway,
                                )
                                if (AuthManager.currentDataScope() != owner) {
                                    return@withLock failCreateIcon(R.string.bots_icon_roster_unavailable)
                                }
                                pendingCreate = draft.copy(metadataSynced = true)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                return@withLock failCreateIcon(R.string.bots_icon_create_retry)
                            }
                        }
                        val current = if (pending == null) gateway?.roster() else roster
                        val profiles =
                            current?.profiles ?: return@withLock failCreateIcon(R.string.bots_icon_create_retry)
                        val target =
                            profiles.singleOrNull { it.name == createdName }
                                ?: return@withLock failCreateIcon(R.string.bots_icon_create_retry)
                        val owners = iconOwners(profiles)
                        val ownIcon = owners.entries.firstOrNull { it.value.name == target.name }?.key
                        // Without a pick nothing is stored, so the bot shows the default hoodie.
                        if (selection != null && selection != ownIcon) {
                            if (selection in owners) return@withLock failCreateIcon(R.string.bots_icon_taken)
                            // A photo from the same form stays in front of the icon.
                            if (gateway?.write(target, selection, preferIcon = imageUrl.isNullOrBlank()) == null) {
                                return@withLock failCreateIcon(R.string.bots_icon_create_retry)
                            }
                        }
                        dismissCreateBot()
                        true
                    }
                loadBots()
                if (success) {
                    owner?.let { BotIconRoster.changed(it.connectionOwner()) }
                    withContext(Dispatchers.Main.immediate) { onSuccess() }
                }
            } finally {
                _uiState.update { it.copy(creatingBot = false) }
            }
        }
    }

    private fun failCreateIcon(
        @StringRes message: Int,
    ): Boolean {
        _uiState.update { it.copy(createIconError = message) }
        return false
    }

    fun clearEditIconError() {
        _uiState.update { it.copy(editIconError = null) }
    }

    fun changeBotIcon(
        original: ProfileInfo,
        icon: BotIcon,
        onSuccess: () -> Unit,
    ) {
        if (_uiState.value.savingIcon) return
        val owner = AuthManager.currentDataScope()
        val initialState = _uiState.value
        val expectedInstall = initialState.iconInstallId
        _uiState.update { it.copy(savingIcon = true, editIconError = null) }
        viewModelScope.launch(ioDispatcher) {
            try {
                val error =
                    BotIconRoster.lock.withLock {
                        if (AuthManager.currentDataScope() != owner ||
                            owner?.connectionOwner() != initialState.connectionOwner
                        ) {
                            return@withLock R.string.bots_icon_roster_unavailable
                        }
                        val gateway = owner?.let(::BotIconGateway)
                        val roster = gateway?.roster()
                        if (roster == null || roster.install_id != expectedInstall) {
                            return@withLock R.string.bots_icon_roster_unavailable
                        }
                        val target =
                            findIconEditTarget(original, roster.profiles)
                                ?: return@withLock R.string.bots_icon_stale
                        val occupiedBy = iconOwners(roster.profiles)[icon]?.name
                        when {
                            occupiedBy == target.name && target.prefersIcon -> null
                            occupiedBy != null && occupiedBy != target.name -> R.string.bots_icon_taken
                            gateway.write(target, icon, preferIcon = true) == null -> R.string.bots_icon_save_failed
                            else -> null
                        }
                    }
                _uiState.update { it.copy(editIconError = error) }
                loadBots()
                if (error == null) {
                    owner?.let { BotIconRoster.changed(it.connectionOwner()) }
                    withContext(Dispatchers.Main.immediate) { onSuccess() }
                }
            } finally {
                _uiState.update { it.copy(savingIcon = false) }
            }
        }
    }

    fun updateBotMeta(
        name: String,
        title: String,
        description: String,
        imageUrl: String? = null,
        removeAvatar: Boolean = false,
        onSuccess: () -> Unit,
    ) {
        if (saveMetaJob?.isActive == true) return
        val owner = AuthManager.currentDataScope()
        if (owner == null && rpcCaller === HermesRpcCaller) return
        val gateway = owner?.let(::BotIconGateway)
        saveMetaJob =
            viewModelScope.launch(ioDispatcher) {
                if (AuthManager.currentDataScope() != owner) return@launch
                val bot = _uiState.value.profiles.find { it.name == name }
                val existingMeta = bot?.botMeta() ?: BotRosterMeta()
                val hadPreviousImage = bot?.has_avatar == true || !existingMeta.avatar?.image_url.isNullOrBlank()
                val cleanImage = imageUrl?.takeIf { it.isNotBlank() }
                // Saving without a fresh upload keeps the stored photo (gateway asset
                // and any ui_meta image); only an explicit "back to shape" removes it.
                val existingImageUrl = existingMeta.avatar?.image_url?.takeIf { it.isNotBlank() }
                // A new inline photo goes only to the asset store, not to capped ui_meta.
                val effectiveImage =
                    if (cleanImage != null) {
                        cleanImage.takeUnless { it.startsWith("data:") }
                    } else {
                        existingImageUrl?.takeIf { !removeAvatar }
                    }
                val updatedMeta =
                    existingMeta.copy(
                        title = title.ifBlank { null },
                        description = description.ifBlank { null },
                        avatar =
                            BotAvatarMeta(
                                shape = BotAvatarMeta.SHAPE_CIRCLE,
                                // Not read or edited here; other clients' stored value survives.
                                color = existingMeta.avatar?.color,
                                image_url = effectiveImage,
                            ),
                    )
                try {
                    wsClientConfigureBot(
                        name,
                        updatedMeta,
                        gateway = gateway,
                        hasAvatarAsset =
                            cleanImage?.startsWith("data:") == true || (!removeAvatar && bot?.has_avatar == true),
                        iconMetadata = bot?.takeIf { cleanImage != null }?.iconMetadataWithoutPreference(),
                    )
                    syncAvatarAsset(
                        name = name,
                        imageUrl = cleanImage,
                        hadPreviousImage = hadPreviousImage && removeAvatar,
                        gateway = gateway,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Previously swallowed outright: onSuccess() ran unconditionally below, closing
                    // the sheet and refreshing from the server as if the save had worked even though
                    // nothing was persisted (visible as an avatar upload that "does nothing").
                    _uiState.update {
                        it.copy(toastMessage = "Failed to update bot: ${e.message ?: e.javaClass.simpleName}")
                    }
                    return@launch
                }
                withContext(Dispatchers.Main.immediate) {
                    if (AuthManager.currentDataScope() == owner) {
                        loadBots()
                        onSuccess()
                    }
                }
            }
    }

    /** Loads the global model catalog for the per-bot model picker (spec point 10). */
    fun loadModelOptions() {
        if (_uiState.value.modelProviders.isNotEmpty() || _uiState.value.isLoadingModelOptions) return
        val owner = AuthManager.currentDataScope()?.connectionOwner() ?: return
        val api = ApiClient.hermesApi
        _uiState.update { it.copy(isLoadingModelOptions = true) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) { safeApiRead { api.getModelOptions() } }
            if (AuthManager.currentDataScope()?.connectionOwner() != owner) return@launch
            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingModelOptions = false,
                            modelProviders = result.data.providers,
                            modelPickerPinned = AuthManager.getPinnedModels(),
                        )
                    }
                }

                is NetworkResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoadingModelOptions = false,
                            toastMessage = "Failed to load models: ${result.error.message}",
                        )
                    }
                }
            }
        }
    }

    fun togglePinModel(
        providerSlug: String,
        modelName: String,
    ) {
        val target = PinnedModel(providerSlug, modelName)
        val current = AuthManager.getPinnedModels().toMutableList()
        if (target in current) current.remove(target) else current.add(target)
        AuthManager.savePinnedModels(current)
        _uiState.update { it.copy(modelPickerPinned = current) }
    }

    fun savedModelReasoning(
        owner: DataScope,
        name: String,
        route: ModelRoute,
    ): String? = AuthManager.getProfileModelReasoning(owner.copy(activeProfileId = name)).profileReasoningFor(route)

    fun updateBotModel(
        owner: DataScope,
        name: String,
        route: ModelRoute,
        effort: String?,
        saveEffort: Boolean,
        onSuccess: () -> Unit,
    ) {
        if (_uiState.value.isSavingBotModel || AuthManager.currentDataScope()?.connectionOwner() != owner) return
        val capabilities =
            _uiState.value.modelProviders
                .firstOrNull { it.slug == route.provider }
                ?.capabilities
                ?.get(route.model)
        if (effort != null && effort !in capabilities?.profileReasoningChoices().orEmpty()) return
        val api = ApiClient.hermesApi
        _uiState.update { it.copy(isSavingBotModel = true) }
        viewModelScope.launch {
            try {
                val result =
                    withContext(ioDispatcher) {
                        if (AuthManager.currentDataScope()?.connectionOwner() != owner) return@withContext null
                        safeApiCall {
                            api.updateProfileModel(name, UpdateProfileModelRequest(route.provider, route.model))
                        }
                    } ?: return@launch
                when (result) {
                    is NetworkResult.Success -> {
                        if (saveEffort) {
                            AuthManager.saveProfileModelReasoning(owner.copy(activeProfileId = name), route, effort)
                        }
                        if (AuthManager.currentDataScope()?.connectionOwner() == owner) {
                            loadBots()
                            onSuccess()
                        }
                    }

                    is NetworkResult.Failure -> {
                        if (AuthManager.currentDataScope()?.connectionOwner() == owner) {
                            _uiState.update { it.copy(toastMessage = result.error.message) }
                        }
                    }
                }
            } finally {
                _uiState.update { it.copy(isSavingBotModel = false) }
            }
        }
    }

    fun deleteBot(
        name: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch(ioDispatcher) {
            val owner = AuthManager.currentDataScope()
            val api = ApiClient.hermesApi
            val result =
                BotIconRoster.lock.withLock {
                    if (AuthManager.currentDataScope() != owner) return@launch
                    safeApiCall { api.deleteProfile(name, owner) }
                }
            if (result is NetworkResult.Success) {
                loadBots()
                owner?.let { BotIconRoster.changed(it.connectionOwner()) }
                onSuccess()
            } else {
                val err =
                    (result as? NetworkResult.Failure)?.error?.message
                        ?: "Failed to delete bot"
                _uiState.update { it.copy(errorMessage = err) }
            }
        }
    }

    /** Fork (homie): the picker's way to other machines; null hides it. */
    internal fun remoteBotSource(): RemoteBotSource? {
        val caps = _uiState.value.hostedCapabilities ?: return null
        if (!caps.supported || !caps.createSupported || !caps.peerSeatSupported) return null
        val scope = AuthManager.currentDataScope() ?: return null
        return HermesRemoteBotSource(scope, currentHostedProfile(), hostedRoomsSource, caps.authorityGatewayId)
    }

    fun dismissPeerJoinFailure() {
        _uiState.update { it.copy(peerJoinFailure = null) }
    }

    fun createHostedRoom(
        roomName: String,
        botNames: List<String>,
        remoteBots: List<RemoteBot> = emptyList(),
        onFailure: (String?) -> Unit = {},
        onSuccess: (createdHostedRoomId: String?) -> Unit,
    ) {
        if (_uiState.value.creatingHostedRoom) return
        _uiState.update { it.copy(creatingHostedRoom = true, errorMessage = null, toastMessage = null) }
        viewModelScope.launch(ioDispatcher) {
            try {
                val trimmedName = roomName.trim()
                if (trimmedName.isBlank()) return@launch
                val currentProfiles = _uiState.value.profiles
                val profile = currentHostedProfile()
                val caps =
                    _uiState.value.hostedCapabilities
                        ?: try {
                            hostedRoomsSource.capabilities(profile).also { probed ->
                                _uiState.update { it.copy(hostedCapabilities = probed) }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }

                if (caps?.supported != true || !caps.createSupported) {
                    val msg = "This gateway cannot create hosted rooms"
                    _uiState.update { it.copy(toastMessage = msg) }
                    withContext(Dispatchers.Main) { onFailure(msg) }
                    return@launch
                }

                // One room id per attempt: a retry after an uncertain failure reuses it, so the gateway's
                // idempotent groups.create either returns the existing room or refuses without creating twice.
                val attemptKey =
                    listOf(
                        profile,
                        trimmedName,
                        botNames.joinToString(","),
                        remoteBots.joinToString(",") { it.key },
                    ).joinToString("|")
                val roomId =
                    pendingHostedCreate?.takeIf { it.key == attemptKey }?.roomId
                        ?: hostedRoomIdFactory().also { pendingHostedCreate = PendingHostedCreate(attemptKey, it) }

                // The gateway roster check requires member_id, profile and handle for every row;
                // build them the same way the member editor does.
                val localMembers =
                    botNames.map { botName ->
                        val bot = currentProfiles.find { it.name == botName }
                        canonicalLocalHostedMember(
                            profileName = bot?.name ?: botName,
                            displayName = bot?.effectiveTitle?.takeIf { it.isNotBlank() },
                        )
                    }
                // Fork (homie): ask the machines again, so nothing is created around a Bot that left.
                val peers =
                    when (val check = hostedRoomsSource.checkRemoteBots(profile, remoteBots)) {
                        is RemoteBotsCheck.Ready -> {
                            peerRosterMembers(localMembers, check.bots)
                        }

                        is RemoteBotsCheck.Refused -> {
                            pendingHostedCreate = null
                            val notice =
                                PeerJoinNotice(null, listOf(PeerJoinFailure(check.bot.label, check.reason)))
                            _uiState.update { it.copy(peerJoinFailure = notice) }
                            withContext(Dispatchers.Main) { onFailure(null) }
                            return@launch
                        }
                    }
                val receipt =
                    hostedRoomsSource.create(
                        profile = profile,
                        roomId = roomId,
                        name = trimmedName,
                        members = (localMembers + peers.map { it.second }).map { it.toInput() },
                    )
                pendingHostedCreate = null
                val created = receipt.room
                val unjoined = hostedRoomsSource.seatRemoteBots(profile, created.roomId, peers)
                if (unjoined.isNotEmpty()) {
                    _uiState.update { it.copy(peerJoinFailure = PeerJoinNotice(created.roomId, unjoined)) }
                }
                _uiState.update { state ->
                    val updated =
                        listOf(created) + state.hostedRooms.filterNot { it.roomId == created.roomId }
                    state.copy(hostedRooms = updated, hostedRoomsError = null)
                }
                refreshHostedRooms()
                withContext(Dispatchers.Main) {
                    onSuccess(created.roomId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A deterministic refusal from the gateway cannot have created a room.
                if (e is HermesWsClient.HermesRpcException && e.code != 0) pendingHostedCreate = null
                val msg = e.message ?: "Failed to create hosted room"
                _uiState.update { it.copy(errorMessage = msg, toastMessage = msg) }
                withContext(Dispatchers.Main) { onFailure(msg) }
            } finally {
                _uiState.update { it.copy(creatingHostedRoom = false) }
            }
        }
    }

    fun disbandHostedRoom(
        roomId: String,
        onFailure: (String) -> Unit = {},
        onSuccess: () -> Unit,
    ) {
        if (roomId in _uiState.value.disbandingRoomIds) return
        if (_uiState.value.hostedCapabilities?.disbandSupported == false) {
            val msg = "This gateway cannot delete hosted rooms"
            _uiState.update { it.copy(toastMessage = msg) }
            onFailure(msg)
            return
        }
        _uiState.update { it.copy(disbandingRoomIds = it.disbandingRoomIds + roomId) }
        viewModelScope.launch(ioDispatcher) {
            try {
                val targetProfile =
                    _uiState.value.hostedRooms
                        .firstOrNull { it.roomId == roomId }
                        ?.profile
                        ?.takeIf { it.isNotBlank() }
                        ?: currentHostedProfile()
                val cancelId = disbandCancelIds.getOrPut(roomId) { hostedRoomIdFactory() }
                hostedRoomsSource.disband(
                    profile = targetProfile,
                    roomId = roomId,
                    cancelId = cancelId,
                )
                disbandCancelIds.remove(roomId)
                _uiState.update { state ->
                    state.copy(
                        hostedRooms = state.hostedRooms.filterNot { it.roomId == roomId },
                        hostedRoomsError = null,
                    )
                }
                refreshHostedRooms()
                withContext(Dispatchers.Main) {
                    onSuccess()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to disband hosted room"
                _uiState.update { it.copy(toastMessage = msg) }
                withContext(Dispatchers.Main) { onFailure(msg) }
            } finally {
                _uiState.update { it.copy(disbandingRoomIds = it.disbandingRoomIds - roomId) }
            }
        }
    }

    private fun composeBotSoul(
        name: String,
        title: String,
        description: String,
    ): String {
        val displayName = title.ifBlank { name }
        val lines = mutableListOf<String>()
        lines.add("# $displayName")
        lines.add("")
        if (title.isNotBlank()) lines.add("**Role:** $title")
        if (description.isNotBlank()) lines.add("**Mission:** $description")
        lines.add("")
        lines.add("You are $displayName, a persistent named agent (profile `$name`) on this machine.")
        lines.add("You keep your own memory, skills, and conversation history across sessions.")
        return lines.joinToString("\n")
    }

    private suspend fun wsClientConfigureBot(
        name: String,
        meta: BotRosterMeta,
        soul: String? = null,
        gateway: BotIconGateway? = null,
        hasAvatarAsset: Boolean = false,
        iconMetadata: JsonObject? = null,
    ) {
        val metaMap =
            buildMap<String, Any> {
                meta.title?.let { put("title", it) }
                meta.description?.let { put("description", it) }
                meta.avatar?.let { av ->
                    val hasImage = hasAvatarAsset || !av.image_url.isNullOrBlank()
                    put(
                        "avatar",
                        buildMap<String, Any> {
                            av.shape?.let { put("shape", it) }
                            av.color?.let { put("color", it) }
                            av.icon?.let { put("icon", it) }
                            av.image_url?.takeIf { it.isNotBlank() }?.let { put("image_url", it) }
                        },
                    )
                    put("imageKind", if (hasImage) "photo" else "shape")
                }
            }

        val params =
            ProfilesConfigureParams(
                name = name,
                uiMeta =
                    JsonObject(
                        mapOf("hermes-bots" to metaMap).toJsonObject() +
                            (iconMetadata?.let { mapOf(BOT_ICON_META_KEY to it) } ?: emptyMap()),
                    ),
                soul = soul,
            )
        if (gateway != null) {
            gateway.call(RpcMethods.PROFILES_CONFIGURE, params)
        } else {
            rpcCaller.call(RpcMethods.PROFILES_CONFIGURE, params)
        }
    }

    /** Fetches one bot's gateway-stored avatar (#2040); null when absent, oversized, or the call fails. */
    private suspend fun fetchServerAvatar(name: String): String? {
        val result =
            rpcCaller.call(
                RpcMethods.PROFILES_GET_ASSET,
                ProfilesGetAssetParams(name = name, asset = "avatar"),
            )
        return ProfileAvatarAssets.dataUrlOrNull(result.found, result.mime, result.size, result.data)
    }

    private suspend fun syncAvatarAsset(
        name: String,
        imageUrl: String?,
        hadPreviousImage: Boolean,
        gateway: BotIconGateway? = null,
    ) {
        val params =
            when {
                imageUrl != null && imageUrl.startsWith("data:") -> {
                    ProfilesSetAssetParams(name = name, asset = "avatar", data = imageUrl)
                }

                hadPreviousImage -> {
                    ProfilesSetAssetParams(name = name, asset = "avatar", clear = true)
                }

                else -> {
                    return
                }
            }
        if (gateway != null) {
            gateway.call(RpcMethods.PROFILES_SET_ASSET, params)
        } else {
            rpcCaller.call(RpcMethods.PROFILES_SET_ASSET, params)
        }
        // Keep the shared avatar cache (#2040) in step with what the gateway now stores.
        if (params.clear == true) {
            ProfileAvatarAssets.cacheRemove(name)
        } else {
            params.data?.let { ProfileAvatarAssets.cachePut(name, it) }
        }
    }

    private fun Map<String, Any?>.toJsonObject(): JsonObject = toJsonElement() as JsonObject
}
