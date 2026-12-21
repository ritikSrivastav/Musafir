import json

from categories import QUERY_GROUPS, classify
from osm_import import build_query, extract, main, parse_elevation

SAMPLE = {
    "elements": [
        {"type": "node", "id": 1, "lat": 32.2396, "lon": 77.1887,
         "tags": {"name": "Hadimba Devi Temple", "amenity": "place_of_worship", "religion": "hindu"}},
        {"type": "way", "id": 2, "center": {"lat": 32.2600, "lon": 77.1950},
         "tags": {"name": "Jogini Falls", "waterway": "waterfall", "tourism": "attraction"}},
        {"type": "node", "id": 3, "lat": 32.37, "lon": 77.25,
         "tags": {"name": "Hanuman Tibba", "natural": "peak", "ele": "5,982 m"}},
        {"type": "relation", "id": 4, "center": {"lat": 32.3, "lon": 77.3},
         "tags": {"name": "Hampta Pass Trek", "route": "hiking"}},
        {"type": "node", "id": 5, "lat": 32.24, "lon": 77.19,
         "tags": {"amenity": "cafe"}},                                   # no name -> skipped
        {"type": "node", "id": 6, "lat": 32.24, "lon": 77.19,
         "tags": {"name": "Some Office", "office": "company"}},          # no category -> skipped
        {"type": "way", "id": 7, "tags": {"name": "Lost Lake", "natural": "water", "water": "lake"}},  # no center -> skipped
        {"type": "node", "id": 1, "lat": 32.2396, "lon": 77.1887,
         "tags": {"name": "Hadimba Devi Temple", "amenity": "place_of_worship"}},  # duplicate -> skipped
        {"type": "node", "id": 8, "lat": 30.1, "lon": 78.3,
         "tags": {"name": "ऋषिकेश कैफ़े", "name:en": "Rishikesh Cafe", "name:hi": "ऋषिकेश कैफ़े", "amenity": "cafe"}},
    ]
}


def test_classify_priority():
    # A waterfall that is also tagged as an attraction stays a waterfall.
    assert classify({"waterway": "waterfall", "tourism": "attraction"}) == ("waterfall", "waterway=waterfall")
    assert classify({"tourism": "viewpoint"}) == ("scenic", "tourism=viewpoint")
    assert classify({"tourism": "guest_house"}) == ("stay", "tourism=guest_house")
    assert classify({"historic": "memorial"}) is None
    assert classify({}) is None


def test_extract_skips_and_dedupes():
    places = extract(SAMPLE, "HP")
    assert [p["osm_id"] for p in places] == [1, 2, 3, 4, 8]
    by_id = {p["osm_id"]: p for p in places}
    assert by_id[1]["category"] == "religious"
    assert by_id[2]["category"] == "waterfall"
    assert (by_id[2]["lat"], by_id[2]["lon"]) == (32.26, 77.195)
    assert by_id[3]["category"] == "mountain" and by_id[3]["elevation_m"] == 5982
    assert by_id[4]["category"] == "trekking"
    assert by_id[8]["name"] == "Rishikesh Cafe" and by_id[8]["name_hi"] == "ऋषिकेश कैफ़े"
    assert all(p["state"] == "HP" for p in places)


def test_parse_elevation():
    assert parse_elevation("2050") == 2050
    assert parse_elevation("3978.5") == 3978
    assert parse_elevation("about 2000") is None
    assert parse_elevation(None) is None


def test_build_query_shape():
    q = build_query("IN-UT", QUERY_GROUPS["stays"])
    assert 'area["ISO3166-2"="IN-UT"]->.s;' in q
    assert "(area.s);" in q
    assert q.strip().endswith("out center tags;")


def test_dry_run_with_input(tmp_path, monkeypatch):
    raw = tmp_path / "raw.json"
    raw.write_text(json.dumps(SAMPLE))
    monkeypatch.chdir(tmp_path)
    assert main(["--state", "HP", "--input", str(raw), "--dry-run"]) == 0
    out = json.loads((tmp_path / "places_HP.json").read_text())
    assert len(out) == 5
