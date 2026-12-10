# RapidResQ — Testing Report (baseline)

Date: 2026-12-10

## 1. Automated backend tests

Command: `mvn -B test`
Result: **62 tests, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS**

| Suite | Tests | Area |
|---|---|---|
| Phase1BackendTest | 4 | Context, seeds, polymorphism, priority, observers |
| Phase2ApiTest | 6 | Incident and donation API contracts |
| Phase3AdminTest | 8 | Admin tools, analytics, audit |
| Phase4SecurityTest | 14 | 401/403 matrix, anonymous access |
| Phase5PrivacyTest | 11 | Donor PII encryption, public DTO exposure |
| Phase6OpsTest | 12 | Verification, volunteers, resources, teams |
| Phase7TeamPortalTest | 7 | Volunteer programme, dispatch, proximity |

Fix made during Phase 0: `DataInitializer` now warms the volunteer standby feed and the
audit log when a new Spring context reuses the shared in-memory database, so
`testObserversAndExceptionHandling` is stable in a full-suite run.

## 2. Manual checks (browser + HTTP)

| Check | Result |
|---|---|
| Home page loads | 200 |
| Live map page: 4 incident pins, 6 units, 6 shelters, OSM tiles | Pass |
| Map filters and incident list | Pass |
| Report form: voice panel, language select, map pin picker | Pass (UI only) |
| Report submission with address, then map refresh | New pin appeared (5 incidents) |
| AI check on map (admin): score 44–61, factors listed | Pass |
| Live alert: admin test alert reached an open page, badge = 1, toast shown | Pass |
| Missing page / favicon | 404 |
| Fixed demo token rejected when `RRQ_DEMO_TOKENS=false` | Pass (checked) |

## 3. Load baseline (earlier, 2 vCPU / 4 GB VM)

| Load | Result |
|---|---|
| Incident list, 500 parallel readers | 0 errors, ~600 req/s, p95 ~0.66 s |
| Home page, 100 parallel | 0 errors, ~0.3 s average |
| Login, 25 parallel | 0 errors, ~1.1 s each (~22/s) |
| Report submit, 15 parallel | 0 errors |

These numbers describe this VM, not Render. Not a capacity guarantee.

## 4. Not covered yet

- Unit tests for `AiVerificationService`, `AlertService`, `GeoService` (Phase 12).
- Browser/E2E tests (Playwright), offline queue tests.
- Microphone / speech recognition accuracy.
- Push notifications with the browser closed.
- PostgreSQL / Flyway migration tests (Phase 1).
- Python AI service tests (Phase 4).

---

## 5. Phase 1 results (PostgreSQL)

Date: 2026-12-10

| Check | Result |
|---|---|
| Full suite, H2 test profile | 62 tests, 0 failures |
| `PostgresMigrationTest` against PostgreSQL 16 | **Pass**: clean, migrate (1), validate, 12 tables, indexes present |
| Full suite with `RRQ_TEST_DB_URL` set | **63 tests, 0 failures, 0 errors** |
| Fresh database, app start | Flyway `V1` applied, Hibernate `validate` passed, seed created 4 incidents |
| Persistence across restart | Reported INC-105, restarted, incident still present, no duplicate seed |
| OpenAPI | `/v3/api-docs` 200, `/swagger-ui/index.html` 200 |
| Home + map after switch | 200 / 200 |

Notes:
- Day-to-day tests keep using H2 in PostgreSQL mode so the suite needs no server.
  The migration path is covered separately by the opt-in PostgreSQL test.
- The local PostgreSQL server used for these checks runs from unpacked binaries in
  `/tmp`; deployment uses a normal managed PostgreSQL instance.


---

## 6. Phase 1b results (modules, DTOs, paging)

| Check | Result |
|---|---|
| Full suite (H2 profile + PostgreSQL migration test) | **70 tests, 0 failures, 0 errors** |
| New `Phase8PagingTest` | 7 tests: page metadata, filters (type/severity/status), text query, sort, paging past the end, bad input |
| Live `GET /api/incidents/search?size=2&severity=CRITICAL&sort=id,asc` | 200, correct items and page envelope |
| Invalid filter `type=TORNADO` | 400 |
| Legacy endpoints `/api/incidents`, `/api/public/stats` | 200 (unchanged) |
| Swagger UI | 200 |

Sort-direction bug found by the new tests and fixed: descending was treated as the
default for every field.


---

## 7. Phase 3 results (SOS)

| Check | Result |
|---|---|
| Full suite | **79 tests, 0 failures, 0 errors** |
| `Phase9SosTest` | 9 tests: create, anonymous 401, validation, owner-only read, staff-only queue, full lifecycle, rejection reason, cancel rules, volunteer blocked |
| Live create (citizen) | 201, `SOS-1001`, `SUBMITTED` |
| Live lifecycle (admin) | UNDER_REVIEW → VERIFIED → ASSIGNED (TEAM-MED01) → ACKNOWLEDGED → IN_PROGRESS → RESOLVED, all 200 |
| Flyway | V1 + V2 applied; migration test checks `sos_requests` and `idx_sos_status` |
| Pages | `sos.html` and `sos-console.html` load; interactive flow checked in the browser preview |


---

## 8. Phase 4 results (missing persons)

| Check | Result |
|---|---|
| Full suite | **88 tests, 0 failures, 0 errors** |
| `Phase10MissingPersonTest` | 9 tests: public privacy, login and validation, initial state, sighting verification, claim access/duplicates, approval → found safe, status rules, deceased privacy, paging and staff access |
| Live create | 201, `MP-1001`, reported by citizen1 |
| Live sighting | pending → staff verify → public sees 1 verified sighting |
| Live claim | approved by admin → case `FOUND_SAFE` with `resolvedAt` |
| Public payload | no `reportedBy` key in case or sighting JSON |
| Flyway | V1, V2 and V3 applied; checks the three new tables and indexes |
| Pages | registry and staff desk load; case dialog and pending sighting checked in the browser; claim approval checked through the API and tests |


---

## 9. Phase 5 results (smart dispatch)

| Check | Result |
|---|---|
| Full suite | **92 tests, 0 failures, 0 errors** |
| `Phase11DispatchTest` | 4 tests: staff-only access and 404, explainable parts, sorted eligible list, auto-assign picks the top unit |
| Live ranking for INC-101 (fire) | Fire brigade 75.0 first, medical support 70.2 second, volunteers ineligible |
| Distance reasons | Resolved from the written location and unit base when GPS is absent |
| Access | anonymous 401, citizen 403, unknown incident 404 |
| Page | `dispatch.html` loaded, ranked cards and score weights visible in the browser |


---

## 10. Phase 6 results (notification history and preferences)

| Check | Result |
|---|---|
| Full suite with PostgreSQL migration test | **97 tests, 0 failures, 0 errors, 0 skipped** |
| `Phase12NotificationTest` | 5 tests: private history and 404 on a foreign row, stored/counted/read flow, partial settings update and severity validation, SOS mute is per user, severity floor hides INFO |
| Preferences validation | Unknown `minSeverity` returns 400 |
| Migration | Flyway V1–V4 apply and validate on an empty PostgreSQL database; both new tables and their indexes exist |
| Live checks | Test alert stored for the signed-in user, unread badge shown, row marked read, settings form saved |


---

## 11. Phase 7 results (shelter and hospital finder)

| Check | Result |
|---|---|
| Full suite with PostgreSQL migration test | **102 tests, 0 failures, 0 errors, 0 skipped** |
| `Phase13ShelterTest` | 5 tests: public filters and bad type, distance order and radius, staff-only create/update and 404, validation of capacity/coordinates/name, hide and publish rules |
| Live API | 6 seeded facilities listed; hospital filter returned Dhaka Medical; a 3 km search from Mohakhali returned SAFE-01, 02 and 03 in order (0.6, 1.2, 1.3 km) |
| Live staff flow | Admin created SAFE-07, changed its capacity to 350, hid it (public list unchanged, staff list showed it); the test rows were deleted afterwards |
| Browser | Finder showed 6 cards and the type filter narrowed to one shelter; the staff page added SAFE-08, edited its capacity to 400, and hid it so the public count fell to 6 |


---

## 12. Phase 8 results (offline and accessibility)

| Check | Result |
|---|---|
| Full suite with PostgreSQL migration test | **107 tests, 0 failures, 0 errors, 0 skipped** |
| `Phase14OfflineAccessibilityTest` | 5 tests: worker served and skips `/api/`, offline page and emergency number, IndexedDB outbox present, skip link/contrast/focus/reduced motion present, Bangla keys and i18n hooks present |
| Service worker in the browser | Registered and active; cache `rrq-shell-v3` created |
| Offline page load | With the network off, `report-incident.html` loaded from the cache and kept its form |
| Offline report | Submitted while offline; one row appeared in the IndexedDB outbox and a "saved on this device" toast showed |
| Send when back online | Flush sent the saved report, the queue fell to 0, and INC-105 appeared on the server; the test incident was deleted afterwards |
| Language | Bangla toggle set `lang=bn`, gave a Bangla skip link, hero and navigation; the English toggle restored it |
| Contrast | High contrast set `data-contrast=high`, `aria-pressed=true` and a black body |
| Skip link | First Tab stop showed "মূল বিষয়বস্তুতে যান" at the top of the page |


---

## 13. Phase 9 results (inventory and recovery)

| Check | Result |
|---|---|
| Full suite with PostgreSQL migration test | **113 tests, 0 failures, 0 errors, 0 skipped** |
| `Phase15InventoryTest` | 6 tests: staff-only access and seeded data, warehouse and stock creation with validation, signed stock adjustment with a 409 floor, distribution records and history, low-stock list, inactive-warehouse lock |
| Migration | Flyway V1–V5 apply and validate on PostgreSQL; the three new tables and their indexes exist |
| Live stock | 2 warehouses, 8 stock lines, 3,530 units, 2 low-stock lines (Blanket 60/100, Drinking Water 150/300) |
| Live distribution | A 4-piece hand-over lowered stock from 10 to 6 and wrote DIS-02 with actor `admin`; a 999-piece request returned 409; a citizen got 403 |
| Browser | Inventory page showed 3 warehouses and the low-stock list; a 2-piece hand-over in `WH-03` lowered stock 6 → 4, wrote DIS-03 and showed a toast |
| Cleanup | The test warehouse, stock line and its two distribution rows were deleted; the demo data is back to 2 warehouses, 8 lines and DIS-01 |


---

## 14. Phase 10 results (analytics charts and timelines)

| Check | Result |
|---|---|
| Full suite with PostgreSQL migration test | **117 tests, 0 failures, 0 errors, 0 skipped** |
| `Phase16AnalyticsTest` | 4 tests: staff-only access with a 1–90 day limit, consecutive timeline ending today, a new incident and a new SOS showing on today's point, and breakdown totals that add up |
| Live API | `days=7` returned 7 points ending 2026-12-10, 4 incidents (LOW 1, MODERATE 1, CRITICAL 2), 6 teams all available, 8 stock lines, 3,530 units, 2 low-stock lines |
| Browser | Page loaded with no script errors; 28 bars for the 14-day window and 60 for the 30-day window, 4 rows in each breakdown, and the snapshot showed 2 warehouses, 6 of 6 teams and 3,530 units |
| Window switch | 30-day choice changed the subtitle and redrew the chart with 60 bars |
| Empty section | The SOS chart shows "No records yet" because the demo seed has no SOS records |


---

## 15. Phase 11 results (per-role dashboards)

| Check | Result |
|---|---|
| Full suite with PostgreSQL migration test | **121 tests, 0 failures, 0 errors, 0 skipped** |
| `Phase17DashboardTest` | 4 tests: session required and each role gets its own view, my reports stay private, the queue has no personal data, and staff counts are live |
| Live API | Admin: 4 active, 3 to verify, 2 low stock, 6 teams ready. Citizen: 3 own reports. Volunteer: 1 own report. Team: 3 queue rows, no assigned mission in the demo seed. No token: 401 |
| Browser, citizen | Role chip "Citizen reporter", heading "Citizen home", greeting "Hello, citizen1", 4 citizen actions, 3 reports listed, 3 queue rows, assigned card hidden, no script errors |
| Browser, admin | Role chip "Administrator", heading "Command home", 4 live counts, assigned card shown, 3 queue rows with a Confirm button |
| Grammar fix | A single report now reads "1 report" instead of "1 reports" |


---

## 16. Phase 12 results (testing and security)

| Check | Result |
|---|---|
| Full suite with PostgreSQL migration test | **124 tests, 0 failures, 0 errors, 0 skipped** |
| `Phase18SecurityTest` | 3 tests: headers on pages, API and error pages; two wrong sign-ins pass and the third returns 429 with `Retry-After`; three writes pass and the fourth returns 429 while ten reads still return 200 |
| Live headers | `index.html` carried all six headers with the CSP; `/api/public/stats` also returned `Cache-Control: no-store` and `Pragma: no-cache` |
| Live sign-in limit | Attempts 1–10 returned 401; attempt 11 returned 429 with `Retry-After: 60` and the JSON message |
| Browser after the change | Dashboard loaded with the admin role view and 4 incidents; map page loaded Leaflet and 12 map tiles; no script errors and no failed requests |
| Test isolation | The limiter is off in the shared test profile, so the other 121 tests keep their speed |
