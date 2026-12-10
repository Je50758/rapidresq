# RapidResQ — Full Project Summary

Prepared: 10 December 2026
Project: RapidResQ, disaster response platform for Bangladesh
Code folder: `app/RapidResQ/DisasterResponseManagementSystem`

---

## 1. What the project is

RapidResQ is a web platform for disaster response. Citizens report emergencies and ask
for help. Volunteers confirm reports. Response teams receive ranked dispatch advice.
Administrators run the operation, shelters, missing-person cases, stock and analytics.

The system is a Spring Boot application with a browser client. It uses PostgreSQL for
data and keeps people in the loop: the artificial-intelligence part gives advice, and a
person approves the action.

At the end of the work:

| Item | Count |
|---|---|
| Java source files | 141 |
| REST controllers | 16 |
| REST endpoint mappings | 110 |
| Database migrations (Flyway) | 5 |
| Static pages | 23 |
| Test classes | 19 |
| Automated tests | **124, all passing** |

---

## 2. Technology

- Java 21 and Spring Boot 3.3.4.
- Spring Data JPA with PostgreSQL 16. Flyway owns the schema; Hibernate only validates it.
- H2 in-memory database for fast tests. One test runs the real PostgreSQL migrations.
- BCrypt password hashes. Bearer tokens held in memory with a 24-hour life.
- AES-256-GCM encryption for donor names.
- Plain HTML, CSS and JavaScript in the browser. No front-end build step.
- Leaflet and OpenStreetMap for maps; server-sent events for live alerts.
- Charts drawn as plain SVG, so the analytics page needs no chart library.
- OpenAPI description at `/v3/api-docs` and Swagger UI at `/swagger-ui/index.html`.

---

## 3. Phase history

Tests grew from 62 at the audit to 124 at the end.

| Phase | Work | Tests after |
|---|---|---|
| 0 — Stabilise and audit | Full audit, secrets from environment, demo switches, safe error messages, request logging, documentation set | 62 |
| 1 — PostgreSQL and API standards | PostgreSQL, Flyway, 17 indexes, `ddl-auto=validate`, module split, DTOs, paging, OpenAPI | 70 |
| 2 — Interactive map | Leaflet map, filters, pin details, AI score, safe areas, team markers | 70 |
| 3 — SOS | One-tap SOS, staff queue, enforced status steps, alerts | 79 |
| 4 — Missing persons | Registry, sightings, reunification claims, public privacy rules | 88 |
| 5 — Smart dispatch | Weighted, explainable ranking of units; auto-assign uses the top unit | 92 |
| 6 — Notifications | Stored per-user history, read state, preferences, live stream | 97 |
| 7 — Shelters and hospitals | Public finder with filters and distance; staff add, edit and hide | 102 |
| 8 — Offline and accessibility | Offline shell, saved-report outbox, skip link, high contrast, Bangla navigation | 107 |
| 9 — Inventory and recovery | Warehouses, stock lines, low-stock list, distribution records | 113 |
| 10 — Analytics | Daily timelines, breakdown charts, operations snapshot | 117 |
| 11 — Role dashboards | A home for each role with own reports, tasks and counts | 121 |
| 12 — Security hardening | Browser security headers, no-cache API answers, write rate limits | **124** |

Phase 2 is listed as "mostly done" in the tracker. Search boxes, a nearby filter and a
heat map layer are still open. Every other phase is complete.

---

## 4. Features

### 4.1 Accounts and access

- Register, sign in and sign out.
- Four roles: citizen, volunteer, response team and administrator.
- Administrators can deactivate an account, which also ends its sessions.
- Trust score per account. A confirmed report adds 5 points; a false alarm removes 20.
- Fixed demo tokens and demo accounts can be switched off for production.

### 4.2 Incidents

- Four incident types: fire, flood, accident and earthquake. Each type has its own
  fields and its own priority formula.
- Reports carry place, severity, injured count, description and optional map point.
- Three separate citizen confirmations move a report to "verified".
- Administrators can run weighted verification checks.
- Administrators and response teams dispatch a unit and close the case.
- A closed case creates a public mission report and a relief campaign.
- A false-alarm mark releases the unit and lowers the reporter's trust score.
- Paged search by type, severity, status, text and sort order.

### 4.3 Map

- Live map with incident pins, response units and safe areas.
- Filters and pin details, including the AI authenticity score.
- Address text is placed with an offline gazetteer when there is no GPS point.
- The report form has a map pin picker and a "use my location" button.

### 4.4 SOS

- One-tap request with category, place, GPS point and number of people.
- Enforced status steps from submitted to resolved, with a note each time.
- Staff queue with acknowledge, assign, on-the-way, resolve and reject.
- The requester sees a status timeline and can cancel.

### 4.5 Missing persons and reunification

- Public registry with paging, status filter and name or place search.
- A reporter can open a case and mark a person found safe.
- Staff verify sightings, record a death, close a case, and approve or reject claims.
- Public views hide reporter names, contact numbers and unverified sightings.

### 4.6 Dispatch

- Every unit is scored on five parts: distance 40%, capability 30%, skills 15%,
  resources 10% and readiness 5%.
- Each recommendation shows the total and the five parts with short reasons.
- Auto-assign picks the highest-ranked unit that is free and in scope.
- The dispatch page shows score bars and an assign button.

### 4.7 Alerts and notifications

- Live alerts over server-sent events, a bell panel, toasts and desktop pop-ups.
- Every alert is stored once per user who wants that group.
- Three preference groups, a lowest severity, and switches for history and pop-ups.
- Unread count, mark one read, mark all read.

### 4.8 Shelters and hospitals

- Public finder with text, type, minimum capacity and distance filters.
- Hidden facilities do not appear to the public.
- Staff can add, edit, publish and hide a facility.
- Call link and map link on each facility.

### 4.9 Offline and accessibility

- Service worker caches the app shell and the main pages.
- API answers are never cached. The app shows real data or a clear error.
- A saved-report outbox keeps incident reports in the browser when offline and sends
  them when the connection returns.
- Skip link, visible keyboard focus, labels for icon buttons and live regions.
- High-contrast mode, Bangla and English navigation, and reduced-motion support.

### 4.10 Inventory and recovery

- Warehouses with address, point, contact and open or closed state.
- Stock lines with category, unit, quantity and reorder level.
- Low-stock list based on the reorder level.
- A hand-over lowers stock and writes a record with copied names, actor and time.
- Over-quantity, zero quantity and closed-warehouse hand-overs are refused.
- Stock can be added or corrected with a signed change.

### 4.11 Analytics

- Two daily timelines: incidents reported and resolved, SOS created and resolved.
- Breakdowns by type, severity, status, SOS category and missing-person state.
- Operations snapshot: warehouses, stock lines, units, teams, open SOS and open cases.
- 7, 14 or 30 day window, with refresh every minute.

### 4.12 Role dashboards

- Every role lands on a home with its own actions and four numbers.
- Cards for own reports, own SOS requests, own missing-person cases and the
  confirmation queue. Staff also see open missions.
- The national picture stays below the role area, so every user sees the live operation.

---

## 5. Data and APIs

Five migrations build the schema:

1. `V1__baseline.sql` — accounts, incidents, teams, resources, safe locations,
   donations, mission reports.
2. `V2__sos_requests.sql` — SOS requests.
3. `V3__missing_persons.sql` — missing persons, sightings and claims.
4. `V4__notifications.sql` — notification history and preferences.
5. `V5__inventory.sql` — warehouses, stock lines and distributions.

Rules that hold across the code:

- Flyway owns the schema. Hibernate validates and never creates tables.
- Roles are checked on the server for every protected route.
- Public routes return limited views. Reporter names, contacts and claim messages stay
  out of public answers.
- Demo seed data runs only when a table is empty.
- Every list has paging or a clear cap.

API groups: auth, users, incidents, verification, teams, volunteers, resources, public,
SOS, missing persons, notifications, shelters, inventory, analytics, dashboard, alerts.
The full route list is in `docs/API_DOCUMENTATION.md`.

---

## 6. Security

- BCrypt password hashes with a salt per user.
- Donor names encrypted with AES-256-GCM and a random IV.
- Session tokens expire after 24 hours. A deactivated account loses access at once.
- Security headers on every answer:
  - no MIME sniffing,
  - no framing,
  - no referrer,
  - strict transport security on HTTPS,
  - a content security policy limited to this site, the map library and map tiles,
  - camera and microphone blocked, location limited to this site.
- API answers are marked `no-store`, so personal data is not cached.
- Write rate limit for each address in a 60-second window: sign-in 10, registration 5,
  other writes 60. A blocked call gets 429 with `Retry-After`.
- Error answers use safe messages. Server details stay in the server log.
- Request logs show method, path, status and time. They never log the query string,
  headers or bodies.

---

## 7. Test evidence

- **124 automated tests, 0 failures, 0 errors, 0 skipped.**
- 19 test classes cover sign-in and roles, incidents, admin actions, privacy, paging,
  SOS, missing persons, dispatch, notifications, shelters, offline helpers, inventory,
  analytics, dashboards and security.
- `PostgresMigrationTest` applies all five migrations to a real PostgreSQL database and
  checks the tables and indexes. It runs when `RRQ_TEST_DB_URL` is set.
- Manual browser checks were done for each page phase: map, SOS, missing persons,
  dispatch, notifications, shelters, offline and accessibility, inventory, analytics,
  role dashboards.
- Load check at the start: 500 parallel readers with no errors, about 600 requests a
  second. Sign-in is the slowest path at about 22 a second.

---

## 8. Known limits

### Data and scale

- The analytics and dashboard code reads whole tables in Java and then filters. This is
  fine for a demo. A large deployment needs grouped database queries and indexes on the
  date and username columns.
- The rate limiter is in memory on one server. A restart clears it, and two servers do
  not share a count. A cluster needs a shared store such as Redis.
- No bulk import, no export and no saved reports.
- No audit table for stock corrections. Only distributions are recorded.
- Notification rows are kept forever; there is no clean-up job.

### Domain gaps

- Artificial intelligence is a fixed local scorer, not the planned Python service with
  text classification, duplicate grouping and image analysis.
- Dispatch ranking uses straight-line distance, not road distance or live traffic.
  Weights are fixed in code.
- SOS and dispatch are internal. There is no SMS, push, email or government link, and
  no auto-call to 999.
- Missing persons are text only. No photos, no duplicate-person detection, and no
  message is sent to either family on a claim decision.
- The map has no search box, no "near me" filter and no heat layer yet. Phase 2 is
  mostly done.
- Shelters show a capacity number, not a live occupancy count. Coordinates are typed by
  staff, with no point picker.

### Front end

- The content security policy allows inline scripts because the pages use inline
  handlers.
- Bangla covers the shared navigation and the landing page. Other page bodies are in
  English.
- The offline copy covers pages visited before. Only incident reports are queued; SOS,
  missing-person cases and donations need a connection.
- The dashboard loads all incident rows in the browser for the live stream.
- The dashboard lists are capped at 5 to 8 rows, and the card order is fixed.
- Assigned missions are not split by team. All staff see the same list.

### Operations and testing

- There is no automated browser end-to-end suite and no performance suite in CI.
- No account lockout or captcha after repeated sign-in failures.
- No container image, no CI pipeline and no backup or restore runbook.
- Tokens live in memory, so a restart signs everyone out.
- A reverse proxy must pass the real client address; the app does not trust a forwarded
  header from the caller.
- The average response time is a plain mean. Days use the server's time zone.

---

## 9. How to run the demo

1. Start PostgreSQL on port 5433, or set `RRQ_DB_URL`.
2. In the project folder, run `mvn spring-boot:run`.
3. Open `http://localhost:8080`.
4. Use a demo account:
   - admin / admin123
   - citizen1 / pass123
   - volunteer1 / pass123
   - team1 / pass123
5. Demo tokens also work, for example `token-admin-123`, when
   `RRQ_DEMO_TOKENS=true`.

For production: set `RRQ_ENCRYPTION_KEY`, turn `RRQ_DEMO_TOKENS` off, use a strong
database password, and run behind HTTPS.

Demo seed contains: demo accounts, four incidents, six response teams, safe locations,
two warehouses with eight stock lines, one stock hand-over, shelters and sample data
for the earlier modules.

---

## 10. Hand-in file list

- `README.md` — overview, run steps and environment variables.
- `docs/PROJECT_AUDIT.md` — audit, feature matrix, security findings and debt.
- `docs/IMPLEMENTATION_PROGRESS.md` — every phase, what changed and its limits.
- `docs/API_DOCUMENTATION.md` — every route, auth rule and body shape.
- `docs/DATABASE_SCHEMA.md` — tables, keys, indexes and migrations.
- `docs/TESTING_REPORT.md` — test counts and manual checks for every phase.
- `docs/DEPLOYMENT_GUIDE.md` — environment, database setup and deployment steps.
- `src/` — full source, migrations, pages and tests.
- Project zip: `files/RapidResQ-Complete-Project.zip`.

---

## 11. Short conclusion

The project delivers the planned citizen-to-command flow: report, confirm, rank,
dispatch, resolve, shelter and feed survivors. All twelve roadmap phases are complete,
except the optional map extras in Phase 2. 124 automated tests pass, including a real
PostgreSQL migration test. The limits above are honest scale and integration gaps, not
broken features.
