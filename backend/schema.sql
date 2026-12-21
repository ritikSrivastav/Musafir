-- Musafir — Phase 1 database schema
-- Run once in the Supabase SQL editor (Dashboard → SQL Editor → New query).
-- Safe to re-run: every statement is idempotent.

create extension if not exists postgis;
create extension if not exists pg_trgm;

-- Discovery categories shown as chips in the app.
do $$ begin
  create type place_category as enum (
    'scenic', 'religious', 'trekking', 'mountain', 'lake', 'waterfall',
    'heritage', 'attraction', 'activity', 'stay', 'food'
  );
exception when duplicate_object then null;
end $$;

create table if not exists places (
  id           bigserial primary key,
  osm_type     text not null check (osm_type in ('node', 'way', 'relation')),
  osm_id       bigint not null,
  name         text not null,
  name_hi      text,
  category     place_category not null,
  subcategory  text,                       -- the OSM tag that matched, e.g. 'tourism=viewpoint'
  state        text not null,              -- 'HP', 'UT', later every state code
  location     geography(Point, 4326) not null,
  elevation_m  integer,
  wikidata     text,
  wikipedia    text,
  website      text,
  tags         jsonb not null default '{}'::jsonb,
  source       text not null default 'osm',
  curated      boolean not null default false,  -- true = hand-edited, the importer won't overwrite
  updated_at   timestamptz not null default now(),
  unique (osm_type, osm_id)
);

create index if not exists places_location_idx  on places using gist (location);
create index if not exists places_name_trgm_idx on places using gin (name gin_trgm_ops);
create index if not exists places_category_idx  on places (category);
create index if not exists places_state_idx     on places (state);

-- Anyone may read places; only the service role (pipeline) writes.
alter table places enable row level security;
do $$ begin
  create policy "places are public" on places for select using (true);
exception when duplicate_object then null;
end $$;

-- Search by name, category and/or distance from a point.
-- Called from the app as POST /rest/v1/rpc/search_places
create or replace function search_places(
  p_q         text             default null,
  p_cat       place_category   default null,
  p_lat       double precision default null,
  p_lng       double precision default null,
  p_radius_km double precision default 50,
  p_limit     integer          default 30
)
returns table (
  id          bigint,
  name        text,
  category    place_category,
  subcategory text,
  state       text,
  lat         double precision,
  lng         double precision,
  distance_km double precision,
  score       real
)
language sql
stable
as $$
  select
    p.id,
    p.name,
    p.category,
    p.subcategory,
    p.state,
    st_y(p.location::geometry)                                   as lat,
    st_x(p.location::geometry)                                   as lng,
    case when p_lat is null or p_lng is null then null
         else st_distance(p.location, st_setsrid(st_makepoint(p_lng, p_lat), 4326)::geography) / 1000.0
    end                                                          as distance_km,
    case when p_q is null then 0::real else similarity(p.name, p_q) end as score
  from places p
  where (p_cat is null or p.category = p_cat)
    and (p_q is null or p.name ilike '%' || p_q || '%' or p.name % p_q)
    and (p_lat is null or p_lng is null
         or st_dwithin(p.location, st_setsrid(st_makepoint(p_lng, p_lat), 4326)::geography, p_radius_km * 1000.0))
  order by score desc, distance_km asc nulls last, p.name
  limit least(greatest(p_limit, 1), 100);
$$;

grant execute on function search_places(text, place_category, double precision, double precision, double precision, integer) to anon, authenticated;
