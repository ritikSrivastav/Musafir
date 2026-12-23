# Musafir

**Musafir** (traveler) is an all-in-one trip planner for India. Add the places you want to see, and Musafir builds the trip: the best order, the route on a map, how to get between stops, and what blogs, vlogs and travel sites say about each place and road. Himachal Pradesh and Uttarakhand get the deepest coverage first; the rest of India follows.

Android first, desktop next, from one Kotlin Multiplatform codebase.

## Status

1. Place database, OpenStreetMap importer, search screen: **done.** 8,536 places loaded (Himachal 5,027, Uttarakhand 3,509), app connected to Supabase
2. Map screen (MapLibre Compose + OpenFreeMap tiles): **done.** Search, category chips, pins, tap a pin to open it
3. Itinerary engine: **done.** OSRM road times, stop ordering (nearest neighbour + 2-opt), day split by pace, walk / auto / taxi per leg, route drawn per day
4. Place pages: **done.** Wikipedia summary and Wikimedia Commons photo (found through the place's Wikidata tag, or a nearby article whose title matches allowing spelling variants like Hadimba/Hidimba), YouTube vlog / blog / Wikivoyage links, directions, nearby places
5. Research engine: blog and vlog summaries with sources
6. Offline maps and trips: **done.** Save trips on the device and reopen them later; download the trip area's map (zoom 8–14) for use without signal
7. Curated treks, permits and road alerts for Himachal and Uttarakhand: **built, awaiting emulator test.** "Before you go" on each place (3-day Open-Meteo forecast with snow / heavy-rain / storm / black-ice warnings, permits such as Rohtang, Char Dham registration, Valley of Flowers, Gangotri NP, Spiti PAP for foreigners, passes closed this month, curated treks nearby, live road-status links, emergency numbers) and trip-wide alerts on the itinerary. Rules live in `data/Curated.kt`, checked Dec 2026, and work offline
8. All-India rollout
9. Desktop app

## Project layout

```
Musafir/                    open this folder in Android Studio
├── app/                    Android app entry point: MainActivity, manifest, icons
├── composeApp/             shared Kotlin Multiplatform code (Android-KMP library plugin, AGP 9)
│   └── src/
│       ├── commonMain/     models, Supabase client, search screen, theme
│       └── desktopMain/    desktop window
├── backend/schema.sql      Supabase database: places table, indexes, search_places() function
├── backend/import_osm.sql  in-database OpenStreetMap importer (import_osm function)
└── pipeline/               Python job that imports places from OpenStreetMap
    ├── categories.py       OSM tag → app category rules, Overpass query groups, state codes
    ├── osm_import.py       fetch → classify → upsert
    └── test_osm_import.py  offline tests
```

Everything uses free, keyless sources: OpenStreetMap, OpenFreeMap, OSRM, Open-Meteo, Wikipedia, Wikidata, Wikimedia Commons, Wikivoyage. No Google APIs.

Tech: Kotlin 2.5.0, multiplatform-settings 1.3, MapLibre Compose 0.22.0, Coil 3.3, Compose Multiplatform 1.13.0, AGP 9.4.1, Gradle 9.6.0, compileSdk 37.2, Ktor 3.6, Supabase (Postgres + PostGIS), Python 3 for the pipeline.

## Setup

### 1. Database
1. Create a free project at [supabase.com](https://supabase.com) in the Mumbai region.
2. SQL Editor → New query → paste `backend/schema.sql` → Run. Expect "Success. No rows returned."
3. Note the **Project URL** and the **publishable key** (Connect, or Project Settings → API).

### 2. Import places

**Option A — inside Supabase (no password, no Python).** Run `backend/import_osm.sql` once in the SQL editor. It adds an `import_osm()` function that fetches from the Overpass API through Postgres's `http` extension, retries when the server is busy, and upserts into `places`. Then call it once per state and query group (filters are in `pipeline/categories.py`). This is how the current Himachal and Uttarakhand data was loaded.

**Option B — Python pipeline (for scheduled or bulk runs).**
```bash
cd pipeline
python -m venv .venv && source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python -m pytest -q                                  # 5 passed

export DATABASE_URL="postgresql://..."               # from Supabase → Connect (use the Session pooler if direct fails)
python osm_import.py --state HP --dry-run            # writes places_HP.json, no database
python osm_import.py --state HP UT                   # import Himachal and Uttarakhand
```
Re-running is safe: rows upsert by OSM id, and rows marked `curated = true` are never overwritten. A timed-out group can be rerun alone, e.g. `--state UT --group stays`.

### 3. App
1. Open this folder in Android Studio.
2. Put the Project URL and anon key in `composeApp/src/commonMain/kotlin/com/ritik/musafir/AppConfig.kt`.
3. Android: run the `app` configuration. Desktop: `./gradlew :composeApp:run`.

## Keys and secrets
- The Supabase **publishable** key is public by design; row level security makes `places` read-only for it.
- Never commit the **service_role / secret** key or the database password. `DATABASE_URL` lives in your shell, not in the repo.

## Credits
Map and place data © OpenStreetMap contributors, ODbL.
