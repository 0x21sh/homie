# Managing Hermes connectors from Homie

Proposal for [#180](https://github.com/0x21sh/homie/issues/180) · Awaiting Thomas’s approval.
Implementation belongs in a follow-up.

**Recommendation.** Start with **Apps → Settings → Connectors → Hosted apps**.
Let people inspect access and connect or repair a specific account without a chat.
Show the selected server and active Hermes profile above the list. Explain that
linking an account can affect other sessions for that member. Add **MCP servers**
as a separate, profile-local section once hosted recovery works reliably.

## Where users find it

Classic opens `HomeAppsSheet`. Orbit’s Apps tab embeds `HomeAppsContent`.
Both use `rememberHomeAppTiles` in `HomeSheets.kt`, which builds grouped
`ScreenRegistry` entries and adds Settings explicitly. Neither needs a drawer
or a new start-page control. Use a Settings subpage with
`NavigationController.navigateTo()` and Back to Settings. A grouped app tile
would save a tap if use proves frequent, at the cost of another app to arrange.

One destination follows the desktop convention and makes both kinds discoverable.
A mixed list would make a member account and a server process look interchangeable.
Separate top-level pages would keep ownership clear but split discovery and error
recovery. Give each section independent loading, empty, unavailable and retry states.

Keep chat’s Integrations sheet session-scoped. A connected account can still be
blocked for a session. Refresh account data after a change and re-query the
session owner on sheet re-entry. Never copy account flags into session rows.
Consider a clearly labelled “Manage accounts” shortcut later.

## Hosted apps in the first release

- Join `connectors.catalog` (name, description, category, logo) to
  `connectors.list` with `ConnectorOwner.account()` by slug. Preserve unknown
  connected slugs and distinguish missing status from disconnected. Show
  enabled, connected and action-needed states separately.
- Open details for `connectors.accounts` by connector and `connectors.tools`
  by slug. Show aliases, tool facets and hints, plus effective access from
  `connectors.policy.get`. Keep tool and connector switches read-only.
  A partial failure should leave the remaining details usable.
- Offer explicit `connectors.connect` for one slug with account owner and
  optional alias. For repair send `reconnect=true` and the selected
  `connection_id`. If identity is ambiguous or the gateway lacks targeted
  repair, disable that action. Never guess from a display name.
- Later, rename via `connectors.accounts.rename` with ID and alias. Require
  confirmation naming the account and cross-session impact before
  `connectors.accounts.remove`. Refresh after either action. On timeout
  reconcile with the server before offering another attempt.

### Availability and identity

At the [pinned gateway implementation](https://github.com/NousResearch/hermes-agent/blob/2b95d3b9ea71bc3b8620ce4f4ab0ee486dcae4b5/tui_gateway/methods_connectors.py#L198-L249),
a closed gate returns `available=false`. Without a Nous token the list can be
available and empty. Keep the catalog discoverable in that case.
`_ACCOUNT_CREATES_GUEST` permits account connect to create a guest identity.
Explain this before first connect. Never probe availability by connecting.
Reading the list and polling must remain passive.

Extend `ConnectorParser.mapRpcError` and `ConnectorError` to preserve known
`ConnectorErrorReason` values before generic numeric fallbacks such as 5034.
Use `NEEDS_NOUS_AUTH` to request Nous sign-in on Hermes, then refresh.
For `CONNECTORS_UNAVAILABLE` disable hosted actions only. For method missing
(-32601) explain the gateway version limitation. Map `ALIAS_TAKEN` to the alias
field, `CONNECTION_NOT_FOUND` to reload, and ownership loss to stopping the
operation. Offer retry for transient reads. Never display raw server errors.

## Returning from the browser

1. Reuse the operation snapshot handling in `ChatConnectionOperationDelegate.kt`
   and the respond/wake wiring in `ChatViewModel.kt` through a shared controller.
   Render the returned or resumed operation as a card in Settings. Check owner,
   operation ID and current server/profile before accepting updates. Send
   `connection.respond` only for an explicit answer to a pending prompt.
2. Open the gateway-provided authorization link in the browser after a tap.
   Keep the operation ID scoped to the current identity across recreation.
   Never store authorization URLs, codes or tokens in navigation or logs.
3. The manifest currently has no `hermes://connections/done` handler. Ship
   manual return first with “Return to Homie” and “Check status”. On resume
   or manual check, wake the pending operation via `connectors.operation.wake`
   and read `connectors.operation.status` with the same account owner and ID.
   A future URI handler should only trigger that check. Ignore unsolicited
   returns and never take success or an operation ID from a URI.
4. Poll with bounded backoff while visible. On timeout keep manual check
   available. Stop on terminal state, logout or identity change. Refresh the
   account list on success. Offer explicit restart for expired or unknown
   operations. Never resend connect automatically after a lost response.

## Data ownership and later controls

Add an account repository alongside the session API in `ConnectorRepository.kt`.
Share strict parsing helpers in `ConnectorParser.kt`, with separate parsers
for account operations, catalog, accounts, tools and policy layers.
A screen-scoped `ConnectorsViewModel` should discard stale responses on local
connection, member or active server-profile change, including after reconnect.

Use typed `HermesWsClient.call` descriptors and register additions in
`RpcMethod.kt` and `RpcMethods.all`. The [contract snapshot](../../app/src/test/resources/gateway-contract/openrpc.json)
already includes rename and the optional connect fields missing in
`Connectors.kt`. Use `ProfileParams` for profile-only requests where compatible.
Leave profile unset for `WsProfileParams.decorate` to inject
`AuthManager.activeProfileId` on scoped methods. Audit `WsMethods.kt` for new
methods and existing status, wake and respond calls, which are absent from
the scoped set. Verify account routing on a non-default profile before enabling
writes. Preserve session routing and never substitute the local connection ID.

**Policy.** Small screens make the impact of an access change easy to miss.
Show effective access and org, role and member restrictions first. Later allow
only member changes via `connectors.policy.set`, one connector or selected
tools at a time, with the current member layer’s `expected_revision`.
Verify the initial revision rule for a missing member layer before editing.
Lock inherited restrictions. On `POLICY_CONFLICT` reload, show the new
effective state and require a fresh choice. Re-read effective access after save.

**MCP.** Start with `mcp.servers.list` for configuration and
`mcp.servers.status` for runtime health. Redact secrets and command arguments.
Only status has a Homie descriptor today. Defer `mcp.servers.test` until
process/network side effects are clear. Defer `mcp.servers.add` and
`mcp.servers.remove` until users can review execution and disruption risks.
`mcp.servers.set_api_key` needs protected transport and secret handling.
For `mcp.servers.oauth.start`, verify where the redirect lands before opening
the browser. Use `mcp.servers.oauth.poll` for completion,
`mcp.servers.oauth.callback` only for a supported client redirect and
`mcp.servers.oauth.cancel` on cancellation. Keep this flow separate from hosted auth.

## Delivery after approval

Estimates are engineering days for one Android developer including focused tests,
assuming a compatible test gateway. Server work is excluded.

| Phase | Files and verification | Days |
| --- | --- | --- |
| 1. Hosted reads | SettingsScreen.kt, SettingsSubPages.kt, NavigationKeys.kt, ScreenRegistry.kt, new ConnectorsScreen.kt and ConnectorsViewModel.kt, repository and parsers. Test both home paths, partial results and profile switches. | 3–4 |
| 2. Hosted connect and repair (v1) | Connectors.kt, WsMethods.kt, RpcMethod.kt, shared operation controller and chat delegate. Test two aliases, missed return, process recreation, stale replies and session regressions. | 3–5 |
| 3. MCP inventory | New McpServers.kt, McpRepository.kt and MCP section, registry updates. Test redaction and configured but stopped servers. | 2–3 |
| 4. Optional hosted edits | Account and policy details, repository and contract types. Test removal cancellation, inherited denies and concurrent edits. | 3–5 |
| 5. Optional MCP writes | MCP repository, editor and OAuth controller. Validate redirect, cancellation and credential handling on device. | 5–8 |

## Decisions for Thomas

1. Is hosted connect and repair enough for v1, or must MCP inventory ship alongside it?
2. Should guest creation require a separate confirmation, or is disclosure on Connect sufficient?
3. Which gateway versions and Nous account types can we use to verify multi-account repair and managed policy?
4. Should member policy editing stay on desktop even after mobile account management ships?
