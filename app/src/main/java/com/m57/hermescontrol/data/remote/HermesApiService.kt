package com.m57.hermescontrol.data.remote

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ActionResponse
import com.m57.hermescontrol.data.model.ActionStatusResponse
import com.m57.hermescontrol.data.model.ActiveProfileResponse
import com.m57.hermescontrol.data.model.AnalyticsResponse
import com.m57.hermescontrol.data.model.AudioTranscriptionRequest
import com.m57.hermescontrol.data.model.AudioTranscriptionResponse
import com.m57.hermescontrol.data.model.AuxiliaryModelsResponse
import com.m57.hermescontrol.data.model.BulkDeleteRequest
import com.m57.hermescontrol.data.model.BulkDeleteResponse
import com.m57.hermescontrol.data.model.CancelHermesUpdateRequest
import com.m57.hermescontrol.data.model.CancelUpdateResponse
import com.m57.hermescontrol.data.model.ChatImageUploadResponse
import com.m57.hermescontrol.data.model.ChatMediaUploadResponse
import com.m57.hermescontrol.data.model.ConfigUpdateRequest
import com.m57.hermescontrol.data.model.CreateCronJobRequest
import com.m57.hermescontrol.data.model.CreateProfileRequest
import com.m57.hermescontrol.data.model.CreateTaskBody
import com.m57.hermescontrol.data.model.CronBlueprintListResponse
import com.m57.hermescontrol.data.model.CronCancelResult
import com.m57.hermescontrol.data.model.CronJob
import com.m57.hermescontrol.data.model.CronJobRunsResponse
import com.m57.hermescontrol.data.model.DeliveryTargetsResponse
import com.m57.hermescontrol.data.model.EmptySessionsCountResponse
import com.m57.hermescontrol.data.model.EmptySessionsDeleteResponse
import com.m57.hermescontrol.data.model.GatewayConnectionsResponse
import com.m57.hermescontrol.data.model.GeminiLiveModelsResponse
import com.m57.hermescontrol.data.model.HealthStatus
import com.m57.hermescontrol.data.model.InstantiateBlueprintRequest
import com.m57.hermescontrol.data.model.KanbanBoardResponse
import com.m57.hermescontrol.data.model.KanbanBoardsResponse
import com.m57.hermescontrol.data.model.LatestDescendantResponse
import com.m57.hermescontrol.data.model.LearningGraphResponse
import com.m57.hermescontrol.data.model.LearningNodeRef
import com.m57.hermescontrol.data.model.LearningNodeResult
import com.m57.hermescontrol.data.model.LockSkillRequest
import com.m57.hermescontrol.data.model.LockSkillResponse
import com.m57.hermescontrol.data.model.ManagedFileActionResponse
import com.m57.hermescontrol.data.model.ManagedFileDelete
import com.m57.hermescontrol.data.model.ManagedFileUpload
import com.m57.hermescontrol.data.model.ManagedFilesListResponse
import com.m57.hermescontrol.data.model.MoaConfigResponse
import com.m57.hermescontrol.data.model.ModelAssignmentRequest
import com.m57.hermescontrol.data.model.ModelAssignmentResponse
import com.m57.hermescontrol.data.model.ModelInfoResponse
import com.m57.hermescontrol.data.model.ModelOptionsResponse
import com.m57.hermescontrol.data.model.ModelsAnalyticsResponse
import com.m57.hermescontrol.data.model.PendingMemoryResponse
import com.m57.hermescontrol.data.model.PendingMemoryReviewBody
import com.m57.hermescontrol.data.model.PendingMemoryReviewResult
import com.m57.hermescontrol.data.model.ProfileDescribeAutoRequest
import com.m57.hermescontrol.data.model.ProfileDescribeAutoResponse
import com.m57.hermescontrol.data.model.ProfileSetupCommandResponse
import com.m57.hermescontrol.data.model.ProfileSoulResponse
import com.m57.hermescontrol.data.model.ProfilesResponse
import com.m57.hermescontrol.data.model.PruneRequest
import com.m57.hermescontrol.data.model.PruneResponse
import com.m57.hermescontrol.data.model.RenameProfileRequest
import com.m57.hermescontrol.data.model.SaveSkillContentRequest
import com.m57.hermescontrol.data.model.SessionDetailResponse
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.SessionListResponse
import com.m57.hermescontrol.data.model.SessionMessagesAroundResponse
import com.m57.hermescontrol.data.model.SessionMessagesResponse
import com.m57.hermescontrol.data.model.SessionMutationSnapshot
import com.m57.hermescontrol.data.model.SessionRenameRequest
import com.m57.hermescontrol.data.model.SessionSearchResponse
import com.m57.hermescontrol.data.model.SessionStatsResponse
import com.m57.hermescontrol.data.model.SessionTimelineResponse
import com.m57.hermescontrol.data.model.SetActiveProfileRequest
import com.m57.hermescontrol.data.model.Skill
import com.m57.hermescontrol.data.model.SkillContentResponse
import com.m57.hermescontrol.data.model.SkillHubInstallRequest
import com.m57.hermescontrol.data.model.SkillHubPreviewResponse
import com.m57.hermescontrol.data.model.SkillHubSearchResponse
import com.m57.hermescontrol.data.model.SkillHubSourcesResponse
import com.m57.hermescontrol.data.model.SkillHubUninstallRequest
import com.m57.hermescontrol.data.model.SkillScanResponse
import com.m57.hermescontrol.data.model.StatusResponse
import com.m57.hermescontrol.data.model.ToggleSkillRequest
import com.m57.hermescontrol.data.model.TtsSpeakRequest
import com.m57.hermescontrol.data.model.TtsSpeakResponse
import com.m57.hermescontrol.data.model.UpdateActiveWorkResponse
import com.m57.hermescontrol.data.model.UpdateCheckResponse
import com.m57.hermescontrol.data.model.UpdateCronJobRequest
import com.m57.hermescontrol.data.model.UpdateProfileDescriptionRequest
import com.m57.hermescontrol.data.model.UpdateProfileModelRequest
import com.m57.hermescontrol.data.model.UpdateProfileSoulRequest
import com.m57.hermescontrol.data.model.UpdateReceiptResponse
import com.m57.hermescontrol.data.model.VoiceLiveReleaseRequest
import com.m57.hermescontrol.data.model.VoiceLiveReleaseResponse
import com.m57.hermescontrol.data.model.VoiceLiveSessionRequest
import com.m57.hermescontrol.data.model.VoiceLiveSessionResponse
import com.m57.hermescontrol.data.model.VoiceLiveStatusResponse
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Tag

interface HermesApiService : KanbanApiService {
    @GET("api/skills/content")
    suspend fun getSkillContent(
        @Query("name") name: String,
    ): Response<SkillContentResponse>

    @PUT("api/skills/content")
    suspend fun saveSkillContent(
        @Body body: SaveSkillContentRequest,
    ): Response<Unit>

    @GET("api/status")
    suspend fun getStatus(): Response<StatusResponse>

    @GET("api/health")
    suspend fun getHealth(): Response<HealthStatus>

    @GET("api/sessions")
    suspend fun getSessions(
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0,
        @Query("order") order: String = "recent",
        @Query("source") source: String? = null,
        @Query("exclude_sources") excludeSources: String? = null,
        // exclude (backend default) | include | only (issue #1496)
        @Query("archived") archived: String? = null,
        @Tag scope: DataScope? = null,
        @Query("profile") profile: String? = null,
    ): Response<SessionListResponse>

    @GET("api/sessions/search")
    suspend fun searchSessions(
        @Query("q") q: String,
        @Query("profile") profile: String? = null,
        @Query("source") source: String? = null,
        @Query("exclude_sources") excludeSources: String? = null,
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0,
        @Tag scope: DataScope? = null,
    ): Response<SessionSearchResponse>

    @GET("api/sessions/{id}/messages")
    suspend fun getSessionMessages(
        // Preserve slashes in session IDs — backend generates IDs containing '/' characters (issue #468).
        // Contract: The server-generated sessionId must only contain URL-safe characters (no ?, #, or spaces).
        @Path("id", encoded = true) sessionId: String,
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int = 0,
        // Issue #859: order=latest pages back from the newest message (offset
        // measured from the end, page returned chronologically). Omitted on
        // legacy backends that don't know the param — they ignore it.
        @Query("order") order: String? = null,
        @Query("include_compacted") includeCompacted: Boolean? = true,
        @Query("profile") profile: String? = null,
    ): Response<SessionMessagesResponse>

    @GET("api/sessions/{id}/timeline")
    suspend fun getSessionTimeline(
        @Path("id", encoded = true) sessionId: String,
        @Query("profile") profile: String? = null,
        @Query("limit") limit: Int = 500,
        @Query("after_row_id") afterRowId: Int = 0,
    ): Response<SessionTimelineResponse>

    @GET("api/sessions/{id}/messages/around")
    suspend fun getSessionMessagesAround(
        @Path("id", encoded = true) sessionId: String,
        @Query("row_id") rowId: Int,
        @Query("profile") profile: String? = null,
        @Query("limit") limit: Int = 120,
    ): Response<SessionMessagesAroundResponse>

    @GET("api/sessions/stats")
    suspend fun getSessionStats(): Response<SessionStatsResponse>

    // Rename is PATCH /api/sessions/{id} with {title} — the backend never
    // registered PUT .../rename (404; issue #785). Desktop uses the same PATCH.
    @PATCH("api/sessions/{id}")
    suspend fun renameSession(
        // Preserve slashes in session IDs — backend generates IDs containing '/' characters (issue #468).
        // Contract: The server-generated sessionId must only contain URL-safe characters (no ?, #, or spaces).
        @Path("id", encoded = true) sessionId: String,
        @Body body: SessionRenameRequest,
    ): Response<Unit>

    // Pin/unpin rides the same PATCH /api/sessions/{id} — body carries only
    // {pinned} plus the mutation fence (backend SessionRename model, any subset accepted).
    @PATCH("api/sessions/{id}")
    suspend fun setSessionPinned(
        @Path("id", encoded = true) sessionId: String,
        @Body body: SessionRenameRequest,
    ): Response<Unit>

    // Archive/unarchive rides the same PATCH /api/sessions/{id} — body carries only
    // {archived} plus the mutation fence (backend SessionRename model; issue #1496).
    @PATCH("api/sessions/{id}")
    suspend fun setSessionRead(
        @Path("id", encoded = true) sessionId: String,
        @Body body: SessionRenameRequest,
        @Tag scope: DataScope? = null,
    ): Response<Unit>

    @PATCH("api/sessions/{id}")
    suspend fun setSessionArchived(
        @Path("id", encoded = true) sessionId: String,
        @Body body: SessionRenameRequest,
    ): Response<Unit>

    @POST("api/sessions/bulk-delete")
    suspend fun bulkDeleteSessions(
        @Body body: BulkDeleteRequest,
    ): Response<BulkDeleteResponse>

    @DELETE("api/sessions/{id}")
    suspend fun deleteSession(
        // Preserve slashes in session IDs — backend generates IDs containing '/' characters (issue #468).
        // Contract: The server-generated sessionId must only contain URL-safe characters (no ?, #, or spaces).
        @Path("id", encoded = true) sessionId: String,
        // Mutation identity. Current backends commit no unfenced destructive write
        // (409 client_upgrade_required), so callers quote the snapshot counters.
        // Omitted on older backends, which is what those accept.
        @Query("request_id") requestId: String? = null,
        @Query("expected_revision") expectedRevision: Int? = null,
        @Query("expected_generation") expectedGeneration: Int? = null,
    ): Response<Unit>

    @GET("api/sessions/{id}/mutation-snapshot")
    suspend fun getSessionMutationSnapshot(
        @Path("id", encoded = true) sessionId: String,
        // Null = the active profile (ProfileScopeInterceptor). A session of another profile needs its
        // owner here: under the wrong profile the backend answers revision 0 and the PATCH gets a 409.
        @Query("profile") profile: String? = null,
        @Tag scope: DataScope? = null,
    ): Response<SessionMutationSnapshot>

    @POST("api/sessions/prune")
    suspend fun pruneSessions(
        @Body body: PruneRequest,
    ): Response<PruneResponse>

    // ── Admin: Empty-session cleanup + branch resolution (issue #787) ──
    @GET("api/sessions/empty/count")
    suspend fun getEmptySessionCount(): Response<EmptySessionsCountResponse>

    @DELETE("api/sessions/empty")
    suspend fun deleteEmptySessions(): Response<EmptySessionsDeleteResponse>

    @GET("api/sessions/{id}/latest-descendant")
    suspend fun getLatestDescendant(
        @Path("id", encoded = true) sessionId: String,
    ): Response<LatestDescendantResponse>

    @GET("api/sessions/{id}")
    suspend fun getSessionDetail(
        // Preserve slashes in session IDs — backend generates IDs containing '/' characters (issue #468).
        // Contract: The server-generated sessionId must only contain URL-safe characters (no ?, #, or spaces).
        @Path("id", encoded = true) sessionId: String,
        @Query("profile") profile: String? = null,
    ): Response<SessionDetailResponse>

    @GET("api/sessions/{id}")
    suspend fun getSessionInfo(
        @Path("id", encoded = true) sessionId: String,
        @Query("profile") profile: String? = null,
    ): Response<SessionInfo>

    @GET("api/model/info")
    suspend fun getModelInfo(
        @Query("profile") profile: String? = null,
    ): Response<ModelInfoResponse>

    @GET("api/analytics/usage")
    suspend fun getAnalytics(
        @Query("days") days: Int,
        @Query("profile") profile: String? = null,
        @Tag scope: DataScope? = null,
    ): Response<AnalyticsResponse>

    @GET("api/analytics/models")
    suspend fun getModelsAnalytics(
        @Query("days") days: Int,
        @Query("profile") profile: String? = null,
        @Tag scope: DataScope? = null,
    ): Response<ModelsAnalyticsResponse>

    @GET("api/skills")
    suspend fun getSkills(): Response<List<Skill>>

    @GET("api/skills/hub/search")
    suspend fun searchSkillsHub(
        @Query("q") q: String,
        @Query("source") source: String? = null,
        @Query("limit") limit: Int? = null,
    ): Response<SkillHubSearchResponse>

    @GET("api/skills/hub/preview")
    suspend fun previewHubSkill(
        @Query("identifier") identifier: String,
    ): Response<SkillHubPreviewResponse>

    @GET("api/skills/hub/scan")
    suspend fun scanHubSkill(
        @Query("identifier") identifier: String,
    ): Response<SkillScanResponse>

    @POST("api/skills/hub/install")
    suspend fun installHubSkill(
        @Body body: SkillHubInstallRequest,
    ): Response<ActionResponse>

    @POST("api/skills/hub/uninstall")
    suspend fun uninstallHubSkill(
        @Body body: SkillHubUninstallRequest,
    ): Response<ActionResponse>

    @GET("api/skills/hub/sources")
    suspend fun getSkillHubSources(): Response<SkillHubSourcesResponse>

    @PUT("api/skills/toggle")
    suspend fun toggleSkill(
        @Body body: ToggleSkillRequest,
    ): Response<Unit>

    @PUT("api/skills/lock")
    suspend fun lockSkill(
        @Body body: LockSkillRequest,
    ): Response<LockSkillResponse>

    @GET("api/cron/jobs")
    suspend fun getCronJobs(
        @Query("profile") profile: String? = null,
        @Tag scope: DataScope? = null,
    ): Response<List<CronJob>>

    @POST("api/cron/jobs/{id}/pause")
    suspend fun pauseCronJob(
        @Path("id") id: String,
        @Query("profile") profile: String? = null,
        @Tag scope: DataScope? = null,
    ): Response<Unit>

    @POST("api/cron/jobs/{id}/resume")
    suspend fun resumeCronJob(
        @Path("id") id: String,
        @Query("profile") profile: String? = null,
        @Tag scope: DataScope? = null,
    ): Response<Unit>

    @GET("api/cron/jobs/{id}")
    suspend fun getCronJob(
        @Path("id") id: String,
    ): Response<CronJob>

    @GET("api/cron/jobs/{id}/runs")
    suspend fun getCronJobRuns(
        @Path("id") id: String,
        @Query("limit") limit: Int? = null,
    ): Response<CronJobRunsResponse>

    @POST("api/cron/jobs")
    suspend fun createCronJob(
        @Body body: CreateCronJobRequest,
    ): Response<CronJob>

    @PUT("api/cron/jobs/{id}")
    suspend fun updateCronJob(
        @Path("id") id: String,
        @Body body: UpdateCronJobRequest,
    ): Response<CronJob>

    @POST("api/cron/jobs/{id}/trigger")
    suspend fun triggerCronJob(
        @Path("id") id: String,
    ): Response<Unit>

    @POST("api/cron/jobs/{id}/cancel")
    suspend fun cancelCronJob(
        @Path("id") id: String,
    ): Response<CronCancelResult>

    @DELETE("api/cron/jobs/{id}")
    suspend fun deleteCronJob(
        @Path("id") id: String,
    ): Response<Unit>

    @GET("api/cron/blueprints")
    suspend fun getCronBlueprints(): Response<CronBlueprintListResponse>

    @POST("api/cron/blueprints/instantiate")
    suspend fun instantiateBlueprint(
        @Body body: InstantiateBlueprintRequest,
    ): Response<CronJob>

    @GET("api/cron/delivery-targets")
    suspend fun getCronDeliveryTargets(): Response<DeliveryTargetsResponse>

    // Fork (homie): saved machines of the gateway and their Bots, served by the web surface only.
    @GET("api/gateway-connections")
    suspend fun getGatewayConnections(): Response<GatewayConnectionsResponse>

    @GET("api/relay/{connectionId}/api/profiles")
    suspend fun getRelayProfiles(
        @Path("connectionId") connectionId: String,
    ): Response<ProfilesResponse>

    @GET("api/profiles")
    suspend fun getProfiles(
        @Tag scope: DataScope? = null,
    ): Response<ProfilesResponse>

    @POST("api/profiles")
    suspend fun createProfile(
        @Body body: CreateProfileRequest,
        @Tag scope: DataScope? = null,
    ): Response<Unit>

    @GET("api/profiles/active")
    suspend fun getActiveProfile(): Response<ActiveProfileResponse>

    @POST("api/profiles/active")
    suspend fun setActiveProfile(
        @Body body: SetActiveProfileRequest,
    ): Response<Unit>

    @GET("api/profiles/{name}/soul")
    suspend fun getProfileSoul(
        @Path("name") name: String,
    ): Response<ProfileSoulResponse>

    @PUT("api/profiles/{name}/soul")
    suspend fun updateProfileSoul(
        @Path("name") name: String,
        @Body body: UpdateProfileSoulRequest,
    ): Response<Unit>

    @PUT("api/profiles/{name}/model")
    suspend fun updateProfileModel(
        @Path("name") name: String,
        @Body body: UpdateProfileModelRequest,
    ): Response<Unit>

    @PUT("api/profiles/{name}/description")
    suspend fun updateProfileDescription(
        @Path("name") name: String,
        @Body body: UpdateProfileDescriptionRequest,
    ): Response<Unit>

    @PATCH("api/profiles/{name}")
    suspend fun renameProfile(
        @Path("name") name: String,
        @Body body: RenameProfileRequest,
    ): Response<Unit>

    @DELETE("api/profiles/{name}")
    suspend fun deleteProfile(
        @Path("name") name: String,
        @Tag scope: DataScope? = null,
    ): Response<Unit>

    @POST("api/profiles/{name}/describe-auto")
    suspend fun describeProfileAuto(
        @Path("name") name: String,
        @Body body: ProfileDescribeAutoRequest,
    ): Response<ProfileDescribeAutoResponse>

    @GET("api/profiles/{name}/setup-command")
    suspend fun getProfileSetupCommand(
        @Path("name") name: String,
    ): Response<ProfileSetupCommandResponse>

    @GET("api/config")
    suspend fun getConfig(): Response<Map<String, JsonElement>>

    // Fork (homie): backup models read and write only what the profile's config file holds.
    @GET("api/config")
    suspend fun getSavedConfig(
        @Query("profile") profile: String? = null,
        @Query("include_defaults") includeDefaults: Boolean = false,
    ): Response<Map<String, JsonElement>>

    // Fork (homie): select options (e.g. tts.provider, voice.voice_chat_mode) of this profile.
    @GET("api/config/schema")
    suspend fun getConfigSchema(
        @Query("profile") profile: String? = null,
    ): Response<Map<String, JsonElement>>

    @PUT("api/config")
    suspend fun updateConfig(
        @Body body: ConfigUpdateRequest,
    ): Response<Unit>

    @GET("api/model/options")
    suspend fun getModelOptions(
        @Query("refresh") refresh: Boolean = false,
        @Query("include_unconfigured") includeUnconfigured: Boolean = false,
        @Query("picker_usage") pickerUsage: Boolean = false,
    ): Response<ModelOptionsResponse>

    // Fork (homie): subscription limits of one named profile (Analytics screen).
    @GET("api/model/options")
    suspend fun getProfileModelOptions(
        @Query("profile") profile: String,
        @Query("picker_usage") pickerUsage: Boolean,
        @Tag scope: DataScope,
    ): Response<ModelOptionsResponse>

    @GET("api/model/auxiliary")
    suspend fun getAuxiliaryModels(): Response<AuxiliaryModelsResponse>

    @GET("api/model/moa")
    suspend fun getMoaModels(): Response<MoaConfigResponse>

    @PUT("api/model/moa")
    suspend fun saveMoaModels(
        @Body body: MoaConfigResponse,
    ): Response<MoaConfigResponse>

    @POST("api/model/set")
    suspend fun setModelAssignment(
        @Body body: ModelAssignmentRequest,
    ): Response<ModelAssignmentResponse>

    // ── DM pairing management (issue #776) ──────────────────────────────
    // Approve/revoke messaging users who requested access via pairing
    // codes. Pending requests are approved by `request_id` (as returned by
    // GET /api/pairing); the `code` field is the one-time code a user
    // relays from their DM.

    // ── OAuth provider management (issue #534) ──────────────────────────
    // Auth: the dashboard gates /start, /submit, /disconnect, /cancel via
    // `_require_token`, which accepts either `X-Hermes-Session-Token` OR the
    // legacy `Authorization: Bearer <token>`. ApiClient already injects the
    // Bearer token on every request, so no extra header code is needed here.
    // (poll is tokenless — read-only session state.)

    @GET("api/plugins/kanban/boards")
    suspend fun getKanbanBoards(): Response<KanbanBoardsResponse>

    // ── homie-tickets plugin (issues #187, #189 and #209) ────────────
    // Raw JSON because the plugin uses camelCase while the shared Json uses SnakeCase.
    @GET("api/plugins/homie-tickets/projects")
    suspend fun getTicketsProjectsRaw(): Response<JsonElement>

    @GET("api/plugins/homie-tickets/check")
    suspend fun getTicketsCheckRaw(): Response<JsonElement>

    @GET("api/plugins/homie-tickets/overview")
    suspend fun getTicketsOverviewRaw(
        @Query("project") project: String,
    ): Response<JsonElement>

    @GET("api/plugins/homie-tickets/tickets/{project}/{nr}")
    suspend fun getTicketDetailRaw(
        @Path("project") project: String,
        @Path("nr") number: Int,
    ): Response<JsonElement>

    // Writes (issue #189). Only call these through ApiClient.ticketsWriteApi(), which never re-sends.
    @PUT("api/plugins/homie-tickets/tickets/{project}/{nr}/assignee")
    suspend fun assignTicket(
        @Path("project") project: String,
        @Path("nr") number: Int,
        @Body body: JsonObject,
    ): Response<JsonElement>

    @DELETE("api/plugins/homie-tickets/tickets/{project}/{nr}/assignee")
    suspend fun unassignTicket(
        @Path("project") project: String,
        @Path("nr") number: Int,
    ): Response<JsonElement>

    @POST("api/plugins/homie-tickets/tickets/{project}/{nr}/start")
    suspend fun startTicketAgent(
        @Path("project") project: String,
        @Path("nr") number: Int,
        @Body body: JsonObject,
    ): Response<JsonElement>

    @POST("api/plugins/homie-tickets/tickets/{project}/{nr}/merge")
    suspend fun mergeTicket(
        @Path("project") project: String,
        @Path("nr") number: Int,
    ): Response<JsonElement>

    @POST("api/plugins/homie-tickets/tickets/{project}/{nr}/messages")
    suspend fun sendTicketMessage(
        @Path("project") project: String,
        @Path("nr") number: Int,
        @Body body: JsonObject,
    ): Response<JsonElement>

    @PUT("api/plugins/homie-tickets/tickets/{project}/{nr}")
    suspend fun editTicket(
        @Path("project") project: String,
        @Path("nr") number: Int,
        @Body body: JsonObject,
    ): Response<JsonElement>

    @POST("api/plugins/homie-tickets/draft")
    suspend fun draftTicket(
        @Body body: JsonObject,
    ): Response<JsonElement>

    @POST("api/plugins/homie-tickets/tickets")
    suspend fun createTicket(
        @Body body: JsonObject,
    ): Response<JsonElement>

    @GET("api/plugins/kanban/board")
    suspend fun getKanbanBoard(): Response<KanbanBoardResponse>

    @POST("api/plugins/kanban/boards/{slug}/switch")
    suspend fun switchKanbanBoard(
        @Path("slug") slug: String,
    ): Response<Unit>

    @PATCH("api/plugins/kanban/tasks/{id}")
    suspend fun updateKanbanTask(
        @Path("id") taskId: String,
        @Body body: Map<String, String?>,
    ): Response<Unit>

    @POST("api/plugins/kanban/tasks")
    suspend fun createKanbanTask(
        @Query("board") board: String?,
        @Body task: CreateTaskBody,
    ): Response<Unit>

    // ── Admin: Hermes update ──────────────────────────────────────────
    @GET("api/hermes/update/check")
    suspend fun checkHermesUpdate(
        @Query("force") force: Boolean = false,
    ): Response<UpdateCheckResponse>

    @POST("api/hermes/update")
    suspend fun updateHermes(): Response<ActionResponse>

    @GET("api/hermes/update/active-work")
    suspend fun getUpdateActiveWork(): Response<UpdateActiveWorkResponse>

    @POST("api/hermes/update/cancel")
    suspend fun cancelHermesUpdate(
        @Body body: CancelHermesUpdateRequest = CancelHermesUpdateRequest(),
    ): Response<CancelUpdateResponse>

    // ── Admin: Hermes update receipt (issue #958) ──
    // Returns the durable record of the last `hermes update` run. 404 when no
    // receipt exists yet (handled as "no info to show", not an error).
    @GET("api/hermes/update/receipt")
    suspend fun getUpdateReceipt(): Response<UpdateReceiptResponse>

    // ── Admin: Curator ────────────────────────────────────────────────
    @GET("api/learning/graph")
    suspend fun getLearningGraph(
        @Query("profile") profile: String? = null,
    ): Response<LearningGraphResponse>

    @HTTP(method = "DELETE", path = "api/learning/node", hasBody = true)
    suspend fun deleteLearningNode(
        @Body body: LearningNodeRef,
        @Query("profile") profile: String? = null,
    ): Response<LearningNodeResult>

    @GET("api/memory/pending")
    suspend fun getPendingMemory(
        @Query("profile") profile: String? = null,
    ): Response<PendingMemoryResponse>

    /** [pendingId] is one record id, or `all` together with the reviewed ids in [body]. */
    @POST("api/memory/pending/{pending_id}/approve")
    suspend fun approvePendingMemory(
        @Path("pending_id") pendingId: String,
        @Body body: PendingMemoryReviewBody,
        @Query("profile") profile: String? = null,
    ): Response<PendingMemoryReviewResult>

    @POST("api/memory/pending/{pending_id}/discard")
    suspend fun discardPendingMemory(
        @Path("pending_id") pendingId: String,
        @Body body: PendingMemoryReviewBody,
        @Query("profile") profile: String? = null,
    ): Response<PendingMemoryReviewResult>

    @POST("api/skills/hub/update")
    suspend fun updateSkillsFromHub(
        @Body body: Map<String, String> = emptyMap(),
    ): Response<ActionResponse>

    // ── Official Hermes Mobile connector (push notifications) ─────────
    @GET("api/plugins/hermes-mobile-app-connector/setup")
    suspend fun getMobileConnectorSetup(): Response<com.m57.hermescontrol.notification.push.ConnectorSetupResponse>

    @GET("api/plugins/hermes-mobile-app-connector/pair")
    suspend fun getMobileConnectorPairStatus(
        @Query("profile") profile: String? = null,
    ): Response<com.m57.hermescontrol.notification.push.ConnectorPairStatusResponse>

    @POST("api/plugins/hermes-mobile-app-connector/pair")
    suspend fun pairMobileConnector(
        @Body body: com.m57.hermescontrol.notification.push.ConnectorPairRequest,
        @Query("profile") profile: String? = null,
    ): Response<com.m57.hermescontrol.notification.push.ConnectorPairResponse>

    @DELETE("api/plugins/hermes-mobile-app-connector/pair")
    suspend fun unpairMobileConnector(
        @Query("profile") profile: String? = null,
    ): Response<com.m57.hermescontrol.notification.push.ConnectorPairStatusResponse>

    // ── Admin: Action status (log viewer) ────────────────────────────
    @GET("api/actions/{name}/status")
    suspend fun getActionStatus(
        @Path("name") name: String,
        @Query("lines") lines: Int = 200,
        @Query("action_id") actionId: String? = null,
    ): Response<ActionStatusResponse>

    // ── Managed Files ──────────────────────────────────────────────────
    // Backed by hermes_cli/web_server.py /api/files* endpoints. The mobile app
    // talks to the dashboard (9120) and authenticates with the standard
    // Bearer/session-cookie middleware, so no ?token= query param is needed.
    @GET("api/files")
    suspend fun listManagedFiles(
        @Query("path") path: String? = null,
    ): Response<ManagedFilesListResponse>

    @POST("api/files/upload")
    suspend fun uploadManagedFile(
        @Body body: ManagedFileUpload,
    ): Response<ManagedFileActionResponse>

    @Multipart
    @POST("api/files/upload-stream")
    suspend fun uploadManagedFileStream(
        @Part("path") path: okhttp3.RequestBody,
        @Part("overwrite") overwrite: okhttp3.RequestBody,
        @Part file: okhttp3.MultipartBody.Part,
    ): Response<ManagedFileActionResponse>

    // `{"data_url", "filename"}` JSON, streamed by the caller so a large image never sits in memory.
    @POST("api/chat/image-upload")
    suspend fun uploadChatImage(
        @Query("profile") profile: String?,
        @Body body: okhttp3.RequestBody,
    ): Response<ChatImageUploadResponse>

    // `{"data_url", "filename"}` JSON, streamed by the caller so a large audio/video clip never sits in memory.
    @POST("api/chat/media-upload")
    suspend fun uploadChatMedia(
        @Query("profile") profile: String?,
        @Body body: okhttp3.RequestBody,
    ): Response<ChatMediaUploadResponse>

    @HTTP(method = "DELETE", path = "api/files", hasBody = true)
    suspend fun deleteManagedFile(
        @Body body: ManagedFileDelete,
    ): Response<ManagedFileActionResponse>

    // ── Audio: server-side transcription ────────────────────────────────
    // The dashboard's voice relay (hermes_cli/web_routers/audio.py) — the
    // same endpoint the desktop client's voice notes use. The clip rides
    // inline as a base64 data URL; the server resolves STT through the
    // active profile's configured provider.
    @POST("api/audio/transcribe")
    suspend fun transcribeAudio(
        @Body body: AudioTranscriptionRequest,
    ): Response<AudioTranscriptionResponse>

    @POST("api/auth/ws-ticket")
    suspend fun mintSpeechTicket(): Response<com.m57.hermescontrol.data.ws.WsTicketResponse>

    @POST("api/audio/speak")
    suspend fun speakText(
        @Body request: TtsSpeakRequest,
        @Query("profile") profile: String? = null,
    ): Response<TtsSpeakResponse>

    // ── Audio: Live Voice broker ─────────────────────────────────────────
    @GET("api/audio/voice-live/status")
    suspend fun getVoiceLiveStatus(
        @Query("profile") profile: String? = null,
    ): Response<VoiceLiveStatusResponse>

    @POST("api/audio/voice-live/session")
    suspend fun createVoiceLiveSession(
        @Body body: VoiceLiveSessionRequest,
        @Query("profile") profile: String? = null,
    ): Response<VoiceLiveSessionResponse>

    @POST("api/audio/voice-live/release")
    suspend fun releaseVoiceLiveSession(
        @Body body: VoiceLiveReleaseRequest,
        @Query("profile") profile: String? = null,
    ): Response<VoiceLiveReleaseResponse>

    @GET("api/audio/voice-live/gemini/models")
    suspend fun getGeminiLiveModels(
        @Query("include_all") includeAll: Boolean = false,
        @Query("profile") profile: String? = null,
    ): Response<GeminiLiveModelsResponse>
}
