-- Musafir — import places from OpenStreetMap inside the database.
--
-- Same rules as pipeline/categories.py, but runs in Supabase itself through the
-- `http` extension, so no database password or local Python is needed.
-- Run this whole file once in the SQL editor, then call import_osm() once per
-- state and query group (see the examples at the end). Re-running is safe.
--
-- OSM data is © OpenStreetMap contributors, ODbL.

create extension if not exists http with schema extensions;

-- Tag → category rules. First match by `ord` wins (mirrors pipeline/categories.py).
create or replace function osm_classify(t jsonb)
returns table (category place_category, subcategory text)
language sql
immutable
as $$
  select c.cat::place_category, c.k || '=' || (t ->> c.k)
  from (values
    (1,  'waterfall',  'waterway',      array['waterfall']),
    (2,  'waterfall',  'natural',       array['waterfall']),
    (3,  'lake',       'water',         array['lake','pond','reservoir','oxbow']),
    (4,  'mountain',   'natural',       array['peak','volcano','saddle']),
    (5,  'mountain',   'mountain_pass', array['yes']),
    (6,  'trekking',   'route',         array['hiking','foot']),
    (7,  'religious',  'amenity',       array['place_of_worship','monastery']),
    (8,  'religious',  'historic',      array['wayside_shrine']),
    (9,  'heritage',   'historic',      array['castle','fort','monument','ruins','archaeological_site','palace','city_gate']),
    (10, 'heritage',   'tourism',       array['museum','gallery']),
    (11, 'scenic',     'tourism',       array['viewpoint','picnic_site']),
    (12, 'scenic',     'boundary',      array['national_park','protected_area']),
    (13, 'scenic',     'leisure',       array['nature_reserve','park','garden']),
    (14, 'scenic',     'natural',       array['glacier','valley','meadow']),
    (15, 'activity',   'sport',         array['paragliding','skiing','canoe','rafting','climbing','zipline']),
    (16, 'activity',   'tourism',       array['theme_park','zoo','aquarium']),
    (17, 'activity',   'leisure',       array['water_park','adventure_park']),
    (18, 'stay',       'tourism',       array['hotel','motel','guest_house','hostel','chalet','camp_site','alpine_hut','apartment','wilderness_hut']),
    (19, 'food',       'amenity',       array['restaurant','cafe','fast_food','food_court','bar','pub']),
    (20, 'attraction', 'tourism',       array['attraction'])
  ) as c(ord, cat, k, vals)
  where t ->> c.k = any (c.vals)
  order by c.ord
  limit 1;
$$;

-- Fetch one Overpass query group for one state and upsert the named places.
-- Returns the number of rows inserted or updated.
drop function if exists import_osm(text, text, text[]);

create or replace function import_osm(
  p_state    text,
  p_iso      text,
  p_filters  text[],
  p_endpoint text default 'https://overpass-api.de/api/interpreter'  -- any Overpass API endpoint
)
returns integer
language plpgsql
as $$
declare
  attempt integer;
  q    text;
  resp extensions.http_response;
  n    integer;
begin
  perform extensions.http_set_curlopt('CURLOPT_TIMEOUT', '900');
  q := '[out:json][timeout:900];area["ISO3166-2"="' || p_iso || '"]->.s;('
       || (select string_agg(f || '(area.s);', '') from unnest(p_filters) f)
       || ');out center tags;';

  -- The public server is often busy (429/502/503/504): retry with growing waits.
  for attempt in 1..6 loop
    select * into resp
    from extensions.http_post(
      p_endpoint,
      'data=' || extensions.urlencode(q),
      'application/x-www-form-urlencoded'
    );
    exit when resp.status = 200 or resp.status not in (429, 502, 503, 504);
    perform pg_sleep(10 * attempt);
  end loop;
  if resp.status <> 200 or left(ltrim(resp.content), 1) <> '{' then
    raise exception 'Overpass returned %: %', resp.status,
      left(regexp_replace(resp.content, '<[^>]+>', ' ', 'g'), 300);
  end if;

  insert into places as p (osm_type, osm_id, name, name_hi, category, subcategory, state,
                           location, elevation_m, wikidata, wikipedia, website, tags, updated_at)
  select distinct on (e ->> 'type', (e ->> 'id')::bigint)
    e ->> 'type',
    (e ->> 'id')::bigint,
    trim(coalesce(e -> 'tags' ->> 'name:en', e -> 'tags' ->> 'name')),
    e -> 'tags' ->> 'name:hi',
    c.category,
    c.subcategory,
    p_state,
    st_setsrid(st_makepoint(
      coalesce((e ->> 'lon')::float8, (e -> 'center' ->> 'lon')::float8),
      coalesce((e ->> 'lat')::float8, (e -> 'center' ->> 'lat')::float8)), 4326)::geography,
    case when (e -> 'tags' ->> 'ele') ~ '^\s*-?[0-9][0-9,]*(\.[0-9]+)?\s*m?\s*$'
         then round(regexp_replace(e -> 'tags' ->> 'ele', '[^0-9.-]', '', 'g')::numeric)::int
    end,
    e -> 'tags' ->> 'wikidata',
    e -> 'tags' ->> 'wikipedia',
    coalesce(e -> 'tags' ->> 'website', e -> 'tags' ->> 'contact:website'),
    e -> 'tags',
    now()
  from jsonb_array_elements(resp.content::jsonb -> 'elements') e
  cross join lateral osm_classify(e -> 'tags') c
  where coalesce(e -> 'tags' ->> 'name:en', e -> 'tags' ->> 'name') is not null
    and coalesce(e ->> 'lat', e -> 'center' ->> 'lat') is not null
  on conflict (osm_type, osm_id) do update set
    name        = excluded.name,
    name_hi     = excluded.name_hi,
    category    = excluded.category,
    subcategory = excluded.subcategory,
    state       = excluded.state,
    location    = excluded.location,
    elevation_m = excluded.elevation_m,
    wikidata    = excluded.wikidata,
    wikipedia   = excluded.wikipedia,
    website     = excluded.website,
    tags        = excluded.tags,
    updated_at  = now()
  where p.curated = false;

  get diagnostics n = row_count;
  return n;
end;
$$;

-- These functions make outbound web requests: keep them away from the public API.
revoke all on function import_osm(text, text, text[], text) from public, anon, authenticated;
revoke all on function osm_classify(jsonb) from public, anon, authenticated;

-- Usage: run one call at a time in the SQL editor; each takes up to a few minutes.
-- The filter list for each group is QUERY_GROUPS in pipeline/categories.py. Example (nature, abbreviated):
-- select import_osm('HP', 'IN-HP', array['nwr["waterway"="waterfall"]["name"]', 'node["natural"~"^(peak|volcano|saddle)$"]["name"]']);
-- State codes: HP = IN-HP (Himachal Pradesh), UT = IN-UK (Uttarakhand; OSM tags it IN-UK).
