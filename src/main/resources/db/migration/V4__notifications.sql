-- Phase 6: per-user notification history and notification preferences.
create table user_notifications (
    id varchar(255) not null,
    username varchar(255) not null,
    alert_id varchar(255),
    type varchar(255) not null,
    category varchar(255) not null check (category in ('INCIDENT','SOS','MISSING_PERSON','SYSTEM')),
    title varchar(255) not null,
    message varchar(1000),
    severity varchar(255) not null check (severity in ('INFO','SUCCESS','WARNING','CRITICAL')),
    reference_id varchar(255),
    read_flag boolean not null default false,
    created_at timestamp(6) not null,
    primary key (id)
);

create table notification_preferences (
    username varchar(255) not null,
    in_app_enabled boolean not null default true,
    desktop_enabled boolean not null default true,
    incident_alerts boolean not null default true,
    sos_alerts boolean not null default true,
    missing_person_alerts boolean not null default true,
    min_severity varchar(255) not null default 'INFO'
        check (min_severity in ('INFO','SUCCESS','WARNING','CRITICAL')),
    updated_at timestamp(6),
    primary key (username)
);

create index idx_notif_user_created on user_notifications (username, created_at);
create index idx_notif_user_read on user_notifications (username, read_flag);
create index idx_notif_category on user_notifications (category);
