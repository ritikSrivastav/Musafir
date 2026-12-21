"""Import named travel places from OpenStreetMap into the Supabase `places` table.

Usage:
    export DATABASE_URL="postgresql://postgres:<password>@db.<project>.supabase.co:5432/postgres"
    python osm_import.py --state HP UT              # fetch from Overpass and upsert
    python osm_import.py --state HP --dry-run       # fetch and write places_HP.json, no database
    python osm_import.py --state HP --input raw.json  # use a saved Overpass response

OSM data is © OpenStreetMap contributors, ODbL. Show that credit in the app.
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import time
from pathlib import Path

import requests

from categories import QUERY_GROUPS, STATES, classify

OVERPASS_URL = os.environ.get("OVERPASS_URL", "https://overpass-api.de/api/interpreter")
USER_AGENT = "musafir-importer/0.1 (personal project)"
PAUSE_SECONDS = 20  # be polite to the public Overpass server between queries


def build_query(iso_code: str, filters: list[str]) -> str:
    body = "\n".join(f"  {f}(area.s);" for f in filters)
    return (
        "[out:json][timeout:900];\n"
        f'area["ISO3166-2"="{iso_code}"]->.s;\n'
        "(\n"
        f"{body}\n"
        ");\n"
        "out center tags;"
    )


def fetch(query: str) -> dict:
    resp = requests.post(
        OVERPASS_URL,
        data={"data": query},
        headers={"User-Agent": USER_AGENT},
        timeout=960,
    )
    resp.raise_for_status()
    return resp.json()


def parse_elevation(raw: str | None) -> int | None:
    if not raw:
        return None
    try:
        return int(round(float(raw.replace("m", "").replace(",", "").strip())))
    except ValueError:
        return None


def to_place(element: dict, state: str) -> dict | None:
    """Turn one Overpass element into a row for `places`, or None to skip it."""
    tags = element.get("tags") or {}
    name = tags.get("name:en") or tags.get("name")
    if not name:
        return None
    match = classify(tags)
    if match is None:
        return None
    category, subcategory = match

    if element["type"] == "node":
        lat, lon = element.get("lat"), element.get("lon")
    else:
        center = element.get("center") or {}
        lat, lon = center.get("lat"), center.get("lon")
    if lat is None or lon is None:
        return None

    return {
        "osm_type": element["type"],
        "osm_id": element["id"],
        "name": name.strip(),
        "name_hi": tags.get("name:hi"),
        "category": category,
        "subcategory": subcategory,
        "state": state,
        "lat": float(lat),
        "lon": float(lon),
        "elevation_m": parse_elevation(tags.get("ele")),
        "wikidata": tags.get("wikidata"),
        "wikipedia": tags.get("wikipedia"),
        "website": tags.get("website") or tags.get("contact:website"),
        "tags": tags,
    }


def extract(raw: dict, state: str) -> list[dict]:
    """Parse a whole Overpass response, dropping unusable and duplicate elements."""
    seen: set[tuple[str, int]] = set()
    places = []
    for element in raw.get("elements", []):
        place = to_place(element, state)
        if place is None:
            continue
        key = (place["osm_type"], place["osm_id"])
        if key in seen:
            continue
        seen.add(key)
        places.append(place)
    return places


UPSERT_SQL = """
insert into places (osm_type, osm_id, name, name_hi, category, subcategory, state,
                    location, elevation_m, wikidata, wikipedia, website, tags, updated_at)
values (%(osm_type)s, %(osm_id)s, %(name)s, %(name_hi)s, %(category)s, %(subcategory)s, %(state)s,
        st_setsrid(st_makepoint(%(lon)s, %(lat)s), 4326)::geography,
        %(elevation_m)s, %(wikidata)s, %(wikipedia)s, %(website)s, %(tags)s, now())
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
where places.curated = false
"""


def upsert(places: list[dict], database_url: str) -> None:
    import psycopg
    from psycopg.types.json import Jsonb

    rows = [{**p, "tags": Jsonb(p["tags"])} for p in places]
    with psycopg.connect(database_url) as conn:
        with conn.cursor() as cur:
            cur.executemany(UPSERT_SQL, rows)
        conn.commit()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--state", nargs="+", default=list(STATES), choices=list(STATES))
    parser.add_argument("--group", nargs="+", default=list(QUERY_GROUPS), choices=list(QUERY_GROUPS))
    parser.add_argument("--dry-run", action="store_true", help="write places_<STATE>.json instead of the database")
    parser.add_argument("--input", type=Path, help="saved Overpass JSON to use instead of fetching (one state only)")
    args = parser.parse_args(argv)

    database_url = os.environ.get("DATABASE_URL")
    if not args.dry_run and not database_url:
        print("Set DATABASE_URL, or use --dry-run.", file=sys.stderr)
        return 2
    if args.input and len(args.state) != 1:
        print("--input works with exactly one --state.", file=sys.stderr)
        return 2

    for state in args.state:
        places: list[dict] = []
        if args.input:
            places = extract(json.loads(args.input.read_text()), state)
        else:
            for i, group in enumerate(args.group):
                if i:
                    time.sleep(PAUSE_SECONDS)
                print(f"[{state}] fetching {group} …", flush=True)
                raw = fetch(build_query(STATES[state], QUERY_GROUPS[group]))
                found = extract(raw, state)
                print(f"[{state}] {group}: {len(found)} places", flush=True)
                places.extend(found)

        # A feature can match more than one group; keep the first.
        unique = {(p["osm_type"], p["osm_id"]): p for p in reversed(places)}
        places = list(reversed(list(unique.values())))

        if args.dry_run:
            out = Path(f"places_{state}.json")
            out.write_text(json.dumps(places, ensure_ascii=False, indent=1))
            print(f"[{state}] wrote {len(places)} places to {out}")
        else:
            upsert(places, database_url)
            print(f"[{state}] upserted {len(places)} places")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
