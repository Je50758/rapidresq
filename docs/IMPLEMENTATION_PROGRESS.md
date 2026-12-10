# RapidResQ — Implementation Progress

Updated: 2026-12-10

## Phase status

| Phase | Status | Notes |
|---|---|---|
| 0 — Stabilise & audit | **Complete** | Audit, env secrets, gated demo features, safer errors, request logging, docs |
| 1 — PostgreSQL, modules, API standards | **Complete** | PostgreSQL + Flyway + indexes + OpenAPI, module split, DTOs and paging |
| 2 — Interactive map | Mostly done | Leaflet + OSM, filters, pin details, AI score, safe areas, team markers. Search / nearby / heatmap pending |
| 3 — SOS module | **Complete** | Requests, staff queue, enforced lifecycle, alerts |
| 4 — Missing persons & reunification | **Complete** | Registry, sightings, claims. Python AI service still pending as a separate item |
| 5 — Smart dispatch | **Complete** | Weighted, explainable ranking; auto-assign uses the top eligible unit |
| 6 — Notifications | **Complete** | SSE + desktop alerts + bell, per-user history with read state, per-user preferences. WebSocket/FCM pending |
| 7 — Shelters & hospitals | **Complete** | Public finder with type, text, capacity and distance filters; staff create, edit and hide |
| 8 — Offline & accessibility | **Complete** | Offline shell, saved-report outbox, skip link, high contrast, Bangla navigation |
| 9 — Inventory & recovery | **Complete** | Warehouses, stock lines, low-stock list and distribution records |
| 10 — Analytics | **Complete** | Daily timelines, breakdown charts and an operations snapshot |
| 11 — UI/UX redesign | **Complete** | Per-role dashboards, role actions and a shared layout polish |
| 12 — Testing & security | **Complete** | 124 backend tests, browser security headers, write rate limits |

## Phase 1 progress (database complete)

Done:
- PostgreSQL 16 is the runtime database; H2 is no longer in the production path.
- Flyway `V1__baseline.sql` creates 12 tables, 3 foreign keys and 17 indexes.
- `ddl-auto=validate`; Flyway owns schema changes.
- Connection settings come from `RRQ_DB_URL`, `RRQ_DB_USER`, `RRQ_DB_PASSWORD`.
- Demo seed still runs only when tables are empty.
- OpenAPI at `/v3/api-docs`, Swagger UI at `/swagger-ui/index.html`.
- Data survives restart (verified with a newly reported incident).
- `PostgresMigrationTest` applies and validates migrations on a real PostgreSQL database.

Phase 1b (module split and API standards), done:
- `DisasterManagementService` fell from 1,116 to 790 lines; it owns incident triage,
  dispatch and resolution, and delegates the rest.
- New modules: `AnalyticsService`, `VolunteerOperationsService`, `ReliefService`,
  `TeamOperationsService`, `IncidentSearchService`.
- `PageResponse<T>` and `IncidentSummaryDto` added.
- `GET /api/incidents/search` supports page, size, type, severity, status, text query
  and sort. Legacy `GET /api/incidents` is unchanged.
- 7 new paging/filter tests. Suite: **70 tests, 0 failures**.

Still open:
- Move remaining list endpoints (users, signals, donations) to the same page envelope.
- Remove H2 from the test path once a containerised test database is available in CI.

## Delivered before this roadmap

- Interactive disaster map (`map.html`) with OpenStreetMap, filters, incident AI scores,
  response-unit and shelter layers.
- AI authenticity engine (`AiVerificationService`) merging 8 signals, admin detail panel.
- Offline-safe location resolution (`GeoService`) and map pin picker on the report form.
- Voice reporting (Bangla/English) using the browser speech API.
- Live alert hub (`AlertService` + SSE), bell, toast and desktop notifications.
- Five earlier defect fixes (HIGH severity, 404 handling, public stats, volunteer scope,
  donation label).

## Phase 0 changes

Modified:
- `src/main/resources/application.properties` — env-based encryption key and flags,
  structured log pattern.
- `src/main/java/com/disaster/service/TokenAuthService.java` — demo tokens behind
  `RRQ_DEMO_TOKENS`.
- `src/main/java/com/disaster/exceptions/GlobalExceptionHandler.java` — safe 500,
  malformed body, type mismatch, missing parameter, 405.
- `src/main/java/com/disaster/config/DataInitializer.java` — warm-up of observer state.

Created:
- `src/main/java/com/disaster/config/RequestLoggingFilter.java`
- `.env.example`
- `docs/PROJECT_AUDIT.md`
- `docs/API_DOCUMENTATION.md`
- `docs/TESTING_REPORT.md`
- `docs/IMPLEMENTATION_PROGRESS.md`

## Known limitations after Phase 0

- H2 in-memory still loses data on restart (Phase 1).
- H2 console and demo tokens are on by default for the demo; both must be turned off
  in production via environment variables.
- No OpenAPI spec, pagination or rate limiting yet.
- AI is a deterministic local scorer, not the planned Python service.

## Next step

Phase 1: add PostgreSQL + Flyway, split `DisasterManagementService` into module services,
introduce response DTOs and pagination, add OpenAPI, and keep all 62 tests green.


---

## Phase 3 — SOS emergency requests (complete)

- New `sos_requests` table (Flyway `V2__sos_requests.sql`) with status, user and
  created-time indexes.
- `SosService` owns creation, access rules, status transitions and alerts.
- New endpoints under `/api/sos` for citizens, admins and response teams.
- New pages: `sos.html` (one-tap request, GPS or typed address, live status
  timeline, own history, cancel) and `sos-console.html` (staff queue with
  verify, assign unit, acknowledge, on-the-way, resolve and reject).
- 9 new tests. Suite: **79 tests, 0 failures**.

Limits:
- The queue is internal. No SMS, push or government dispatch integration.
- Assignment records the unit on the SOS but does not change the unit's own
  incident status.
- SOS list endpoints return plain arrays; the page envelope is not used yet.


---

## Phase 4 — missing persons and family reunification (complete)

- New tables: `missing_persons`, `person_sightings`, `reunification_claims`
  (Flyway `V3__missing_persons.sql`) with state and person indexes.
- Public registry with paging, status filter and name/place search.
- Reporter can open a case and mark a person found safe; staff can verify sightings,
  record a death, close a case, and approve or reject claims.
- Claim approval marks the case found safe and raises an alert.
- Public views hide reporter names, claim contacts and unverified sightings.
- New pages: `missing-persons.html` (registry, case dialog, sighting and claim forms)
  and `missing-desk.html` (staff desk with sightings and claims queues).
- 9 new tests. Suite: **88 tests, 0 failures**.

Limits:
- No photo upload yet; cases are text only.
- A claim approval records the decision and opens the path to contact; the platform
  does not send SMS or email to either family.
- No duplicate-person detection between cases.


---

## Phase 5 — smart dispatch (complete)

- New `DispatchRecommendationService` scores every unit on five parts:
  distance 40%, capability 30%, skills 15%, resources 10%, readiness 5%.
- Capability rewards the primary unit for the disaster (fire brigade for fire,
  rescue team for flood or earthquake, medical team for accidents). A capable
  support unit scores lower, and a general volunteer unit scores lower again.
- Distance uses the incident GPS point, or the written location resolved by the
  offline gazetteer. A unit's last position is used when valid, else its base station.
- Each recommendation carries the total score, the five component scores and short
  reasons, so a dispatcher can see why a unit ranks where it does.
- `GET /api/incidents/{id}/dispatch-recommendations` returns the ranked list (staff only).
- Auto-assignment now picks the highest-ranked eligible unit instead of the first
  available one. Volunteer scope filters still apply before ranking.
- New page `dispatch.html`: open incidents, ranked units, score bars, and an assign
  button for administrators.
- 4 new tests. Suite: **92 tests, 0 failures**.

Limits:
- Ranking is advice. A person still confirms the assignment.
- Scoring uses straight-line distance, not road distance or live traffic.
- The AI service (Python/FastAPI) and image analysis are still not built.
- Weights are fixed in code; no admin editor yet.


---

## Phase 6 — notification history and preferences (complete)

- New tables: `user_notifications` and `notification_preferences`
  (Flyway `V4__notifications.sql`) with user/time, user/read and category indexes.
- Every published alert is stored once per active user who wants it. The rows keep
  the type, category, severity, reference id, read flag and time.
- Three preference groups: incident/dispatch alerts, SOS alerts, and missing-person
  plus reunification alerts. A user can also turn in-app history off, turn desktop
  pop-ups off, and set a lowest severity (`INFO`, `SUCCESS`, `WARNING`, `CRITICAL`).
- Preferences apply to the stored row and to the live server-sent event, so a muted
  group sends nothing. The stream keeps sending if storage fails, so no alert is lost.
- New endpoints under `/api/notifications`: list own history with `limit`, `unread` and
  `category` filters, unread count, mark one read, mark all read, and read or update
  settings. A user can only see and change their own rows.
- The bell panel now loads stored history, shows unread rows, marks a row read on click,
  has a mark-all button, and has a settings form. New accounts start with every alert on.
- 5 new tests. Suite: **97 tests, 0 failures**.

Limits:
- Notification rows are not deleted; old history stays until an admin clears it.
- Delivery is in-app only: no email, SMS, WebSocket or FCM push when the page is closed.
- History is stored synchronously in the same request that raises the alert.
- Read state is per account, not per device.


---

## Phase 7 — shelter and hospital finder (complete)

- No new table was needed. The finder uses the existing `safe_locations` table from
  migration V1, so this phase adds no schema change.
- New `SafeLocationService` and `SafeLocationController` under `/api/safe-locations`.
- Public search filters: text on name or address, facility type, minimum capacity,
  and a point with optional radius. A point sorts results nearest first and adds a
  `distanceKm` value. Without a point, results sort by name.
- Only active facilities appear in the public list and detail. Hidden facilities are
  staff-only, so a closed shelter cannot mislead a citizen.
- Staff routes: list all facilities including hidden ones, add one, edit one, and
  publish or hide one. Every write route needs an administrator.
- New public page `shelters.html`: search, type and capacity filters, a "Near me"
  button using browser location, capacity and facility facts, call link and map link.
- New admin page `shelter-admin.html`: facility rows with edit and hide/publish
  buttons, and a full add/edit form with server-side validation.
- New ids follow the existing pattern: `SAFE-07`, `SAFE-08`, and so on.
- 5 new tests. Suite: **102 tests, 0 failures**.

Limits:
- Distance is a straight line, not a road route.
- The pages show capacity as a number; there is no live occupancy count.
- An administrator must type coordinates; there is no point picker on this page yet.
- No bulk import and no history of facility edits.


---

## Phase 8 — offline use and accessibility (complete)

Offline:
- New `sw.js` service worker caches the app shell (`index`, `offline.html`, CSS, `api.js`,
  shelters, missing persons, SOS). A page request tries the network first, then the
  cached copy, then `offline.html`.
- API calls are never cached. Live incidents, SOS and dispatch always show real data
  or fail clearly; the app does not show an old answer as if it were new.
- New `offline.html` explains the state, lists pages that still open, and shows the
  national emergency number 999.
- New IndexedDB outbox (`rrq_offline`). If a report cannot reach the server because the
  device is offline, the browser stores it and says so. On the `online` event, and on
  the next page load, the app sends saved reports and reports how many went out.
- A fixed banner appears when the browser reports no connection.

Accessibility:
- Skip link on every page: the first Tab stop jumps to main content.
- High-contrast mode in the navbar: black background, white text, yellow links,
  strong borders, no glow. The choice is saved on the device.
- Bangla and English navigation and landing-page text, with a language button in the
  navbar. The choice is saved and the page reloads in that language.
- Visible keyboard focus on every control, icon buttons have `aria-label`, the bell
  reports `aria-expanded`, the alert list and toasts are live regions, and Escape
  closes the alert panel.
- Animations and transitions stop when the device asks for reduced motion.
- 5 new tests. Suite: **107 tests, 0 failures**.

Limits:
- The offline copy covers the listed shell pages; a page not visited before needs a
  connection.
- Only incident reports are queued offline. SOS, missing-person cases and donations
  need a connection.
- A saved report is sent with the session token at send time. If the session expired,
  the report stays queued.
- Bangla covers the shared navigation and the landing page. Other page bodies stay in
  English.
- The connection banner follows the browser's connection flag, which some browsers
  keep as "online" on a blocked network.


---

## Phase 9 — inventory and recovery (complete)

- New tables (Flyway `V5__inventory.sql`): `warehouses`, `inventory_items` and
  `stock_distributions`, with warehouse, category and time indexes.
- One stock line belongs to one warehouse. A line has a unit, a quantity and a reorder
  level. A line is low when its quantity is at or below that level.
- A distribution lowers the stock line and writes a record with item name, warehouse
  name, quantity, recipient, place, actor and time. Names are copied into the record,
  so history still reads correctly after a rename.
- A distribution cannot take more than the line holds, cannot be zero, and cannot
  leave an inactive warehouse. These cases return 409 or 400.
- Staff routes: warehouses and their stock, low-stock list, stock adjustment, summary,
  distributions. Administrators add warehouses and stock lines; administrators and
  response teams record distributions.
- New page `inventory.html`: summary cards, a low-stock list, a warehouse picker, the
  stock table with add/correct actions, a hand-over form and the distribution history.
- Demo seed adds 2 warehouses, 8 stock lines and one distribution record.
- 6 new tests. Suite: **113 tests, 0 failures**.

Limits:
- Units are summed across different units in the summary, so the total is a rough count.
- No batch or expiry date tracking, no transfers between warehouses, and no returns.
- No partial reservation: two people can act on the same line at the same moment; the
  last write wins. A pessimistic lock would be the next hardening step.
- Stock edits are not kept as an audit trail by themselves; only distributions are.


---

## Phase 10 — analytics charts and timelines (complete)

- New read-only route `GET /api/analytics/insights?days=14` for administrators and
  response teams. `days` accepts 1–90; anything else returns 400.
- The response holds two daily timelines: incidents (reported and resolved) and SOS
  (created and resolved). Days run from today backwards, so the last point is today.
- Breakdown counts: incidents by type, severity and status, SOS by category and
  status, missing persons by status, teams available or deployed, and an inventory
  snapshot with units, low-stock lines and distributed units.
- The average response time uses resolved incidents with a start and end time, the
  same figure as the public stats.
- New staff page `analytics.html`: four KPI cards, two daily charts drawn as plain SVG
  (no chart library, so it works offline), breakdown bars and the snapshot. A 7, 14 or
  30 day window can be chosen, and the page refreshes every 60 seconds.
- 4 new tests. Suite: **117 tests, 0 failures**.

Limits:
- Timelines count by server-local date. A report made near midnight can land on the
  next day for a user in another time zone.
- The average response time is a plain mean; there is no median or per-team figure.
- Charts draw in the browser from one response. For a large dataset a paged or
  pre-computed series would be better.
- The demo seed has no SOS and missing-person records, so those charts show "No records
  yet" until such a record is created.


---

## Phase 11 — per-role dashboards and UI refresh (complete)

- New read-only route `GET /api/dashboard/me`. It returns the signed-in account's own
  reports, own SOS requests, own missing-person cases, a confirmation queue, the
  assigned-mission list for staff and live counts.
- Each role gets its own quick actions:
  - Citizen: report an emergency, ask for help, report a missing person, find a shelter.
  - Volunteer: confirm reports, search missing persons, report an emergency, my signals.
  - Response team: SOS queue, dispatch board, team operations, stock.
  - Administrator: command center, SOS queue, inventory, analytics.
- The dashboard home now shows a role banner, four role-specific numbers and cards for
  my reports, assigned units (staff only), the confirmation queue, my SOS requests and
  my missing-person cases.
- The shared national KPIs, priority spotlight and incident stream stay below the role
  area for every user, so no earlier function was removed.
- Layout refresh: role banner, mini lists and section headings use shared styles. Empty
  states give a next step instead of a blank card.
- 4 new tests. Suite: **121 tests, 0 failures**.

Limits:
- The payload reads full tables in Java and filters per user. Fine at demo size; a large
  deployment needs repository queries with a username filter.
- The assigned-mission list is not filtered by team. All staff see the same missions.
- Short lists are capped: 8 reports, 5 SOS requests, 5 cases, 5 queue rows and 5 missions.
- The page still loads all incident rows in the browser for the live stream.


---

## Phase 12 — testing and security hardening (complete)

- New `SecurityHeadersFilter` on every response:
  - `X-Content-Type-Options: nosniff`
  - `X-Frame-Options: DENY` and a CSP `frame-ancestors 'none'`
  - `Referrer-Policy: no-referrer`
  - `Cross-Origin-Opener-Policy: same-origin`
  - `Permissions-Policy` that allows location for this site only and blocks camera and
    microphone
  - A Content-Security-Policy that allows own files, the inline handlers the pages use,
    Leaflet from unpkg and map tiles. All other origins are blocked.
  - `Strict-Transport-Security` when the request is already secure.
- API answers carry `Cache-Control: no-store` and `Pragma: no-cache`, so personal data
  is not kept in a shared cache.
- New `RateLimitFilter` for writes, per client address, 60-second window:
  - Sign-in: 10 a minute (default).
  - Registration: 5 a minute.
  - Other writes: 60 a minute.
  - A blocked call gets 429, a JSON message and `Retry-After: 60`.
  - Reads are not limited. Limits are set with `RRQ_RATE_LIMIT*` variables.
- Compile-time and run-time checks show 124 tests, all passing. The limiter is off in the
  shared test context and a dedicated test turns it on with small budgets.

Limits:
- The limit lives in memory on one server. A restart clears it, and two servers do not
  share a count. A shared store such as Redis is needed for a cluster.
- A reverse proxy must supply the real client address. The filter does not trust
  `X-Forwarded-For` because a caller can forge it.
- Fixed 60-second window, not a rolling token bucket.
- The CSP allows inline scripts because the pages use inline handlers. Moving them to
  files would let the policy drop `'unsafe-inline'`.
- No browser end-to-end suite yet; pages were checked by hand.
