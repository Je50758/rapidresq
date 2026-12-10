-- Phase 9: warehouses, stock and distribution records.
create table warehouses (
    id varchar(255) not null,
    name varchar(255) not null,
    address varchar(255) not null,
    latitude float(53) not null,
    longitude float(53) not null,
    contact_number varchar(255),
    active boolean not null default true,
    created_at timestamp(6),
    primary key (id)
);

create table inventory_items (
    id varchar(255) not null,
    warehouse_id varchar(255) not null,
    name varchar(255) not null,
    category varchar(255) not null check (category in
        ('FOOD','WATER','MEDICINE','SHELTER_KIT','CLOTHING','HYGIENE','EQUIPMENT','OTHER')),
    unit varchar(50) not null,
    quantity integer not null default 0,
    reorder_level integer not null default 0,
    updated_at timestamp(6),
    primary key (id),
    constraint fk_item_warehouse foreign key (warehouse_id) references warehouses (id) on delete cascade
);

create table stock_distributions (
    id varchar(255) not null,
    warehouse_id varchar(255) not null,
    item_id varchar(255) not null,
    item_name varchar(255) not null,
    warehouse_name varchar(255) not null,
    quantity integer not null,
    recipient varchar(255) not null,
    location varchar(255),
    distributed_by varchar(255) not null,
    note varchar(500),
    distributed_at timestamp(6) not null,
    primary key (id)
);

create index idx_warehouse_active on warehouses (active);
create index idx_item_warehouse on inventory_items (warehouse_id);
create index idx_item_category on inventory_items (category);
create index idx_dist_warehouse on stock_distributions (warehouse_id);
create index idx_dist_at on stock_distributions (distributed_at);
