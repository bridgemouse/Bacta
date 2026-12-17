# Bacta — Current State & Roadmap

> **Issue tracking:** Discrete bugs and polish items are tracked as [GitHub Issues](https://github.com/bridgemouse/Bacta/issues). Labels: `bug`, `enhancement`, `polish`, plus gating labels `blocked`/`needs-design`/`needs-human-decision` (filtered out of `bacta-headless`'s queue). File issues with the `/bacta-issues` skill — it converts freeform notes into triage-gated issues ready for `bacta-headless` to pick up. Review and merge the resulting PRs with the `/bacta-pr-review` skill — codifies the fresh-context `/code-review`-per-PR + fix-confirmed-bugs-in-branch pattern that caught real bugs in ~2/3 of the first PR backlog. This roadmap covers milestones and section-level progress only.

## Feature Inventory

> This section was originally written Jun 16, 2026 and has been extended in place as
> features shipped (Nutrition, multi-device wearables, the accessibility/security/logging
> sweep of Aug 2026) rather than rewritten — entries below carry their own dates. Treat any
> undated claim as of the original Jun 16 baseline; open questions about current state are
> more reliably answered by `git log` or GitHub Issues than by this doc's age.

### Complete and Live

**App shell and navigation:**
- `AppShell.tsx` — fixed iOS viewport shell with global texture overlay
- `TopBar.tsx` — home and section modes; MX-4 ONLINE indicator
- `BottomBar.tsx` — Ask MX-4 button, Overview/Trends toggle, nav circle; always MX-4 cyan
- `BottomSheet.tsx` — All Systems nav sheet with 2-column channel grid
- `AskSheet.tsx` — Ask MX-4 sheet: greeting, suggested prompts, input bar; full-width assistant messages with left accent line; real-time tool activity indicators (Jun 17)
- `Sheet.tsx` — shared animated bottom-sheet wrapper
- Tab toggle state via `TabContext` — persists Overview/Trends per app session, resets on section change

**Home section:**
- Overview: MX4Briefing + SystemCard 2×2 grid (Recovery/Training live, Sleep live; Nutrition/BloodWork/DailyLog as PendingCards)
- Trends: cross-channel TrendRow week view (Recovery, HRV, Sleep, Training Load, Intensity)
- Live data via `useHomeData` hook

**Recovery section:**
- Overview: gauge (Recovery Score), HRV HeadlineCard, vitals 2×2 (RHR/Stress/SpO2/Respiration), HealthStatusTile for overnight vitals, Sleep Stress card (added Jun 11)
- Trends: 8 TrendRow rows including Sleep Stress and Recovery Time
- Live data via `useRecoveryData` hook

**Sleep section:**
- Overview: Sleep Score gauge, duration display, SleepDepth topographic chart, StageDistribution + StageLegend, SpO2/Respiration tiles
- Trends: duration Bars7, Sleep Score TrendRow, SpO2/Stress trend rows
- Live data via `useSleepData` hook

**Training section (v3 layout):**
- Overview: Training Status banner, VO2max/Fitness Age headline, Load Ratio card with range slider (optimal band 0.8–1.3, position dot), Intensity bar, ZoneDistribution, Activity log with LogEntry per activity
- LogEntry expand panel: Training Effect bars, HR zone distribution, Running Dynamics grid (Cadence/Stride/Vert Osc/GCT) — all four dynamics tiles have tappable info overlays (added Jun 12)
- Trends: Intensity bars, Training Load, VO2max, ACWR trend rows; Fitness Age annotation with achievable goal target (added Jun 11)
- Bars7 day labels computed dynamically from today — last bar always shows current day (fixed Jun 12)
- Live data via `useTrainingData` hook

**Data pipeline:**
- `garmin_poller.py` — nightly 3AM via `bacta-garmin.timer` systemd unit
- `garmin_ingest.py` — historical import script
- All current API endpoints live and tested
- Database current through today (~4,500 snapshots, ~64 activities)
- Body battery metrics renamed from max/min to charged/drained (database migration Jun 11)

**MX-4 system — Phase 1 complete (Jun 14, 2026):**
- `app_settings`, `mx4_briefings`, `mx4_chat_messages` DB tables — schema + auto-migration via `initSettings()`
- `server/lib/settings.ts` — pure DB helpers (`getSetting`/`setSetting`/`initSettings`) with 7 defaults (google, gemini-3.5-flash-lite, 04:00, etc.)
- `server/api/settings.ts` — `GET /api/settings` (API key masked), `GET /api/settings/models` (the models each provider offers, shared by the web and Android pickers; 2026-11-08), `PUT /api/settings/:key`, `POST /api/settings/test-connection`
- `server/lib/ai/provider.ts` — Vercel AI SDK wrapper, reads settings at call time, supports google/anthropic/openai
- `server/lib/ai/tools.ts` — 5 MX-4 tools: `queryDb`, `readAllWikiPages`, `writeWikiPage`, `listWikiPages`, `archiveWikiPage` (`readVault` removed Jun 16)
- `SettingsPage.tsx` — settings UI; accessible from NavSheet under SYSTEM divider
- `mx4/system-prompt.md` — rewritten Jun 11, 2026 (replaced AZI-3 fabrication with correct identity)
- `server/api/mx4.ts` — `POST /api/mx4/run` signal endpoint live
- **Superseded:** `mx4/orchestrator.py` (Python/`claude -p` approach) replaced by TypeScript/Vercel AI SDK pipeline

**MX-4 system — Phase 2 complete (Jun 14, 2026):**
- `server/lib/ai/sections.ts` — metric definitions per section with corrected Garmin schema names
- `server/lib/ai/wiki.ts` — sync wiki utilities (read all pages, write page, list with sizes); reset functions for data management
- `server/lib/ai/wrap.ts` — post-session wiki maintenance: oversized page detection → AI synthesis → archive + rewrite
- `server/lib/ai/orchestrator.ts` — two-step pipeline: `generateText` with all 6 tools → `generateObject` for structured briefing JSON; writes to `mx4_briefings` table; triggered via `POST /api/mx4/run`
- `server/lib/ai/chat.ts` — `loadChatHistory(sessionId)` → `CoreMessage[]` for chat context
- `server/api/mx4.ts` — `GET /api/chat/:sessionId` (history), `POST /api/chat` (SSE streaming with all 6 tools available)
- `client/src/hooks/useChat.ts` — session state, streaming fetch via `ReadableStream`, history restore on open
- `AskSheet.tsx` — live chat UI: user/MX-4 message bubbles, streaming token-by-token rendering, date-based session IDs, history persists across opens; error event on empty stream
- Section pages (Recovery, Sleep, Training) wired to `useBriefing` hook — live `MX4Briefing` data replaces stubs
- `node-cron` scheduler in `server/index.ts` — nightly run at configured time (default 04:00)
- `mx4/wiki/` — wiki directory initialized; pages written by MX-4 on first orchestrator run

**MX-4 system — Phase 3 complete (Jun 15, 2026):**
- **Orchestrator first run executed** — all 3 sections (recovery, sleep, training) producing live briefings with real Garmin data
- `mx4/HEARTBEAT.md` created — standing orders injected on every orchestrator run and every chat turn
- `mx4/system-prompt.md` rewritten — voice-register examples, explicit output format spec (summary + body fields), removed clinical checklist
- `server/lib/ai/sections.ts` rewritten — directive prompts, both `summary` (3–5 prose sentences for card) and `body` (structured markdown for FULL ANALYSIS) fields
- `BriefingResult` schema: `summary` field added — cards show summary by default, body only in FULL ANALYSIS
- `POST /api/mx4/chat/seed` — seeds assistant message directly into chat session (used by FULL ANALYSIS flow)
- `AskSheetContext` — React context so deep components (MX4Card) can open AskSheet without prop drilling
- FULL ANALYSIS › button on `MX4Briefing` — seeds briefing body into chat, opens AskSheet
- `AskSheet` — ReactMarkdown rendering for assistant messages; reloads history on open to catch seeded messages; SYNC WIKI › pill (now a seeded custom skill, not hardcoded)
- Message compression — `compressSessionIfNeeded()` runs before chat, summarizes oldest messages when threshold exceeded
- `SettingsPage.tsx` — compression threshold row added to MX-4 INTELLIGENCE rail; DATA MANAGEMENT rail with 3 protected clear actions (chat history, wiki patterns, full wiki)
- `server/lib/ai/tools.ts` — `queryDb` tool description enriched with full metric name vocabulary
- `client/src/pages/HomePage.tsx` — MX4Briefing wired to `useBriefing('home')` live data
- `server/lib/ai/sections.ts` — `home` section added (Jun 15); queries `mx4_briefings` for cross-channel synthesis; runs last so recovery/sleep/training briefings are available
- `server/lib/ai/tools.ts` — `mx4_briefings` table added to `queryDb` description so MX-4 can query his own completed briefings
- `docs/VAULT_SETUP.md` — NFS mount runbook for LXC 106 → LXC 109

**MX-4 system — Phase 4 complete (Jun 16, 2026):**
- **Custom Skills** — `mx4_custom_skills` JSON array in `app_settings`; SYNC WIKI seeded as default; `GET /api/settings/custom-skills`; CUSTOM SKILLS rail in Settings (add/delete user skills; all skills incl. SYNC WIKI editable via inline form showing label+prompt; SYNC WIKI not deletable but shows prompt as guidance template); AskSheet carousel (3 per swipeable page, page dots when >3); iOS zoom fix (fontSize 16 on all inputs)
- **Vault Integration** — `@modelcontextprotocol/sdk` MCP client singleton in `server/lib/ai/vaultClient.ts`; 4 tools: `search_wiki`, `read_wiki_page`, `list_wiki_pages`, `get_wiki_index`; `vault_enabled`/`vault_url` settings; VAULT rail in Settings (toggle, URL input, TEST CONNECTION with domain/page count); vault tools merged conditionally into orchestrator + chat; `readVault` filesystem tool removed
- **Tech debt cleared** — `MX4Card`/`MX4Insight` stub deleted; ARCHITECTURE.md briefing pipeline notes updated; `mx4/sections.py` and `mx4/orchestrator.py` marked deprecated
- **Home body battery fix** — Recovery tile now reads `body_battery_current ?? body_battery_wake ?? 74`; was showing start-of-day wake value instead of live intraday reading

**MX-4 system — Chat UX complete (Jun 17, 2026):**
- `server/api/mx4.ts` — `toolLabel()` function: Star Wars-themed real-time droid comms labels per tool/args (metric name from SQL, query for research/vault, page name for wiki writes); chat SSE loop switched `textStream` → `fullStream`, emits `{"tool":"LABEL"}` on tool-call events
- `server/api/mx4.ts` — `categorizeError()` function: four-branch error categorization (unconfigured provider, rate limit, timeout, generic fallback); both the catch block and the empty-response path route through it
- `client/src/hooks/useChat.ts` — `toolCalls: string[]` state; parses tool SSE events, keeps last 3, clears on first text delta and in `finally`; SSE error branch passes server string through to UI; outer catch shows connection-drop guidance
- `AskSheet.tsx` — full-width assistant message layout (left accent line, no bubble, matches Claude Desktop); tool indicator rows stack above content while streaming, blink on active row
- `client/src/hooks/useChat.ts` — `loadMessages` crash fix: `r.ok ? r.json() : []` guard + `Array.isArray(msgs)` check prevents crash on 401 response body
- Branch: `mx4-tweaks`, PR: https://github.com/bridgemouse/Bacta/pull/new/mx4-tweaks

**Codebase cleanup (Jun 18, 2026):**
- Depersonalized all hardcoded user references across server source, AI docs, and public docs — repo is public and should not assume a named user
- Refactored duplicate/stale hardcoded lists: `VALID_LOGOS` now single export in `settings.ts`; `VALID_RUN_SECTIONS` derives from `SECTIONS.map()`; phantom metrics removed from `VALID_METRICS` in `garmin.ts`; metric list removed from `queryDb` tool description (MX-4 now uses `SELECT DISTINCT` for discovery)
- Removed hardcoded metric list from `mx4/system-prompt.md` (same self-discovery pattern)
- Added `## Chat` section to `mx4/system-prompt.md` — MX-4 now knows conversational replies are proportional and non-repetitive; tool use unconstrained; briefing structure reserved for briefings

**MX-4 chat engagement (Jun 23, 2026):**
- Rewrote `## Chat` section in `mx4/system-prompt.md` — original was all restraint rules; MX-4 was responding "Noted" to conversational observations
- Added positive engagement mandate: ban on "Noted", curiosity applies in chat, corroborate/contradict data, use DB as background awareness not a report dump
- Added concrete good/bad examples (same mechanism as the Voice register examples — models follow examples more reliably than prose rules)
- Completed depersonalization of `mx4/system-prompt.md`: all "Ethan" references replaced with "the user"; personal context (name, profile, goals) belongs in HEARTBEAT.md (gitignored)

**MX-4 voice guardrails + context injection (Jun 23, 2026):**
- Created `docs/MX4_DROID_VOICE.md` — canonical speech patterns grounded in verbatim TC-99 (*Masters of Evil*) and Two-Boots (*Maul: Shadow Lords*) quotes; 10 modeled MX-4 scenarios covering direct opinion, Two-Boots deference, TC-99 unprompted surfacing, dry acknowledgment, protocol transparency
- `server/lib/ai/prompt.ts` — now injects `mx4_personal_identity_record.md` and `MX4_DROID_VOICE.md` alongside `MX4_REFERENCE.md` on every run (briefings + chat); Gemini 1M context window makes this essentially free
- `mx4/system-prompt.md` — 4 rounds of voice tightening: direct address ("speak to the person, not about their system"), opinion framing ("That's not a good idea" over protocol citations), Two-Boots deference examples ("Your call"), TC-99 unprompted surfacing, expanded banned phrase list, chat output format clarified (no JSON, no ## headers, no summary/body labels)
- Stale `mx4/wiki/reference/MX4_REFERENCE.md` removed — redundant with authoritative injection, was feeding contradictory stale table names as low-trust wiki content
- Wiki pattern pages cleared via Settings — breaks the adjective-drift feedback loop; MX-4 rebuilds pages under new voice guardrails on next briefing run

**MX4_REFERENCE.md table name fix (Jun 23, 2026):**
- `MX4_REFERENCE.md` still referenced `garmin_snapshots`, `garmin_activities`, `garmin_activity_legs` — not updated during the multi-device table rename
- Since this doc is injected into MX-4's system prompt every run, he generated SQL against non-existent tables; Recovery and Home briefings reported "Biometric Database Inaccessible"
- Fixed all 5 stale references to `health_snapshots`, `health_activities`, `health_activity_legs`
- Root cause: `queryDb` swallows SQLite errors silently (by design, to avoid schema leakage) — so MX-4 gets a generic failure and assumes the DB is down

**Tests:**
- 1,045 tests passing (558 server + 487 client, last verified 2026-11-03; was 975 at the Aug 7 accessibility/security/logging sweep, PRs #203–227)
- Coverage: all page components, all viz components, all hooks (server-mocked), all API routes, settings CRUD, AI provider, MX-4 tools, chat API, wiki module, orchestrator, wrap session, message compression, vault client, custom skills API, toolLabel (13 cases), categorizeError (7 cases), useChat SSE parsing (5 cases), full Nutrition backend/frontend/food_variants model, 6-provider multi-device integration layer

> `POST /api/poll/force` and the MX-4 nightly cron were both previously listed here as
> unverified. `check_signal.py` no longer exists — the poll-force endpoint runs the
> poller directly via `spawn('python3', [garmin_poller.py])` (`server/api/poll.ts:10-12`)
> — and `app_logs` confirms the nightly orchestrator run has completed reliably every
> day since at least 2026-07-29. Both moved off this list.

### Placeholder / Calibrating

- **Blood Work** (`BloodWorkPage.tsx`) — `SectionShell`; `blood_work` table exists but empty
- **Daily Log** (`DailyLogPage.tsx`) — `SectionShell`; `manual_inputs` table exists but empty and no input UI

---

## Immediate Priorities

1. **v1.0 release-readiness sweep — DONE (2026-06-17).** Executed on branch `e2e-release-sweep`; report at `docs/release-test/findings-2026-06-17.md`. Shipped: app auth (PIN→token), read-only `queryDb`, prompt-injection defense, helmet/CSP + input validation + rate limits, the provider-agnostic `research` tool, `docs/MX4_REFERENCE.md` (injected), DB backup+restore, failure notifications, the `recovery_time_h` unit fix, and data cleanup. MX-4 verified end-to-end (grounded briefings, vault use, real research citations, zero persona hard-fails).
2. **Multi-device integration — DONE (2026-06-28, PR #6 merged to main).** Plans 1–3 complete: table migrations, 6-provider OAuth/API-key integration layer, Settings UI (CONNECTED DEVICES + DATA PRIORITY rails), source badges on Recovery + Sleep, Garmin as full peer. 445 tests. See below for full detail. **Caveat found in the 2026-07-07 codebase audit, closed 2026-07-09:** "DONE" covered the integration layer and manual-sync UI, not full automation or data correctness. Connected providers other than Garmin had no background sync at all — the dead `scripts/health_poller.py` dispatcher this was meant to run through was never wired to any timer/cron (issue #81, PR #106: an in-process hourly scheduler in `server/lib/providerSync.ts` now calls `runSync()` directly for each enabled provider, and `health_poller.py` was removed; review caught and fixed a missing in-flight guard — a hung provider API call, with no fetch timeout anywhere in the integration layer, could let the next cron tick start an overlapping second sync pass). Oura/Whoop/Polar/Withings also wrote sleep/SpO2/respiration metrics under names the client never reads, making that data permanently invisible (issue #83, PR #104: providers now write under the Garmin-derived metric vocabulary).
3. **Post-sweep infrastructure runbook (operator-executed)** — `docs/SECURITY.md` §4 + `docs/OPERATIONS.md` §1. Includes the PHI git-history scrub + force-push, firewall/Tailscale, encryption at rest, systemd hardening, vault-MCP lockdown, TLS, and installing the backup timer + off-box copy. *(Runner hardening is moot — self-hosted runner decommissioned 2026-06-17; CI now runs on GitHub cloud runners only; `docs/SECURITY.md` §4.8 marked resolved.)* **Status 2026-11-03:** the backup timer is now installed (03:30 EST daily, keeps 14) and a restore was verified (integrity ok, table counts match live — Android foundation Task 3, 2026-11-02). Backups are still on-box only (an off-box copy is open), and `ufw`/Tailscale are still not installed on LXC 109.
4. **Tag v1.1.0 — DONE (2026-11-02).** `v1.1.0` is tagged on `7e767e8` (the version bump to 1.1.0 and `GET /api/version`, PR #230) and published as a GitHub release.
5. **LogEntry Phase C — DONE.** The activity log expand panel (Training Effect bars, HR zone distribution, Running Dynamics grid, multi-sport per-leg breakdown) is implemented in `LogEntry.tsx`; `hasContent` is computed dynamically from whichever fields the activity actually has, not gated behind a static flag.
6. **Autonomous headless development — DONE (2026-06-29 to 2026-07-01, `bacta-headless` skill).** Three sessions produced 14 PRs (#22–#35); all reviewed with `/code-review` at high effort and merged to `main` on 2026-07-01. Fixes shipped: Body Battery stale-after-sync (extended to Sleep/Training tiles too), briefing-regen stale-polling and `FAILED`-state feedback, `\N` escape-sequence normalization + empty-`## DIRECTIVE` fallback in Full Analysis, vault-unreachable chat resilience (plus a retry-on-reconnect fix found in review), Full Analysis UTC-midnight session mismatch (root-caused to a duplicated `chat-${date}` formula, now a shared `getChatSessionId()` helper), configurable automatic background Garmin sync (`server/lib/garminSync.ts`, 15min–24h via Settings — a cron-expression bug for the 2h/4h options was caught and fixed in review), 7-day cumulative sleep debt, in-app log viewer (`app_logs` table + Settings → Diagnostics → Logs), a toast notification system for previously-silent sync/AI-provider failures (a stale-error-on-409 bug caught and fixed in review), sleep score inside the Home ring dial, crossfade animation on metric-value refresh (`FadeValue` primitive), and swipe-down-to-dismiss on bottom sheets (a stale-drag-offset bug caught and fixed in review). Review also caught and fixed a stale-timer race in the refresh-retry flow (#10/PR #28) not directly tied to its own stated fix. See `docs/ROADMAP.md` git history or PR #22–#35 descriptions for full detail per-fix.
7. **Second headless batch — DONE (2026-07-01 to 2026-07-02, issues #37–#43, PRs #36 + #44–#50).** All 8 reviewed with `/bacta-pr-review` and merged to `main` on 2026-07-02. Issue #21 (light sleep vs Garmin Connect mismatch), previously triaged-and-skipped for lack of a repro, turned out to be a real bug: `sleepLevels[].startGMT/endGMT` have no timezone suffix despite the name, so `new Date()` parsed them as server-local time — fixed by parsing explicitly as UTC (PR #36). Also shipped: same-day activity context in MX-4 briefing prompts (review caught the fix itself using UTC-not-local "today", which would've silently dropped evening activities — the exact bug the PR existed to fix), a real training-status freshness sub-label replacing the dead "Block 4 of 8" stub, compact-card overlay truncation fix on Recovery's RHR/Stress pair, View Transitions + a session data cache for pop-in-free section navigation (review caught a missing `flushSync` that would've silently no-op'd the crossfade, plus a test-isolation gap only visible after combining with an already-merged PR), a staged progress bar for refresh-all MX-4 regeneration, 17 new per-activity Garmin fields via an idempotent column migration, and collapsible Settings groups defaulting to collapsed (review caught an unrelated, undisclosed regression bundled into the diff — two API-key inputs defaulting to plaintext instead of masked, and the custom-skills add-form defaulting open).
8. **Silent-failure sweep — DONE (2026-07-08, issues #63, #65–#72 from the 2026-07-07 codebase audit, PRs #86–#94).** Reviewed and merged to `main`. Closes a cluster of "caught but never logged" gaps found in the audit: orchestrator + chat vault-tool failures, poll/force-sync and provider-sync and OAuth-callback failures, chat compression failures, sleep-hypnogram parse/shape failures, and nightly-cron failures now all write to `app_logs` instead of `console.error`-only or silent swallowing; `/api/garmin/activities?days=` also got a missing lower-bound clamp (`days=-5` no longer silently returns empty). Each PR is TDD (RED commit shows the pre-fix failing test) with full suite + typecheck green.
9. **Remaining audit backlog cleared — DONE (2026-07-09, issues #73–79, #81–85 from the 2026-07-07 audit, PRs #95–#108).** Two `bacta-headless` runs produced all 14 PRs; a full `/bacta-pr-review` session reviewed and merged every one to `main` same-day. 12 merged clean; review found and fixed real bugs in 2: **#99** (`useSyncState.ts`) — retrying a sync within the 3s post-error idle-reset window left the old timer armed, so it could silently reset an in-flight retry back to idle; **#106** (`server/lib/providerSync.ts`) — see item 2 above for the in-flight-guard fix, plus 4 stale poller.py docstrings (oura/polar/whoop/withings) that PR's own deletion of `health_poller.py` would have orphaned, fixed in the same pass. Also closed: issue #37 (MX-4 briefing pop-in on first section visit — root-caused via real iOS device testing to a data-loading layout jump, fixed with `prefetchBriefing()` cache-warming from Home + a `valueFadeIn` fallback for Home's own first load, PR #103) and issue #82 (second stale duplicate Garmin script found — `scripts/providers/garmin/poller.py` — removed; a related duplicate, `scripts/providers/garmin/ingest.py`, was found during that review and filed separately as issue #109). Main: 312 server + 272 client tests, 0 open PRs.
10. **Accessibility/security/logging sweep — DONE (2026-08-07, issues #183–202, PRs #203–227).** 25 PRs across three headless batches, reviewed and merged same-day via `/bacta-pr-review`. Security: SSRF redirect-bypass + DNS-rebinding fix in the `research` tool (DNS-pinned custom `undici.Agent`, redirects re-validated per hop), timing-safe comparison for `BACTA_INTERNAL_TOKEN`. Accessibility: `Sheet` now manages focus on open/close and marks the background `inert`; accessible labels added to the `AuthGate` PIN input, `HealthStatusTile`'s status dot, and placeholder-only inputs across Security/Nutrition; clickable divs made keyboard-reachable across `LogEntry`/`NutritionOverview`/`SettingsPage`. Logging: all 9 Nutrition API route catch blocks, wiki-sync failures, and app crashes (new `ErrorBoundary` → `POST /api/logs`) now write to `app_logs` instead of console-only or silent swallowing; unrecognized chat SSE payload shapes are logged instead of dropped. Correctness/perf: `GET /api/nutrition/foods` batched from N+1 to 2 queries, a missing `health_snapshots(metric, date)` index added, Sleep's hypnogram fetch folded into the existing parallel data-load batch, OFF import no longer aborts the whole batch on one bad line, `garmin_ingest.py` brought back in sync with `garmin_poller.py`'s activity fields, OAuth token/stored-blob shapes and MX-4 briefing JSON shape now validated before use. Review caught and fixed one real bug in-branch: `HealthStatusTile`'s status dot hardcoded `aria-label="Elevated"` for any flagged reading, which is wrong for SpO2/Respiration where "flagged" means low or two-sided (PR #214). Main: 975 tests, 0 open PRs, 1 open issue (#173, blocked).

11. **Status check and direction change — 2026-11-02.** After a ~12-week gap: code healthy (975 tests, both type checks clean, 0 open PRs, 1 open blocked issue #173), Garmin poller ran nightly with data current to Nov 1. **MX-4 has been offline since Aug 11:** the Google AI Studio prepaid credits are depleted (every nightly run fails; errors logged from Sep 1), and `gemini-2.5-flash` was scheduled for retirement around Oct 16 (secondary sources — confirm on Google's page) so renewing credits alone may not revive him. The owner is staying on Gemini and has deferred renewal. **Direction change:** a native Android client (Kotlin + Jetpack Compose) will replace the PWA as the daily UI; the server stays on LXC 109. Design spec `docs/superpowers/specs/2026-11-02-android-native-app-design.md`; implementation plan `docs/superpowers/plans/2026-11-02-android-foundation.md` (phases A–D). The Health Connect exploration comes after Milestone 1 (app parity with the PWA, Nutrition excluded). **Progress 2026-11-02/03:** the Android foundation plan (Tasks 0–10) is complete — `GET /api/version`, nightly backups, `v1.1.0`, `scripts/android-build.sh`, a Hello World Compose app (AGP 9.5.0, Kotlin 2.4.21, minSdk 34, target 37) running on the owner's Galaxy Z Fold 8 Ultra, Android CI, and signed tag-driven releases. The release channel is **Firebase App Distribution** (plan `docs/superpowers/plans/2026-11-03-firebase-app-distribution.md`, PRs #234–237): email invite, App Tester install and an over-the-top update were verified on the Fold; GitHub Releases is the permanent archive; runbook in `docs/OPERATIONS.md` §9. **Phase E1 built 2026-11-03/04** (plan `docs/superpowers/plans/2026-11-03-android-first-build.md`, PRs #239–245): design system and reusable card templates, Retrofit/Keystore network layer, repositories and domain rules, Navigation 3 shell with start gates, PIN login, and Home and Recovery with Overview/Trends tabs, on real data only (no stub fallbacks); 133 unit tests. Awaiting the owner's tag `android-v0.1.0` and the on-device check (plan Task 10). **Phase E2 built 2026-11-04/05** (plan `docs/superpowers/plans/2026-11-04-android-e2-sleep-training-settings.md`, PRs #256–261): string resources, locale-aware formatters, threshold tables and a metric catalog (no hardcoded UI text, ratchet-tested), Sleep (score from Garmin's bands, stage breakdown, hypnogram, debt, architecture), Training (Garmin's own load range and ratio, zones, weekly intensity against the user's goal, daily tiles with rings only where a goal exists, activity log, eight trend sections), and Settings, About and Logs (write-only masked secrets, validators mirroring the server, PIN change, targets); ~294 unit tests. **On-device check done 2026-11-05** (v0.2.0 on the Fold, real data): all five screens load; six layout/data defects found and fixed in PR #263 (bar-chart labels, meter header wrap, rounded-to-zero delta arrow, VO₂ decimal, UTC log times, half-open nav sheet), shipping as `android-v0.2.1`. The development rules are recorded in `docs/ANDROID.md`. **Update 2026-11-08 → 2026-12-16.** MX-4 is back online: the owner added Gemini credits on Nov 8, the model list is now served by `GET /api/settings/models` for both the web and Android pickers (PR #270), the default is the cheapest current Flash, `gemini-3.5-flash-lite` (PR #272; deprecated `gemini-2.5-flash`/`-pro` fall back to it at runtime), and the live briefing and chat models were switched to it on Dec 16 (2.5 retired Dec 1). Briefings are being written each morning again. Android shipped polish passes A, C and D (rounded card corners, dead-space and layout fixes, load ratio, intensity split, zones, steps chart, expandable activities, an honest MX-4 status, FULL ANALYSIS, icons, explanations, two-column layout on wide screens), an optional card hint mark with a **Settings → Display** switch (PRs #273–#276, incl. a fix for the switch showing the default while the saved value was off), and a fitness-age comparison on the Training card ("N yrs younger/older than you", from Garmin's own `chronologicalAge`, stored by the poller as `chronological_age` and backfilled; PR #277). Releases `android-v0.2.2` … `android-v0.2.10` were pushed by the owner; 0.2.9/0.2.10 were checked on the Fold with real data, narrow and wide. **MX-4 chat (Ask MX-4, Phase E2b) built 2026-12-16** from the web sheet and the existing `/api/mx4/chat` endpoints: the dock's MX-4 circle opens a section-accented sheet with today's shared conversation (same `chat-<UTC date>` session as the web), streamed replies, tool-activity lines, suggested prompts and the owner's skill pills, and CLEAR VIEW; replies stream through a long-read-timeout call, a lost connection is shown as an error and never as MX-4's words. Awaiting the next tag and the on-device check. **Next:** distance-goal editor and in-app server editing, the Garmin Personal API session (deferred by the owner; the current poller works), and the owner-held items: the PHI/real-value history scrub for PR #259, `textMuted` contrast (#250) and a second off-box keystore copy. Optional: a `.debug` application id so dev and release apps can coexist (Firebase plan Task 6).

> ⚠️ **PHI in git (still requires the operator):** `mx4/wiki/` and `mx4/HEARTBEAT.md` are now untracked + gitignored, but they remain in history. Run the `git filter-repo` scrub + force-push from `docs/SECURITY.md` §4.1 before pushing to any shared remote, and rotate exposed secrets.

---

## Near-Term (Deferred with Clear Path)

### Nutrition Section

**Status: COMPLETE and LIVE — FROZEN as of 2026-11-02.** Only one food-log entry has ever been recorded (Jul 28) against 8,157 imported foods; the owner now logs food in MacroFactor, which syncs to Android Health Connect. The code stays in the repo and the PWA, but no further Nutrition features are planned and it is excluded from the Android app's first milestone; a read-only view fed by Health Connect is the later plan. The nightly `nutrition` MX-4 briefing still runs (and currently fails with the rest of MX-4). Custom-built nutrition tracker — not a third-party integration. Backend, frontend, and the USDA bulk import are all merged and running in production.

**Backend (Phases 1–8):** merged via PR #136. Schema (`foods`, `food_log_entries`, `nutrition_targets`; `macrofactor_snapshots` dropped — confirmed empty, superseded by these purpose-built tables since EAV can't represent multi-item-per-day logging), food search + custom-food save, food-log CRUD, targets + summary, a zero-filled trend endpoint, MX-4 orchestrator integration (`nutrition` in `SECTIONS`, `queryDb` schema description, `MX4_REFERENCE.md` Data Dictionary), and USDA FoodData Central / Open Food Facts bulk-import mapping + loader CLI (`scripts/nutrition/importFoods.ts --usda <path> --off <path>`).

**Frontend:** merged via PR #138 (Jul 15, 2026) — full 17-task build (Overview, Log Entry sheet, Edit Entry sheet, Targets sheet, Library with food/recipe creation). `nutrition` is in `client/src/theme.ts`'s `BUILT_SECTIONS`. Multiple headless-backlog rounds (Jul 17–19, PRs #149–158) landed perf and correctness fixes on top (debounced search, parallelized copy-meal, live-rescale bugs, etc.).

**Multi-serving model (`food_variants`):** merged via PR #169 (Jul 28, 2026), 13-task plan at `docs/superpowers/plans/2026-07-20-nutrition-food-variants-plan.md`. Replaces the old "one food = one locked unit" shape — `foods` is now identity-only, `food_variants` holds one row per servable unit (each with its own precomputed macros), and `food_log_entries`/`recipe_ingredients` reference `variant_id` with `quantity` meaning "count of that variant's serving." A follow-up display bug (meal-entry line misreading servings-count as a raw amount) was found via live Playwright verification and fixed same-day (commit `9407d1e`). Independently re-verified Jul 29: live DB has 8,157 foods / 22,972 variants (94.5% of foods have 1–4 variants, matching the design spec's projection), a real logged entry's stored macros check out exactly against its variant's per-serving values, and the full suite (902 tests) + both typechecks are clean. One stale test found during that audit (`tests/server/nutrition.test.ts`, still posting pre-migration `food_id`/`default_qty` fields) fixed in PR #170.

**Bulk import — USDA live, Open Food Facts deliberately skipped.** The USDA FoodData Central import (Foundation Foods + SR Legacy) has been run against the real production DB — this is no longer pending. **Open Food Facts' full global export was checked and rejected**: the JSONL dump is 12.46 GB compressed, likely 100+ GB uncompressed — LXC 109 only has a 20 GB disk and the loader isn't a streaming reader. The OFF code path stays built and tested but unexercised; revisit only if branded/packaged foods become a real gap.

**Open product decisions (`NUTRITION_PLAN.md` §7):** whether `home`'s cross-channel synthesis should include nutrition, meal-type vocabulary strictness, unit conversion, and micronutrient surfacing. None of these block current functionality.

### Blood Work Section

**Blocker:** Waiting on actual lab results.  
**Path:** Receive PDF lab report → parse markers → import to `blood_work` table → build `BloodWorkPage.tsx`.  
**DB ready:** `blood_work` table exists with `marker`, `value`, `unit`, `reference_range`, `source_file` columns.

### Daily Log Section

**Blocker:** No data source and no input UI.  
**Path:** Define what "daily log" means for this user (caffeine? mood? readiness? supplements?) → build input form (possibly in AskSheet or a dedicated input view) → wire to `manual_inputs` table → build `DailyLogPage.tsx`.  
**DB ready:** `manual_inputs` table has `readiness` (1–5), `caffeine_mg`, `supplements` columns.

### Multi-Device Wearables Integration

**Status: MERGED to `main` as PR #6 on 2026-06-28.** Plans 1–3 complete.

**Branch:** `feature/multi-device` — Plan 1 (Foundation) complete Jun 23, 2026.

**Plan 1 complete:**
- `garmin_snapshots` → `health_snapshots` (+ `source TEXT NOT NULL DEFAULT 'garmin'`, `UNIQUE(date, metric, source)`)
- `garmin_activities` → `health_activities` (composite PK `activity_id TEXT + source TEXT`)
- `garmin_activity_legs` → `health_activity_legs` (+ `source` column)
- Idempotent migrations in `server/db/migrate.ts` — existing Garmin data preserved
- All Python pollers updated to new table names; the canonical Garmin poller remains at `scripts/garmin_poller.py` (a `scripts/providers/garmin/poller.py` copy was attempted but left a stale, diverging fork — removed, see #82)
- `scripts/health_poller.py` dispatcher — built to run Garmin always + OAuth providers when enabled, but never wired to any timer/cron; removed 2026-07-09 (issue #81) in favor of an in-process scheduler (`server/lib/providerSync.ts`)
- `server/lib/integrations/shared/metricMap.ts` — canonical metric registry + `PROVIDER_LABELS`
- `server/lib/integrations/shared/sourceResolver.ts` — `resolveSource()` priority utility
- 329 tests passing

**Plan 2 Phase 1 (Strava + Hevy integration) — complete Jun 24, 2026, on `feature/multi-device`:**
- `server/lib/integrations/shared/encryption.ts` — AES-256-GCM encrypt/decrypt; key from `BACTA_ENCRYPTION_KEY`
- `server/lib/integrations/shared/types.ts` — `ProviderTokens`, `tokensExpired()`, `daysAgo()`, `toEpoch()`
- `server/lib/settings.ts` — `PROVIDERS` const, all 6 provider setting defaults + `base_url` + `source_priority`; `SECRET_SETTING_KEYS` expanded (tokens, secrets, oauth_state for all 6 providers)
- `server/api/settings.ts` — `ENCRYPTED_SETTING_KEYS` set; PUT handler encrypts client secrets + hevy_api_key at write
- `server/lib/integrations/strava/` — OAuth, token refresh, paginated activity fetch, `health_activities` + daily distance rollup writes
- `server/lib/integrations/hevy/` — API key auth, workout fetch, `health_activities` writes
- `server/api/integrations.ts` — unified router: `GET /status`, `GET /:provider/authorize`, `GET /:provider/callback` (CSRF state), `GET /:provider/status`, `POST /:provider/disconnect`, `POST /:provider/sync` (accepts internal token OR session cookie)
- `scripts/providers/strava/poller.py` + `scripts/providers/hevy/poller.py` — thin HTTP callers
- `BACTA_ENCRYPTION_KEY` + `BACTA_INTERNAL_TOKEN` generated and written to `/opt/bacta/.env`
- systemd `bacta-api.service` updated with `EnvironmentFile=/opt/bacta/.env`
- 363 tests passing (193 server + 170 client); zero type errors

**Plan 2 Phase 2 (Oura + Whoop) — complete Jun 24, 2026, on `feature/multi-device`:**
- `server/lib/integrations/oura/` — OAuth (HTTP Basic auth for tokens), token refresh, parallel fetch of sleep/readiness/activity; processor writes 11 metrics to `health_snapshots` (source=`'oura'`)
- `server/lib/integrations/whoop/` — OAuth v2 (form-body creds, hourly expiry), parallel fetch of recovery/sleep/workout; processor writes recovery + sleep snapshots + workout activities (source=`'whoop'`)
- `scripts/providers/oura/poller.py` + `scripts/providers/whoop/poller.py`
- `server/api/integrations.ts` extended: authorize/callback/runSync switches now handle oura + whoop
- 385 tests passing (215 server + 170 client); zero type errors

**Plan 2 Phase 3 (Polar + Withings) — complete Jun 24, 2026, on `feature/multi-device`:**
- `server/lib/integrations/polar/` — OAuth (HTTP Basic auth, long-lived tokens, XML user-registration at callback), parallel fetch of exercises/sleep/nightly-recharge; processor writes sleep metrics + nightly recharge + exercises (source=`'polar'`)
- `server/lib/integrations/withings/` — OAuth (non-standard `action=requesttoken` endpoint, wrapped `{status,body}` responses), measurement fetch (weight_kg, resting_hr, spo2); processor uses `value * 10^unit` formula (source=`'withings'`)
- `scripts/providers/polar/poller.py` + `scripts/providers/withings/poller.py`
- `server/api/integrations.ts` extended: all 3 switch statements now cover all 6 providers
- 407 tests passing (237 server + 170 client); zero type errors (Plan 2 baseline — 445 after Plan 3)

**Plan 3 (Settings UI + Source Attribution) — complete Jun 25–26, 2026, on `feature/multi-device`:**
- `client/src/components/ProviderCard.tsx` — new shared component; OAuth (Client ID + Secret) and API-key (single input) flows; connected/disconnected states; `syncStatus` union (`idle | syncing | synced | error`) with SYNC NOW / SYNCED ✓ / RETRY / amber-error states; DISCONNECT button; `noCredentials` prop for poller-managed providers
- `SettingsPage.tsx` — three new rails: INSTANCE (`base_url` text input, save-on-blur, SAVED indicator), CONNECTED DEVICES (one ProviderCard per provider — Garmin first with no credential form, Hevy uses API-key flow, others use OAuth), DATA PRIORITY (up/down reorder for `source_priority` JSON array with 7 providers)
- `server/api/integrations.ts` — Hevy connected-status fix; `isConnected()` helper; Garmin as full peer in PROVIDERS (sync fires poller detached, lastSync falls back to DB MAX(date)); `oauth_state` encrypted at write/decrypted at compare; `addToSourcePriority`/`removeFromSourcePriority` called on connect/disconnect
- `server/lib/settings.ts` — Garmin added to PROVIDERS with `garmin_enabled: 'true'` + `garmin_last_sync` defaults; `basicAuth()` extracted to `shared/types.ts`
- `server/api/garmin.ts` — `GET /api/garmin/sources` route; returns `{metric: source}` map
- `client/src/lib/garminApi.ts` — `fetchSources(): Promise<Record<string, string>>` helper
- `useRecoveryData` + `useSleepData` hooks — `sources: Record<string, string>` added; `fetchSources()` called in `Promise.all`
- `RecoveryPage.tsx` + `SleepPage.tsx` — file-local `SourceBadge` (amber pill, invisible for Garmin data); badges on HRV, RHR, Body Battery, Recovery Score, SpO₂, Respiration (Recovery); Sleep Score, Sleep HR, SpO₂ (Sleep)
- `server/index.ts` — `requireAuth` accepts `BACTA_INTERNAL_TOKEN` Bearer header; `trust proxy: 1` for NPM `X-Forwarded-For` (was silently 500ing MX-4 refresh)
- 445 tests passing (205 client + 240 server); zero type errors

**Providers:** Polar, Oura, Whoop, Withings, Strava, Hevy — all direct OAuth 2.0 (no intermediary). Fitbit skipped (API deprecated Sept 2026). Apple Health / Google Health Connect deferred to native app.

**Open Wearables** — deferred as optional upstream adapter, not a v1 dependency.

### Docker Support

**Scope:** Containerise the app so users can spin it up with a single `docker compose up`. Currently requires manual host setup (Node, Python, systemd). Docker would lower the barrier significantly for self-hosters.  
**Path:** Write `Dockerfile` for the Node server + client build → `docker-compose.yml` with volume mounts for `data/` and `mx4/` → document in self-hosting guide.  
**Note:** The Garmin poller is Python and runs on a cron/systemd schedule — either include it as a second container or document it as a sidecar.

---

## Sparse / Missing Metrics

| Metric | Current Rows | Issue | Remediation |
|---|---|---|---|
| `vo2max` | 11 | Only updates when a GPS running activity with sufficient exertion is recorded | Keep training consistently; nothing to fix in code |
| `spo2_avg` | 11 | Requires all-day pulse oximetry enabled | Device setting / battery tradeoff decision |
| `sleep_spo2` | 10 | Same device requirement as `spo2_avg` | Same as above |
| `endurance_score` | 0 | Not returned by Garmin for this device/plan level | May not be available; confirm with Garmin API probe |
| `fitness_age_achievable` | 41 | Added Jun 11, 2026 — populated by poller but UI annotation not yet verified | Verify annotation appears in Training Trends after next poller run |
| `chronological_age` | 565 | Garmin's own age from the fitness-age response; stored from Dec 16, 2026 and backfilled from `source_json` of existing `fitness_age` rows | None; the Android Training card compares it with fitness age |
| `recovery_time_h` | 41 | Added Jun 11, 2026 — needs post-poller verification | Check DB after next 3AM run |

---

## Open Questions & Observed Inconsistencies

**Spec files reference LXC 107 and Docker.** Early design specs (`docs/superpowers/specs/2026-04-25-bacta-design.md`) targeted LXC 107 with Docker Compose. The actual deployment is LXC 109 with no Docker. The specs are historical documents — do not treat them as authoritative for infrastructure.

---

## Known Technical Debt

**Home section briefing live** — resolved Jun 15, 2026. All four sections (home, recovery, sleep, training) produce live briefings.

**`MX4Card` stub — already removed.** `client/src/components/MX4Card.tsx` only exports `MX4Briefing` and `TransmissionPanel`; the null-returning `MX4Card` stub is gone (see "Tech debt cleared" above).

**Legacy EAV activity metrics.** `act_duration_s`, `act_distance_m`, `act_calories`, `act_avg_hr` rows exist in `health_snapshots` from before the `health_activities` table existed. They're no longer written but still queried by nothing. They could be removed from VALID_METRICS and eventually deleted from the DB.

**`mx4/sections.py` / `mx4/orchestrator.py` / `mx4/check_signal.py` — resolved, fully deleted.** These Python-era files (superseded by `server/lib/ai/sections.ts` and `server/lib/ai/orchestrator.ts`) no longer exist in the `mx4/` directory at all — confirmed by filesystem check 2026-08-12. `mx4/` now contains only `system-prompt.md`, `mx4_personal_identity_record.md`, `HEARTBEAT.md`, and `wiki/`. The section-ID mismatch this entry used to describe is moot.
