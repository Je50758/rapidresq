# RapidResQ — Project Audit (Phase 0)

Date: 2026-12-10
Scope: the full project in `app/RapidResQ/DisasterResponseManagementSystem`.
Method: read every Java package, all static pages, `pom.xml`, `application.properties`,
the 7 test classes, and ran the test suite. Nothing below is assumed from the README;
each item was checked in source.

---

## 1. What exists today

### 1.1 Size

| Item | Count |
|---|---|
| Java source files | 70 |
| REST controllers | 11 |
| Entities | 20 |
| Repositories | 12 |
| Test classes / tests | 7 / 62 (all pass) |
| Static pages | 14 (`index`, `map`, `dashboard`, `report-incident`, `teams`, `donations`, `login`, `register`, `admin`, `ops-console`, `team-portal`, `volunteer-portal`, `mission-reports`, plus `map`) |
| CSS / JS files | 1 stylesheet (~1,850 lines) / 1 shared client (`api.js`) |
| Public API endpoints | ~52 |

Runtime: Java 21, Spring Boot 3.3.4, Spring Data JPA, H2 in-memory, BCrypt
(`spring-security-crypto`), Tomcat. No Spring Security filter chain, no Lombok,
no OpenAPI, no Flyway, no PostgreSQL driver.

### 1.2 Architecture

```
Browser (static HTML + api.js)
   |  fetch / EventSource (Bearer token)
Spring Boot monolith
   controllers -> service (DisasterManagementService, 1,111 lines)
                    |-> repositories (Spring Data JPA)
                    |-> observers (StatusLogger, VolunteerNotifier, EmergencyEscalationNotifier)
                    |-> GeoService, AiVerificationService (rule engine), AlertService (SSE)
   H2 in-memory database (rebuilt on every start, seeded by DataInitializer)
```

- Token sessions live in a `ConcurrentHashMap` (24 h TTL).
- Incidents use JPA single-table inheritance: `Fire`, `Flood`, `Accident`, `Earthquake`.
- Response teams use single-table inheritance: `FireBrigade`, `MedicalTeam`, `RescueTeam`, `Volunteer`.
- Triage uses an in-memory `PriorityQueue<Incident>` plus polymorphic `calculatePriority()`.
- Verification: 3 distinct citizen confirmations auto-verify; admin checks carry weights.

### 1.3 Feature matrix

Legend: **Done** = works and tested; **Partial** = works but limited; **Missing** = not built.

| Capability | State | Evidence / gap |
|---|---|---|
| Register / login / logout | Done | `AuthController`, `UserAuthenticationService`; BCrypt hashes |
| Role-based access (4 roles) | Done | `TokenAuthService.requireRole`, controller guards |
| Account activation / deactivation | Done | `AdminController` status toggle + session revoke |
| Fire / flood / accident / earthquake reporting | Done | polymorphic entities + `IncidentReportDto` |
| Severity + priority triage | Done | `calculatePriority()` per subclass |
| Crowd verification (3 confirmations) | Done | `addConfirmingReport`, duplicate guard |
| Trust score (+5 / -20) | Done | service + admin edit |
| False alarm handling | Done | admin endpoint, penalty, team release |
| Team assignment / resolve / reassign | Done | `IncidentController`, `AdminController` |
| Team skills, position, leader, mission lock, demobilize | Done | `OpsController` |
| Volunteer registry, signals, inbox, ack | Done | `OpsController`, `TeamController`, `TeamPortalController` |
| Resources (composition) and matching | Done | `Resource`, `getMatchedAvailableResources` |
| Relief needs, donations, donor registry | Done | `DonationController`, AES-256-GCM donor name |
| Mission reports on resolve | Done | `MissionReport`, `PublicInfoController` |
| Analytics counters | Partial | aggregates only; no time series, no pagination |
| Audit log / escalation log | Done | in-memory `StatusLogger`, `EscalationLog` |
| Interactive disaster map | **Done (new)** | `map.html`, `/api/public/incidents/map`, Leaflet/OSM, filters, AI scores |
| Location search, heatmap, facility finder | Missing | Phase 2/7 |
| SOS request module | Missing | Phase 3 |
| AI service (Python/FastAPI), image analysis | Missing | Phase 4; current AI is a local rule engine |
| AI authenticity scoring | **Done (new)** | `AiVerificationService`, 8 merged signals, admin breakdown |
| Duplicate detection | Partial | cross-report corroboration in AI score; no grouping/suggestions |
| Smart dispatch ranking | Partial | `assignTeam()` picks best-fit; no weighted, explainable ranking |
| Real-time alerts | **Done (new, partial)** | SSE `/api/alerts/stream`, bell, toast, desktop notification; no WebSocket/FCM, no history per user |
| Push when browser is closed | Missing | needs VAPID/Web Push or FCM |
| Shelters / hospitals | Partial | `SafeLocation` data + map markers; no finder page, no live bed counts |
| Offline reporting / PWA | Missing | no service worker, no IndexedDB queue |
| Voice reporting (Bangla/English) | **Done (new, browser-dependent)** | Web Speech API; tested for UI only, not microphone |
| Map pin picker on report form | **Done (new)** | Leaflet picker + geolocation |
| Inventory / warehouse / distribution | Missing | Phase 9 |
| Bangla UI, large text, high contrast | Missing | Phase 8/11 |
| PostgreSQL + Flyway | Missing | Phase 1 |
| OpenAPI / Swagger | Missing | Phase 1 |
| Rate limiting, security headers | Missing | Phase 12 |
| Pagination / filtering on lists | Missing | Phase 1 |
| Automated E2E tests | Missing | Phase 12 |
| Documentation set | Partial (this phase) | audit, API, testing, progress created |

---

## 2. Security findings

| # | Finding | Severity | Status |
|---|---|---|---|
| S1 | H2 web console open to every network client, no password | High | **Mitigated**: `RRQ_H2_CONSOLE` flag; set `false` in production. Still on by default for the demo |
| S2 | Fixed demo tokens (`token-admin-123` …) valid for 24 h | High | **Mitigated**: `RRQ_DEMO_TOKENS=false` disables them |
| S3 | AES key committed in `application.properties` | High | **Fixed**: key now comes only from `RRQ_ENCRYPTION_KEY`; empty key means an ephemeral random key with a warning |
| S4 | Generic 500 handler returned raw exception text (SQL/class names) | Medium | **Fixed**: safe message + server-side stack trace |
| S5 | Public `GET /api/incidents` exposes reporter username and full description | Medium | Open. Needed by the dashboard today; split into a public DTO in Phase 1 |
| S6 | No login rate limit or lockout | Medium | Open (Phase 12) |
| S7 | No security headers (CSP, HSTS, frame options) | Medium | Open (deployment phase) |
| S8 | Demo passwords are seeded and published in the README | Low (demo) | Documented; must be disabled for real deployment |
| S9 | Tokens are in-memory only; restart logs everyone out; no refresh/rotation | Low (accepted for demo) | Documented |
| S10 | No CORS configuration | Info | Safe: same-origin app, Bearer tokens, no cookies, so no CSRF surface |
| S11 | Volunteer and team base coordinates are public on the map | Low | Accepted: base stations, not live personal positions |
| S12 | No request size / upload limits | Low | No uploads yet; required before Phase 4 image upload |

Positive findings: BCrypt with per-user salt; donor names encrypted with AES-GCM and a
random IV; role checks on every mutating admin/team endpoint; validation annotations on
request DTOs; consistent 401/403 behaviour covered by `Phase4SecurityTest`.

---

## 3. Technical debt

1. `DisasterManagementService` is 1,111 lines and mixes triage, dispatch, verification,
   volunteers, donations, analytics and reports. Split into module services in Phase 1.
2. Entities are serialized directly in many responses (leaks internal fields, no stable contract).
3. List endpoints have no pagination, filtering or sorting.
4. No database indexes; analytics scans every row per request.
5. `PriorityQueue` is runtime state only. It is rebuilt only through seeds/reports; a
   restart or context reuse can leave it out of step with the database.
6. H2 in-memory loses all data on restart; the same named in-memory DB is shared between
   Spring test contexts, which forced a warm-up workaround in `DataInitializer`.
7. Frontend duplicates layout, inline CSS and script per page; no build step, no i18n.
8. `.env`/secret handling was implicit; now documented but not yet enforced at startup.
9. No API versioning (`/api/...` only) and no OpenAPI contract.
10. Alert delivery is SSE only; no per-user history/read state, no retry policy beyond
    the browser's reconnect.
11. AI scoring is deterministic rules, not the Python NLP/image service the roadmap asks for.
12. Test suite is backend-only (MockMvc); no browser, offline or performance tests in CI.

---

## 4. Recommended implementation architecture

Keep the **modular monolith** and add one separately deployable Python service:

```
rapidresq-web (Spring Boot)
  auth | users | incidents | verification | sos | dispatch |
  teams | volunteers | resources | shelters | notifications |
  inventory | donations | recovery | analytics | map
        |  REST + SSE/WebSocket
        |  JPA + Flyway
  PostgreSQL
        |  HTTP (timeout + fallback)
rapidresq-ai (FastAPI)
  classify | duplicates | image analysis | risk assessment
```

Rules:
- AI returns advice only; admins approve dispatch and verification.
- Every module owns its service, DTOs and repository access.
- Public endpoints expose DTOs, never entities with personal data.
- All configuration through environment variables.
- Every new feature ships with tests and an API note.

---

## 5. Phase checklist

| Phase | Scope | Status |
|---|---|---|
| 0 | Stabilise, audit, secrets, errors, logging, docs | **Complete (this phase)** |
| 1 | PostgreSQL + Flyway, modules, DTOs, pagination, OpenAPI | Next |
| 2 | Interactive map: search, nearby, heatmap, facility layers | Mostly done; polish pending |
| 3 | SOS module end to end | Not started |
| 4 | Python AI service (text, duplicates, image, risk) + admin review | Not started |
| 5 | Explainable smart dispatch ranking | Partial |
| 6 | WebSocket/STOMP + push (FCM/Web Push), preferences | Partial (SSE) |
| 7 | Shelter/hospital finder + admin facility management | Partial |
| 8 | Offline PWA, sync queue, Bangla UI, accessibility | Not started |
| 9 | Inventory, warehouse, distribution, recovery | Not started |
| 10 | Analytics dashboard with real time series | Partial |
| 11 | UI/UX redesign per role | Not started |
| 12 | Full test matrix, security hardening, E2E | Partial |

## 6. Baseline quality gates

- `mvn test` → 62 tests, 0 failures, 0 errors (see `TESTING_REPORT.md`).
- App starts on port 3000 and serves home + map API.
- Load check (2 vCPU VM): no errors at 500 parallel readers, ~600 req/s;
  sign-in is the slowest path (~22/s). Real deployment capacity depends on hosting.

---

## 7. Phase 1 update (2026-12-10)

Resolved:
- H2 in-memory replaced by PostgreSQL 16. Schema owned by Flyway (`V1__baseline.sql`).
- `ddl-auto=validate`; mismatches fail at startup.
- 17 indexes added for queue, map, historian and inbox queries.
- H2 console removed from the application entirely (finding S1 is closed).
- OpenAPI and Swagger UI added.
- Data now survives restarts (verified).

Still open:
- Modular split of the 1,111-line service.
- DTO responses, pagination, filtering.
- Test profile still uses H2; move to a containerised PostgreSQL in CI.
- Rate limiting and security headers (Phase 12).


---

## 8. Phase 1b update (2026-12-10)

Resolved:
- Core service reduced from 1,116 to 790 lines; five focused modules extracted
  (analytics, volunteer operations, relief, team operations, incident search).
- `PageResponse<T>` and `IncidentSummaryDto` added; paged search endpoint added.
- 7 new tests; suite now 70 tests, all passing.

Still open:
- Remaining list endpoints still return plain arrays.
- Incident core service can be split further (dispatch vs. lifecycle) in a later phase.
- H2 is still used by the automated test profile.


---

## 9. Phase 5 update (2026-12-10)

Resolved:
- Smart dispatch now has a weighted, explainable ranking (distance, capability,
  skills, resources, readiness) with a score breakdown and reasons.
- Auto-assignment uses the top-ranked eligible unit; manual assignment stays available.
- New staff dispatch page with score bars and assign buttons.
- 4 new tests; suite now 92 tests, all passing.

Still open:
- Ranking uses straight-line distance; no road network or traffic data.
- Fixed weights; no admin editor.
- AI service (Python/FastAPI) and image analysis still pending.


---

## 10. Phase 6 update (2026-12-10)

Resolved:
- Alerts are stored per user with read state, so history survives a refresh.
- Each user can mute incident, SOS or missing-person alerts, turn in-app or desktop
  alerts off, and set a lowest severity; mutes apply to live pushes too.
- 5 new tests; suite now 97 tests, all passing, including the PostgreSQL migration test.

Still open:
- In-app delivery only; no email, SMS, WebSocket or FCM push.
- No history retention policy or admin clear action.
- Read state is per account, not per device.


---

## 11. Phase 7 update (2026-12-10)

Resolved:
- The shelter and hospital data now has a public finder with text, type, capacity and
  distance filters, and a "Near me" option.
- Administrators can add, edit and hide facilities. Hidden facilities leave the public
  list and detail, so a closed site cannot mislead a citizen.
- 5 new tests; suite now 102 tests, all passing, including the PostgreSQL migration test.

Still open:
- Straight-line distance only; no road route or travel time.
- No live occupancy count for a shelter.
- No coordinate picker on the staff form, and no edit history.
- `safe_locations` still has no index on type or active; the seeded table is small.


---

## 12. Phase 8 update (2026-12-10)

Resolved:
- A service worker caches the app shell for offline reading, and an offline page explains
  the state. Live API calls are never cached.
- An IndexedDB outbox keeps a report on the device when the network fails and sends it
  when the connection returns.
- Accessibility: skip link, high-contrast mode, visible focus, ARIA labels and live
  regions, Escape to close the alert panel, and reduced-motion support.
- Bangla and English for shared navigation and landing text, saved on the device.
- 5 new tests; suite now 107 tests, all passing, including the PostgreSQL migration test.

Still open:
- Only incident reports are queued; other write actions need a connection.
- Bangla does not cover every page body yet.
- The browser controls the connection flag, so the banner can lag a blocked network.
- No automated browser test suite yet; the offline flow was checked by hand in Playwright.


---

## 13. Phase 9 update (2026-12-10)

Resolved:
- Warehouses, stock lines and distribution records are stored in PostgreSQL (V5).
- Staff can see stock, low-stock lines and the hand-over history, and record a
  distribution that lowers stock with the actor's name.
- Over-distribution, zero quantity and goods leaving a closed warehouse are refused.
- 6 new tests; suite now 113 tests, all passing, including the PostgreSQL migration test.

Still open:
- Unit totals mix different units, so the summary total is approximate.
- No batch, expiry, transfer or return handling.
- No row lock on concurrent distributions; last write wins.
- Stock corrections are not kept in a separate audit log.


---

## 14. Phase 10 update (2026-12-10)

Resolved:
- Administrators and response teams have a charts page with two daily timelines, four
  breakdown lists and an operations snapshot.
- All series come from live records through one read-only route with a 1–90 day window.
- Charts are drawn as plain SVG, so they need no chart library and work offline.
- 4 new tests; suite now 117 tests, all passing including the PostgreSQL migration test.

Still open:
- Days use the server time zone; a report near midnight can land on another date for a
  remote user.
- Response time is a plain mean only.
- No export, no saved report and no comparison of two periods yet.
- Analytics reads every incident, SOS and missing-person row on each call. Fine at demo
  size; a large deployment needs SQL grouping and indexes on the date columns.


---

## 15. Phase 11 update (2026-12-10)

Resolved:
- Every role has a home: a banner with its own tasks, four role numbers and lists for own
  reports, own SOS requests, own missing-person cases and the confirmation queue.
- Staff also see open missions; citizens and volunteers do not receive that list.
- The shared live picture (national KPIs, priority spotlight, incident stream) remains for
  every user, so earlier functions are unchanged.
- Empty cards now give a next step.
- 4 new tests; suite now 121 tests, all passing including the PostgreSQL migration test.

Still open:
- Own lists filter in Java over full tables; add repository queries by username for scale.
- Missions are not split by team.
- No drag-and-drop dashboard or saved layout; the order is fixed.
- The browser still loads all incident rows for the live stream.


---

## 16. Phase 12 update (2026-12-10)

Resolved:
- Every response carries browser security headers: no MIME sniffing, no framing, no
  referrer, a content security policy, a permissions policy and HSTS on HTTPS.
- API responses are never cached.
- Sign-in, registration and other writes have a per-address rate limit with a clear 429
  answer and `Retry-After`.
- 3 new security tests; suite now 124 tests, all passing.
- Live checks confirmed the headers and that the 11th sign-in attempt in a minute is
  refused. The map and dashboard still load under the new CSP.

Still open:
- The limiter is per server and in memory; a cluster needs a shared counter.
- There is no account lockout or captcha after repeated failures.
- No automated browser end-to-end suite yet.
- The CSP allows inline handlers, which is broader than it needs to be.
- Request logs show method, path, status and time, but no alert on a burst of 429s.
