# RapidResQ — Database Schema (PostgreSQL)

Phase 1 replaced the in-memory H2 database with PostgreSQL. The schema is owned by
Flyway (`src/main/resources/db/migration`); Hibernate runs with `ddl-auto=validate`
and never changes the schema.

## 1. Runtime

| Item | Value |
|---|---|
| Engine | PostgreSQL 16 |
| Default database | `rapidresq` |
| Test database (migration test) | `rapidresq_test` |
| Schema version | `V1__baseline.sql` |
| History table | `flyway_schema_history` |
| Connection | `RRQ_DB_URL`, `RRQ_DB_USER`, `RRQ_DB_PASSWORD` |

## 2. Tables

12 tables. Entities using single-table inheritance share one table with a discriminator.

| Table | Purpose | Key columns |
|---|---|---|
| `users` | Accounts and roles | `username` PK, `role`, `trust_score`, `active`, `volunteer_team_type` |
| `incidents` | All four disaster types (single table) | `id` PK, `disaster_category`, `severity`, `status`, `priority`, `location`, `latitude`, `longitude`, `report_count`, `reporter_username` |
| `incident_confirmations` | Crowd confirmations per incident | `incident_id` FK, `confirmed_by` |
| `response_teams` | Fire / medical / rescue / volunteer units (single table) | `id` PK, `team_type`, `status`, `base_latitude`, `base_longitude`, `skill_tags` |
| `resources` | Equipment owned by a unit (composition) | `id` PK, `team_id` FK, `type`, `quantity` |
| `verification_checks` | Structured admin verification runs | `check_id` PK, `incident_id`, `method`, `passed`, `notes` |
| `volunteer_signals` | Deployment signals / inbox | `signal_id` PK, `target_username`, `target_team_id`, `status` |
| `mission_reports` | Report generated when an incident is resolved | `report_id` PK, `incident_id` |
| `relief_needs` | Post-disaster campaigns | `need_id` PK, `location`, `target_fundingbdt`, `collected_fundingbdt` |
| `donation_records` | Contributions (donor PII encrypted) | `donation_id` PK, `target_need_id` FK, `donor_name`, `donor_phone_enc` |
| `safe_locations` | Shelters, hospitals, safe areas | `location_id` PK, `type`, `latitude`, `longitude`, `capacity_persons` |
| `escalation_logs` | Simulated 999 escalation records | `escalation_id` PK, `incident_id`, `priority` |

## 3. Relationships

```
users 1---* incidents            (reporter_username)
incidents 1---* incident_confirmations
response_teams 1---* resources
response_teams 0..1---* incidents (assigned_team_id, logical link)
incidents 1---* verification_checks
incidents 1---* mission_reports
incidents 1---* relief_needs  (logical link by incident_id/location)
relief_needs 1---* donation_records (target_need_id FK)
users 1---* volunteer_signals    (target_username, logical link)
```

Only three physical foreign keys exist, matching the JPA mapping:
`donation_records.target_need_id`, `incident_confirmations.incident_id`,
`resources.team_id`. Other links are by value because the entities use string IDs
without JPA associations (kept unchanged to preserve the existing model).

## 4. Indexes

| Index | Use |
|---|---|
| `idx_incidents_status` | Active/queue filters |
| `idx_incidents_severity` | Severity views |
| `idx_incidents_reported_at` | Timeline and 6-hour windows in AI checks |
| `idx_incidents_reporter` | Reporter history / false-alarm count |
| `idx_incidents_priority` | Priority queue ordering |
| `idx_incidents_location` | Grouping by area |
| `idx_incident_confirmations_incident` | Confirmations per incident |
| `idx_response_teams_status` | Availability lists |
| `idx_resources_team` | Resource matching per unit |
| `idx_verification_checks_incident` | Verification history |
| `idx_volunteer_signals_target_user` / `..._team` | Volunteer inbox |
| `idx_donation_records_target_need` / `..._donor` | Campaign totals, donor registry |
| `idx_mission_reports_incident` | Reports per incident |
| `idx_safe_locations_type` | Shelter/hospital finder |
| `idx_users_role` | Admin user filters |

## 5. Migration workflow

```bash
# Apply pending migrations (also happens automatically on app start)
mvn spring-boot:run

# Add a change:
# 1. create V2__your_change.sql in src/main/resources/db/migration
# 2. never edit an applied migration
# 3. start the app; Flyway validates and applies it
```

Rules:
- Migrations run before Hibernate validates the schema.
- `ddl-auto=validate` fails fast if the code and database differ.
- Seed data is still created by `DataInitializer` only when tables are empty, so
  migrations never contain demo rows.

## 6. Backup and restore (production)

- Use managed PostgreSQL backups (daily snapshot + point-in-time recovery) when
  available, or `pg_dump -Fc rapidresq > rapidresq.dump` on a schedule.
- Restore: `pg_restore -d rapidresq rapidresq.dump`.
- Test restores regularly; a backup is only useful if it restores.
- Keep `RRQ_ENCRYPTION_KEY` safe and separate from the database. Without it,
  encrypted donor names cannot be read.

## 7. Verified behaviour

- Flyway created the schema from an empty database: **V1 applied, validate passed**.
- Hibernate `validate` passed against the migrated schema.
- A new incident (INC-105) was reported, the app restarted, and the incident was
  still present with no duplicate seed rows.
- `PostgresMigrationTest` cleans `rapidresq_test`, migrates, validates and checks
  tables and indexes.


---

## `sos_requests` (Phase 3, migration V2)

| Column | Type | Notes |
|---|---|---|
| id | varchar PK | `SOS-1001` style |
| username | varchar | owner |
| category | varchar | MEDICAL, RESCUE, EVACUATION, FOOD_WATER, SHELTER, OTHER |
| description | varchar(1000) | optional note |
| location | varchar | written address |
| latitude / longitude | float8 | 0 when GPS is not shared |
| affected_people | integer | never negative |
| status | varchar | lifecycle state |
| status_note | varchar(500) | reason or coordinator note |
| assigned_team_id / assigned_team_name | varchar | set on ASSIGNED |
| created_at / updated_at / resolved_at | timestamp | audit trail |

Indexes: `idx_sos_status`, `idx_sos_username`, `idx_sos_created`.


---

## Phase 4 tables (migration V3)

`missing_persons`: id, reported_by, full_name, age, gender, description,
last_seen_location, last_seen_at, status, resolution_note, created/updated/resolved
timestamps. Indexes: `idx_missing_status`, `idx_missing_name`, `idx_missing_created`.

`person_sightings`: id, person_id (FK, cascade), reported_by, location, description,
seen_at, state (`PENDING`, `VERIFIED`, `DISMISSED`), created_at.
Indexes: `idx_sighting_person`, `idx_sighting_state`.

`reunification_claims`: id, person_id (FK, cascade), claimant, relationship, message,
contact_phone, state (`PENDING`, `APPROVED`, `REJECTED`), created_at, decided_by,
decided_at, decision_note. Indexes: `idx_claim_person`, `idx_claim_state`.


---

## Phase 6 tables (migration V4)

`user_notifications`: id, username, alert_id, type, category (`INCIDENT`, `SOS`,
`MISSING_PERSON`, `SYSTEM`), title, message, severity (`INFO`, `SUCCESS`, `WARNING`,
`CRITICAL`), reference_id, read_flag, created_at. One row per user per alert.
Indexes: `idx_notif_user_created`, `idx_notif_user_read`, `idx_notif_category`.

`notification_preferences`: username PK, in_app_enabled, desktop_enabled,
incident_alerts, sos_alerts, missing_person_alerts, min_severity, updated_at.
A missing row means every alert is on, so defaults need no seed data.


---

## Phase 7 (no migration)

The shelter finder and staff editor use the existing `safe_locations` table from V1:
location_id PK, name, address, type, latitude, longitude, capacity_persons,
contact_number, has_water_supply, has_medical_point, active, created_timestamp.
No column or index changed in this phase. New rows use ids `SAFE-nn`.


---

## Phase 8 (no migration)

Offline reports wait in the browser's IndexedDB store (`rrq_offline`), not in the
server database, until the connection returns. The server schema is unchanged.


---

## Phase 9 tables (migration V5)

`warehouses`: id, name, address, latitude, longitude, contact_number, active,
created_at. Index: `idx_warehouse_active`.

`inventory_items`: id, warehouse_id (FK, cascade), name, category, unit, quantity,
reorder_level, updated_at. Indexes: `idx_item_warehouse`, `idx_item_category`.

`stock_distributions`: id, warehouse_id, item_id, item_name, warehouse_name,
quantity, recipient, location, distributed_by, note, distributed_at.
Indexes: `idx_dist_warehouse`, `idx_dist_at`. The names are copied into the row so
history survives a rename. `warehouse_id` is not a foreign key, so a record stays
if a warehouse is removed.


## Phase 10 (migration none)

Analytics adds no tables. It reads `incidents`, `sos_requests`, `missing_persons`,
`shelters`, `warehouses`, `inventory_items`, `stock_distributions` and `response_teams`
through the existing columns. Grouping is done in Java, so no new index is needed at
demo size. For a large table, add an index on `incidents(timestamp)`,
`incidents(resolved_timestamp)` and `sos_requests(created_at)`.


## Phase 11 (migration none)

The dashboard reads the existing `incidents`, `sos_requests`, `missing_persons`,
`inventory_items` and `response_teams` tables. No column, table or index changed. If
the own-report filters move into SQL, add indexes on
`incidents(reporter_username)`, `sos_requests(username)` and
`missing_persons(reported_by)`.
