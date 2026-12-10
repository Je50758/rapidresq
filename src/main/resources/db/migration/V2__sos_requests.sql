-- Phase 3: citizen SOS requests.
create table sos_requests (
    id varchar(255) not null,
    username varchar(255),
    category varchar(255) check (category in ('MEDICAL','RESCUE','EVACUATION','FOOD_WATER','SHELTER','OTHER')),
    description varchar(1000),
    location varchar(255),
    latitude float(53) not null,
    longitude float(53) not null,
    affected_people integer not null,
    status varchar(255) check (status in ('SUBMITTED','UNDER_REVIEW','VERIFIED','ASSIGNED','ACKNOWLEDGED','IN_PROGRESS','RESOLVED','REJECTED','CANCELLED')),
    status_note varchar(500),
    assigned_team_id varchar(255),
    assigned_team_name varchar(255),
    created_at timestamp(6),
    updated_at timestamp(6),
    resolved_at timestamp(6),
    primary key (id)
);

create index idx_sos_status on sos_requests (status);
create index idx_sos_username on sos_requests (username);
create index idx_sos_created on sos_requests (created_at);
