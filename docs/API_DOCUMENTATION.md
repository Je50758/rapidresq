# RapidResQ — API Reference (baseline, Phase 0)

Base URL: `/api`
Authentication: `Authorization: <token>` or `Authorization: Bearer <token>`.
Tokens come from `POST /api/auth/login` (24 h TTL). Demo tokens exist only when
`RRQ_DEMO_TOKENS=true`. All errors share this shape:

```json
{ "timestamp": "...", "status": 400, "error": "Validation Failed", "message": "location: Location is required for emergency dispatch." }
```

## 1. Authentication — `/api/auth`

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | `/login` | none | Sign in, returns token + role + trust |
| POST | `/register` | none | Create citizen/volunteer account |
| GET | `/me` | user | Current user profile |
| POST | `/logout` | user | Revoke the current token |

## 2. Incidents — `/api/incidents`

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `` | public | All incidents (priority order) |
| GET | `/{id}` | public | One incident |
| GET | `/search` | public | Paged, filtered, sorted summaries (page, size, type, severity, status, q, sort) |
| POST | `` | user | Report incident (type, severity, location, optional lat/lon) |
| POST | `/{id}/confirm` | user | Crowd confirmation (once per account) |
| POST | `/{id}/assign-team` | ADMIN, RESPONSE_TEAM | Dispatch best-fit unit |
| POST | `/{id}/resolve` | ADMIN, RESPONSE_TEAM | Close incident, release unit, create mission report |
| POST | `/{id}/false-alarm` | ADMIN | Mark hoax, penalise reporter |

## 3. Public information — `/api/public`

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/mission-reports` | public | Community reports of resolved incidents |
| GET | `/stats` | public | KPI counters + hotspots |
| GET | `/incidents/map` | public | Map payload: incidents + AI scores, units, shelters |

## 4. Alerts (server-sent events) — `/api/alerts`

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/stream?token=...` | user | Live alert stream |
| GET | `/recent` | user | Last 50 alerts |
| POST | `/test` | ADMIN | Push one demo alert to all open browsers |

## 5. Teams & volunteers — `/api`

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/teams` | public | All response units |
| GET | `/teams/{id}` | public | One unit |
| GET | `/volunteer-types` | public | Volunteer team-type catalogue |
| GET | `/volunteers` | ADMIN, RESPONSE_TEAM | Volunteer registry |
| GET | `/volunteer/inbox` | user | Signals for this volunteer/unit |
| POST | `/volunteer/inbox/{signalId}/ack` | user | Acknowledge a signal |

## 6. Operations — `/api/ops`

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/volunteers` | ADMIN, RESPONSE_TEAM | Registry grouped by type |
| POST | `/volunteers/signal` | ADMIN, RESPONSE_TEAM | Send a signal |
| GET | `/volunteers/signals` | ADMIN | All signals |
| POST | `/incidents/{id}/verify` | ADMIN | Run one structured verification check |
| GET | `/incidents/{id}/verify` | ADMIN | Verification history |
| GET | `/incidents/{id}/ai-verify` | ADMIN, RESPONSE_TEAM | Full AI authenticity breakdown |
| GET | `/mission-reports` | ADMIN, VOLUNTEER | All mission reports |
| GET | `/resources/matched` | ADMIN, VOLUNTEER | Available resources for a disaster type |
| GET | `/teams/nearby` | ADMIN | Units near a point |
| POST | `/teams/{id}/assemble` | ADMIN | Create ad-hoc unit |
| POST | `/teams/{id}/leader` | ADMIN | Set leader |
| POST | `/teams/{id}/skills` | ADMIN | Set skills |
| POST | `/teams/{id}/position` | ADMIN | Update live position |
| POST | `/teams/{id}/mission-lock` | ADMIN | Lock unit to mission |
| POST | `/teams/{id}/demobilize` | ADMIN, RESPONSE_TEAM | Stand unit down |
| POST | `/volunteers/broadcast` | ADMIN, RESPONSE_TEAM | Broadcast to volunteers |

## 7. Team portal — `/api/team-portal`

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | `/volunteers/recruit` | ADMIN, RESPONSE_TEAM | Create volunteer account |
| POST | `/volunteers/{username}/team-type` | ADMIN, RESPONSE_TEAM | Re-assign team type |
| POST | `/volunteers/{username}/activation` | ADMIN, RESPONSE_TEAM | Activate / deactivate |
| GET | `/disaster-area/{incidentId}` | ADMIN, RESPONSE_TEAM | Nearby volunteer units |
| POST | `/dispatch/{incidentId}` | ADMIN, RESPONSE_TEAM | Dispatch volunteer unit + signal |

## 8. Admin — `/api/admin`

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/users` | ADMIN | User list |
| PUT | `/users/{username}/role` | ADMIN | Change role |
| PUT | `/users/{username}/trust` | ADMIN | Set trust score |
| PUT | `/users/{username}/status` | ADMIN | Activate / deactivate |
| PUT | `/incidents/{id}/priority` | ADMIN | Override priority |
| POST | `/incidents/{id}/reassign` | ADMIN | Move to another unit |
| POST | `/incidents/{id}/force-resolve` | ADMIN | Force resolve |
| GET | `/escalation-logs` | ADMIN | 999 escalation records |
| GET | `/audit-logs` | ADMIN | System event log |
| GET | `/donors` | ADMIN | Decrypted donor registry |
| GET | `/analytics` | ADMIN | Counters and distribution |

## 9. Donations & relief — `/api/donations`

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `` | public | All donations |
| GET | `/needs` | public | Relief campaigns |
| GET | `/needs/{id}` | public | One campaign |
| POST | `/contribute` | user | Legacy contribution |
| POST | `/needs/{needId}/contribute` | user | Contribute to a campaign |

## 10. Status codes

| Code | Meaning in this API |
|---|---|
| 200 | OK |
| 201 | Created (registration, report) |
| 400 | Validation / malformed JSON / bad parameter |
| 401 | Missing, invalid or expired token |
| 403 | Role not allowed |
| 404 | Incident, user or URL not found |
| 405 | Wrong HTTP method |
| 409 | Duplicate confirmation or conflict |
| 503 | No eligible team available |

## 11. Paging and filtering

List endpoints return a page envelope:

```json
{
  "items": [ ... ],
  "page": 0,
  "size": 10,
  "totalItems": 5,
  "totalPages": 1,
  "hasNext": false,
  "hasPrevious": false,
  "sort": "priority,desc"
}
```

Rules:
- `page` starts at 0; `size` is 1..100 (default 10).
- Unknown enum filters, bad sizes or bad sort fields return 400.
- `sort` accepts `priority`, `reportedAt`, `severity`, `id`, plus `asc` or `desc`.
- Paged incident summaries exclude reporter identity and include AI score + verdict.

OpenAPI: `/v3/api-docs`; Swagger UI: `/swagger-ui/index.html`.


## 12. SOS requests

A signed-in citizen can ask for immediate help. An SOS is separate from an
incident: it is one person's request, not a shared event. The platform does
**not** contact government emergency services; coordinators work inside RapidResQ.

| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/api/sos` | signed-in user | Create an SOS |
| GET | `/api/sos/my-requests` | signed-in user | Own requests, newest first |
| GET | `/api/sos/{id}` | owner, admin, response team | One request |
| POST | `/api/sos/{id}/cancel` | owner or admin | Cancel before assignment |
| GET | `/api/sos/active` | admin, response team | Open queue |
| GET | `/api/sos/all` | admin, response team | Full history |
| PATCH | `/api/sos/{id}/status` | admin, response team | Advance the request |

Create body:

```json
{
  "category": "MEDICAL",
  "location": "Mirpur 10, Dhaka",
  "description": "Elderly man needs medicine.",
  "affectedPeople": 2,
  "latitude": 23.8067,
  "longitude": 90.3686
}
```

Categories: `MEDICAL`, `RESCUE`, `EVACUATION`, `FOOD_WATER`, `SHELTER`, `OTHER`.

Lifecycle (enforced server-side):

```
SUBMITTED → UNDER_REVIEW → VERIFIED → ASSIGNED → ACKNOWLEDGED → IN_PROGRESS → RESOLVED
        ↘ REJECTED (reason required)      ↘ CANCELLED (owner, before assignment)
```

- A move that is not allowed returns 400 with a clear message.
- `ASSIGNED` needs a real `teamId`; the unit name is stored on the request.
- `REJECTED` needs a `note`.
- Every create and status change raises a live alert. Reporter details stay out of
  public feeds.


## 13. Missing persons and family reunification

Browsing the registry is public. Reporting, sightings and claims need a signed-in
account. Public responses never contain the reporter, claim contacts or unverified
sightings. `DECEASED` and `CLOSED` cases are staff-only.

| Method | Path | Who | Purpose |
|---|---|---|---|
| GET | `/api/missing-persons` | public | Paged registry (`page`, `size`, `status`, `q`) |
| GET | `/api/missing-persons/{id}` | public | One case |
| POST | `/api/missing-persons` | signed-in | Open a case |
| PATCH | `/api/missing-persons/{id}/status` | reporter or staff | Update state |
| GET | `/api/missing-persons/{id}/sightings` | public | Verified sightings only |
| POST | `/api/missing-persons/{id}/sightings` | signed-in | Report a sighting |
| POST | `/api/missing-persons/{id}/claims` | signed-in | Start a reunification claim |
| GET | `/api/missing-persons/{id}/claims` | reporter or staff | Read claims |
| GET | `/api/missing-persons/admin/all` | staff | All cases, with reporter |
| GET | `/api/missing-persons/admin/{id}` | staff | One case, with reporter |
| GET | `/api/missing-persons/admin/{id}/sightings` | staff | All sightings, with reporter |
| PATCH | `/api/missing-persons/admin/{id}/sightings/{sightingId}` | staff | Verify or dismiss |
| PATCH | `/api/missing-persons/admin/{id}/claims/{claimId}` | staff | Approve or reject |

States: `MISSING → SIGHTED → FOUND_SAFE`, plus staff-only `DECEASED` and `CLOSED`.
A new sighting moves a `MISSING` case to `SIGHTED`. Approving a claim marks the case
`FOUND_SAFE` and raises a live alert. A death record needs a note.


## 14. Smart dispatch recommendations

`GET /api/incidents/{id}/dispatch-recommendations` (ADMIN, RESPONSE_TEAM)

Returns the incident, the weights, and one entry per response unit, best first:

```json
{
  "incidentId": "INC-101",
  "disasterType": "FIRE",
  "generatedAt": "2026-12-10 12:00:00",
  "weights": {"distance":0.4,"capability":0.3,"skills":0.15,"resources":0.1,"readiness":0.05},
  "recommendations": [
    {
      "teamId": "TEAM-FB01",
      "teamName": "Dhaka Central Fire Unit 5",
      "eligible": true,
      "score": 75.0,
      "distanceKm": 7.8,
      "breakdown": {"distance":68.8,"capability":100.0,"skills":30.0,"resources":80.0,"readiness":100.0},
      "reasons": ["7.8 km from the incident", "Primary unit for FIRE", "Available now"],
      "status": "AVAILABLE"
    }
  ]
}
```

- `eligible` requires the right capability and an available, unlocked unit.
- Eligible units come first, ordered by score.
- Assignment still uses `POST /api/incidents/{id}/assign-team` (auto) or
  `POST /api/admin/incidents/{id}/reassign` with a `teamId` (manual).


## 15. Notification history and preferences

Every route needs a signed-in user and works only on that user's own rows.
Alerts are grouped into `INCIDENT`, `SOS`, `MISSING_PERSON` and `SYSTEM`.

| Method | Path | Who | Purpose |
|---|---|---|---|
| GET | `/api/notifications?limit=50&unread=true&category=SOS` | signed-in | Own history, newest first |
| GET | `/api/notifications/unread-count` | signed-in | `{ "unread": 3 }` |
| POST | `/api/notifications/{id}/read` | owner | Mark one row read |
| POST | `/api/notifications/read-all` | signed-in | Mark all own rows read, `{ "marked": n }` |
| GET | `/api/notifications/preferences` | signed-in | Own settings |
| PUT | `/api/notifications/preferences` | signed-in | Change settings (partial body allowed) |

Settings body and response:

```json
{
  "inAppEnabled": true,
  "desktopEnabled": true,
  "incidentAlerts": true,
  "sosAlerts": true,
  "missingPersonAlerts": true,
  "minSeverity": "INFO"
}
```

- `minSeverity` must be `INFO`, `SUCCESS`, `WARNING` or `CRITICAL`; any other value is a 400.
- A user with no saved settings receives every alert, so defaults need no setup row.
- Turning a group off stops both the stored row and the live push for that user.
- `GET /api/alerts/recent` remains for compatibility; the bell panel now uses this history.
- Reading another user's notification id returns 404, not 403, so ids do not leak.


## 16. Shelters, hospitals and safe areas

Reading is public. Creating, changing and hiding a facility needs an administrator.
Public routes never return a hidden facility.

| Method | Path | Who | Purpose |
|---|---|---|---|
| GET | `/api/safe-locations?q=&type=&minCapacity=&lat=&lon=&radiusKm=` | public | Active facilities, nearest first when a point is given |
| GET | `/api/safe-locations/types` | public | Type names with labels |
| GET | `/api/safe-locations/{id}` | public | One active facility |
| GET | `/api/safe-locations/admin/all` | ADMIN | Every facility, including hidden ones |
| GET | `/api/safe-locations/admin/{id}` | ADMIN | One facility, including hidden |
| POST | `/api/safe-locations` | ADMIN | Add a facility, returns 201 and a `SAFE-nn` id |
| PUT | `/api/safe-locations/{id}` | ADMIN | Replace the details |
| PATCH | `/api/safe-locations/{id}/active` | ADMIN | Publish or hide, body `{ "active": false }` |

Request body:

```json
{
  "name": "Mohakhali Municipal Shelter",
  "address": "Bondor Thana Road, Mohakhali, Dhaka",
  "type": "SHELTER",
  "latitude": 23.7827,
  "longitude": 90.4004,
  "capacityPersons": 800,
  "contactNumber": "+8801711000999",
  "hasWaterSupply": true,
  "hasMedicalPoint": true,
  "active": true
}
```

- `type` is one of `SHELTER`, `SCHOOL`, `MOSQUE`, `OPEN_FIELD`, `HOSPITAL`,
  `COMMUNITY_CENTER`. An unknown type in a request or filter returns 400.
- Latitude and longitude are required; out-of-range values return 400. A capacity
  below 0 also returns 400.
- `distanceKm` appears only when `lat` and `lon` are valid. Results are sorted by
  distance, or by name when no point is given.
- `active` is optional on an update: when it is left out, the current state stays.


## 17. Offline assets (no REST change)

These static files support offline use. They return files, not JSON.

| Path | Purpose |
|---|---|
| `/sw.js` | Service worker: caches the app shell, skips every `/api/` call, falls back to the offline page |
| `/offline.html` | Shown when a page is not cached and the network is down |

The browser client also keeps a saved-report outbox in IndexedDB (`rrq_offline`).
Saved incident reports go to the normal `POST /api/incidents` route when the
connection returns, so no extra endpoint is needed. Access is unchanged: the send
uses the user's current session token.


## 18. Relief inventory — `/api/inventory`

Every route needs a session. Administrators and response teams can read stock and
record hand-overs. Only administrators add warehouses and stock lines or change a
stock count.

| Method | Path | Who | Purpose |
|---|---|---|---|
| GET | `/summary` | staff | Warehouse, item, unit, low-stock and distributed totals |
| GET | `/warehouses?includeInactive=false` | staff | Warehouses with item and low-stock counts |
| GET | `/warehouses/{id}` | staff | One warehouse |
| GET | `/warehouses/{id}/items` | staff | Stock lines in a warehouse |
| GET | `/items/low-stock` | staff | Lines at or below their reorder level |
| GET | `/distributions?warehouseId=` | staff | Distribution history, newest first |
| POST | `/warehouses` | ADMIN | Add a warehouse, returns a `WH-nn` id |
| PUT | `/warehouses/{id}` | ADMIN | Replace warehouse details |
| PATCH | `/warehouses/{id}/active` | ADMIN | Open or close the warehouse, body `{ "active": false }` |
| POST | `/warehouses/{id}/items` | ADMIN | Add a stock line |
| PATCH | `/items/{id}/stock` | ADMIN | Add stock (`delta` positive) or correct it (negative) |
| POST | `/distributions` | staff | Hand over goods and lower stock |

Stock line body:

```json
{
  "name": "Rice",
  "category": "FOOD",
  "unit": "kg",
  "quantity": 1200,
  "reorderLevel": 300
}
```

Distribution body:

```json
{
  "itemId": "ITM-01",
  "quantity": 150,
  "recipient": "Ward 7 families",
  "location": "Mirpur-10, Dhaka",
  "note": "First flood relief round."
}
```

- `category` is `FOOD`, `WATER`, `MEDICINE`, `SHELTER_KIT`, `CLOTHING`, `HYGIENE`,
  `EQUIPMENT` or `OTHER`.
- A quantity below 0, a bad category, a missing name or unit returns 400.
- A distribution above the stock, a distribution from a closed warehouse, or a stock
  adjustment that would go below zero returns 409.
- `distributedBy` is taken from the session, not from the request body.
- Stock adjustments accept a non-zero signed `delta` and an optional note.


## 19. Analytics series — `/api/analytics`

| Method | Path | Who | Purpose |
|---|---|---|---|
| GET | `/insights?days=14` | ADMIN, RESPONSE_TEAM | Daily timelines, breakdowns and operations snapshot |

`days` must be 1–90. A value outside that range returns 400. A missing token returns
401, and a citizen or volunteer gets 403.

```json
{
  "generatedAt": "2026-12-10T17:36:02",
  "days": 14,
  "incidentTimeline": [
    { "date": "2026-11-27", "reported": 0, "resolved": 0 },
    { "date": "2026-12-10", "reported": 4, "resolved": 0 }
  ],
  "sosTimeline": [
    { "date": "2026-12-10", "created": 0, "resolved": 0 }
  ],
  "incidents": {
    "total": 4, "active": 4, "resolved": 0,
    "byType": { "FIRE": 1, "FLOOD": 1 },
    "bySeverity": { "LOW": 1, "MODERATE": 1, "HIGH": 0, "CRITICAL": 2 },
    "byStatus": { "REPORTED": 4, "VERIFIED": 0 },
    "averageResponseMinutes": 14.5
  },
  "sos": { "total": 0, "open": 0, "resolved": 0, "byStatus": {}, "byCategory": {} },
  "missingPersons": { "total": 0, "byStatus": {} },
  "teams": { "total": 6, "available": 6, "deployed": 0 },
  "inventory": {
    "warehouses": 2, "activeWarehouses": 2, "stockLines": 8,
    "totalUnits": 3530, "lowStock": 2, "distributedUnits": 150
  }
}
```

- A timeline always has exactly `days` points and ends on today.
- An incident counts as reported on the day it was filed and as resolved on the day it
  was closed, so one case can appear in both numbers.
- The endpoint is read-only and does not cache; each call reads the current records.


## 20. My dashboard — `/api/dashboard/me`

Any signed-in role. A missing or expired session returns 401. There is no role
restriction; the response changes with the role.

```json
{
  "username": "citizen1",
  "role": "CITIZEN",
  "trustScore": 75,
  "counts": {
    "activeIncidents": 4, "pendingVerifications": 3, "openSos": 0,
    "openMissing": 0, "lowStock": 2, "teamsAvailable": 6,
    "myReports": 3, "myOpenSos": 0, "myOpenCases": 0
  },
  "myReports": [
    { "id": "INC-104", "disasterType": "EARTHQUAKE", "location": "Armanitola, Old Dhaka",
      "severity": "HIGH", "status": "REPORTED", "reportCount": 1,
      "assignedTeamId": null, "reportedAt": "2026-12-10 16:27" }
  ],
  "mySos": [],
  "myMissingCases": [],
  "helpQueue": [ { "id": "INC-102", "location": "...", "status": "REPORTED" } ],
  "assignedIncidents": [],
  "quickActions": [ { "label": "🚨 Report an emergency", "href": "/report-incident.html" } ]
}
```

- `myReports` only holds incidents where the reporter is this account.
- `helpQueue` lists open `REPORTED` incidents by priority, newest first, at most 5.
  It holds no reporter name, phone number or other personal detail.
- `assignedIncidents` is filled only for ADMIN and RESPONSE_TEAM.
- Short lists are capped: 8 reports, 5 SOS requests, 5 cases and 5 missions.
- `mySos` holds id, category, status, place and time. Description is left out.
- `quickActions` gives the links the dashboard shows for the role.


## 21. Security behaviour

### Response headers

Every response carries these headers:

| Header | Value |
|---|---|
| `X-Content-Type-Options` | `nosniff` |
| `X-Frame-Options` | `DENY` |
| `Referrer-Policy` | `no-referrer` |
| `Cross-Origin-Opener-Policy` | `same-origin` |
| `Permissions-Policy` | `geolocation=(self), camera=(), microphone=()` |
| `Content-Security-Policy` | own files, inline handlers, unpkg Leaflet, map tiles |
| `Strict-Transport-Security` | `max-age=31536000; includeSubDomains`, only on HTTPS |

Every `/api/` response also sends `Cache-Control: no-store` and `Pragma: no-cache`.

### Write rate limit

Each client address gets a 60-second window for writes:

| Path | Default limit |
|---|---|
| `POST /api/auth/login` | 10 a minute |
| `POST /api/auth/register` | 5 a minute |
| Other `POST`, `PUT`, `PATCH`, `DELETE` under `/api/` | 60 a minute |

Reads are not limited. A blocked request returns:

```http
HTTP/1.1 429 Too Many Requests
Retry-After: 60
Content-Type: application/json

{"status":429,"error":"Too Many Requests","message":"Too many requests. Try again in about a minute."}
```

Set `RRQ_RATE_LIMIT=false` to turn the limiter off, or set
`RRQ_RATE_LIMIT_LOGIN`, `RRQ_RATE_LIMIT_REGISTER` and `RRQ_RATE_LIMIT_WRITE` to change the
budgets. The count is in memory on one server.
