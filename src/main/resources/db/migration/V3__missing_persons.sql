-- Phase 4: missing-person registry, sightings and reunification claims.
create table missing_persons (
    id varchar(255) not null,
    reported_by varchar(255),
    full_name varchar(255) not null,
    age integer,
    gender varchar(255) check (gender in ('MALE','FEMALE','OTHER','UNKNOWN')),
    description varchar(1000),
    last_seen_location varchar(255) not null,
    last_seen_at date,
    status varchar(255) not null check (status in ('MISSING','SIGHTED','FOUND_SAFE','DECEASED','CLOSED')),
    resolution_note varchar(500),
    created_at timestamp(6),
    updated_at timestamp(6),
    resolved_at timestamp(6),
    primary key (id)
);

create table person_sightings (
    id varchar(255) not null,
    person_id varchar(255) not null,
    reported_by varchar(255),
    location varchar(255) not null,
    description varchar(500),
    seen_at date,
    state varchar(255) not null check (state in ('PENDING','VERIFIED','DISMISSED')),
    created_at timestamp(6),
    primary key (id),
    constraint fk_sighting_person foreign key (person_id) references missing_persons (id) on delete cascade
);

create table reunification_claims (
    id varchar(255) not null,
    person_id varchar(255) not null,
    claimant varchar(255),
    relationship varchar(255),
    message varchar(500),
    contact_phone varchar(255),
    state varchar(255) not null check (state in ('PENDING','APPROVED','REJECTED')),
    created_at timestamp(6),
    decided_by varchar(255),
    decided_at timestamp(6),
    decision_note varchar(500),
    primary key (id),
    constraint fk_claim_person foreign key (person_id) references missing_persons (id) on delete cascade
);

create index idx_missing_status on missing_persons (status);
create index idx_missing_name on missing_persons (full_name);
create index idx_missing_created on missing_persons (created_at);
create index idx_sighting_person on person_sightings (person_id);
create index idx_sighting_state on person_sightings (state);
create index idx_claim_person on reunification_claims (person_id);
create index idx_claim_state on reunification_claims (state);
