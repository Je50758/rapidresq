-- RapidResQ baseline schema (Phase 1).
-- Generated from the JPA entity model, then indexed for the query patterns in the services.
-- Flyway owns this schema; Hibernate runs with ddl-auto=validate.

create table donation_records (amountbdt float(53) not null, anonymous boolean not null, timestamp timestamp(6), donation_id varchar(255) not null, donor_address_enc varchar(255), donor_name varchar(255), donor_phone_enc varchar(255), donor_username varchar(255), payment_channel varchar(255), relief_item varchar(255), relief_need_id varchar(255), target_need_id varchar(255), primary key (donation_id));
create table escalation_logs (priority float(53) not null, timestamp timestamp(6), disaster_type varchar(255) check (disaster_type in ('FIRE','FLOOD','ACCIDENT','EARTHQUAKE')), escalation_id varchar(255) not null, incident_id varchar(255), location varchar(255), simulated_agency varchar(255), transmission_status varchar(255), primary key (escalation_id));
create table incident_confirmations (confirmed_by varchar(255), incident_id varchar(255) not null);
create table incidents (chemical_or_gas_hazard boolean, collapsed_buildings_count integer, fire_alarm_level integer, highway_or_train boolean, injured_count integer not null, latitude float(53) not null, longitude float(53) not null, magnitude_richter float(53), priority float(53) not null, report_count integer not null, reporter_trust_score integer not null, stranded_people_count integer, vehicles_involved integer, water_level_meters float(53), resolved_timestamp timestamp(6), timestamp timestamp(6), disaster_category varchar(31) not null, description varchar(2000), assigned_team_id varchar(255), id varchar(255) not null, location varchar(255), reporter_username varchar(255), severity varchar(255) check (severity in ('LOW','MODERATE','HIGH','CRITICAL')), status varchar(255) check (status in ('REPORTED','VERIFIED','IN_PROGRESS','RESOLVED')), primary key (id));
create table mission_reports (teams_deployed_count integer not null, total_injured_handled integer not null, verification_checks_passed integer not null, volunteer_signals_sent integer not null, generated_at timestamp(6), summary varchar(2000), available_resources_json varchar(4000), disaster_type varchar(255) check (disaster_type in ('FIRE','FLOOD','ACCIDENT','EARTHQUAKE')), generated_by varchar(255), incident_id varchar(255), location varchar(255), report_id varchar(255) not null, primary key (report_id));
create table relief_needs (collected_fundingbdt float(53) not null, collected_packages_count integer not null, target_fundingbdt float(53) not null, target_packages_count integer not null, created_timestamp timestamp(6), description varchar(2000), disaster_type varchar(255) check (disaster_type in ('FIRE','FLOOD','ACCIDENT','EARTHQUAKE')), incident_id varchar(255), location varchar(255), need_id varchar(255) not null, primary_relief_package varchar(255), status varchar(255) check (status in ('ACTIVE','FULFILLED')), primary key (need_id));
create table resources (quantity integer not null, id varchar(255) not null, name varchar(255), operational_condition varchar(255), team_id varchar(255), type varchar(255) check (type in ('VEHICLE','EQUIPMENT','HEAVY_EQUIPMENT','MEDICAL_UNIT','RESCUE_GEAR','COMMUNICATION_KIT')), primary key (id));
create table response_teams (base_latitude float(53) not null, base_longitude float(53) not null, geofence_radius_meters integer, heavy_debris_extraction_certified boolean, intensive_care_unit_equipped boolean, ladder_reach_meters integer, last_latitude float(53) not null, last_longitude float(53) not null, member_count integer, mission_locked boolean not null, paramedic_count integer, volunteer_member_count integer, water_rescue_certified boolean, team_type varchar(31) not null, skill_tags varchar(500), base_station varchar(255), community_district varchar(255), contact_number varchar(255), current_incident_id varchar(255), id varchar(255) not null, leader_name varchar(255), name varchar(255), status varchar(255) check (status in ('AVAILABLE','ASSIGNED','BUSY','STANDBY')), volunteer_team_type varchar(255) check (volunteer_team_type in ('MEDICAL_AID','RESCUE','LOGISTICS','COMMUNICATION','FIRE_SUPPORT')), primary key (id));
create table safe_locations (active boolean not null, capacity_persons integer not null, has_medical_point boolean not null, has_water_supply boolean not null, latitude float(53) not null, longitude float(53) not null, created_timestamp timestamp(6), address varchar(255), contact_number varchar(255), location_id varchar(255) not null, name varchar(255), type varchar(255) check (type in ('SHELTER','SCHOOL','MOSQUE','OPEN_FIELD','HOSPITAL','COMMUNITY_CENTER')), primary key (location_id));
create table users (active boolean not null, trust_score integer not null, password_hash varchar(255), role varchar(255) check (role in ('ADMIN','RESPONSE_TEAM','VOLUNTEER','CITIZEN')), username varchar(255) not null, volunteer_team_type varchar(255) check (volunteer_team_type in ('MEDICAL_AID','RESCUE','LOGISTICS','COMMUNICATION','FIRE_SUPPORT')), primary key (username));
create table verification_checks (passed boolean not null, checked_at timestamp(6), notes varchar(1000), check_id varchar(255) not null, checked_by_admin varchar(255), incident_id varchar(255), method varchar(255) check (method in ('GPS_PINGS','EMERGENCY_CONTACTS','DOUBLE_CALLING','RADAR_AUDITS','SENSOR_MATCHED','THERMAL_SCANS','MULTI_WITNESSING','USER_PROMPTS','DRONE_SWEEPS','METHANE_LAYOUT')), primary key (check_id));
create table volunteer_signals (acknowledged_at timestamp(6), sent_at timestamp(6), message varchar(1000), incident_id varchar(255), location varchar(255), sent_by_admin varchar(255), signal_id varchar(255) not null, signal_type varchar(255) check (signal_type in ('DEPLOYMENT_CONFIRMED','STANDBY','MOVE_TO_LOCATION','STAND_DOWN','BROADCAST')), status varchar(255) check (status in ('SENT','ACKNOWLEDGED')), target_team_id varchar(255), target_username varchar(255), primary key (signal_id));

alter table if exists donation_records add constraint FK5tmi3sjsvu5mx4f50hdhwu445 foreign key (target_need_id) references relief_needs;
alter table if exists incident_confirmations add constraint FK199e8oboocda33q1ns19myx6x foreign key (incident_id) references incidents;
alter table if exists resources add constraint FKgwoh5na6pnv2ofy3e9klqtdp1 foreign key (team_id) references response_teams;

-- Query indexes (maps, queues, admin lists, per-user inboxes)
create index idx_incidents_status on incidents (status);
create index idx_incidents_severity on incidents (severity);
create index idx_incidents_reported_at on incidents (timestamp);
create index idx_incidents_reporter on incidents (reporter_username);
create index idx_incidents_priority on incidents (priority desc);
create index idx_incidents_location on incidents (location);
create index idx_incident_confirmations_incident on incident_confirmations (incident_id);
create index idx_response_teams_status on response_teams (status);
create index idx_resources_team on resources (team_id);
create index idx_verification_checks_incident on verification_checks (incident_id);
create index idx_volunteer_signals_target_user on volunteer_signals (target_username);
create index idx_volunteer_signals_target_team on volunteer_signals (target_team_id);
create index idx_donation_records_target_need on donation_records (target_need_id);
create index idx_donation_records_donor on donation_records (donor_username);
create index idx_mission_reports_incident on mission_reports (incident_id);
create index idx_safe_locations_type on safe_locations (type);
create index idx_users_role on users (role);
