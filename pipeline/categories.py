"""Map OpenStreetMap tags to the app's discovery categories.

Rules are checked top to bottom; the first match wins. Each rule is
(category, tag key, allowed values or None for "any value").
"""

RULES = [
    # Water features before generic attractions, so a lake tagged tourism=attraction stays a lake.
    ("waterfall", "waterway", {"waterfall"}),
    ("waterfall", "natural", {"waterfall"}),
    ("lake", "water", {"lake", "pond", "reservoir", "oxbow"}),
    ("mountain", "natural", {"peak", "volcano", "saddle"}),
    ("mountain", "mountain_pass", {"yes"}),
    ("trekking", "route", {"hiking", "foot"}),
    ("religious", "amenity", {"place_of_worship", "monastery"}),
    ("religious", "historic", {"wayside_shrine"}),
    ("heritage", "historic", {"castle", "fort", "monument", "ruins", "archaeological_site", "palace", "city_gate"}),
    ("heritage", "tourism", {"museum", "gallery"}),
    ("scenic", "tourism", {"viewpoint", "picnic_site"}),
    ("scenic", "boundary", {"national_park", "protected_area"}),
    ("scenic", "leisure", {"nature_reserve", "park", "garden"}),
    ("scenic", "natural", {"glacier", "valley", "meadow"}),
    ("activity", "sport", {"paragliding", "skiing", "canoe", "rafting", "climbing", "zipline"}),
    ("activity", "tourism", {"theme_park", "zoo", "aquarium"}),
    ("activity", "leisure", {"water_park", "adventure_park"}),
    ("stay", "tourism", {"hotel", "motel", "guest_house", "hostel", "chalet", "camp_site", "alpine_hut", "apartment", "wilderness_hut"}),
    ("food", "amenity", {"restaurant", "cafe", "fast_food", "food_court", "bar", "pub"}),
    ("attraction", "tourism", {"attraction"}),
]

# One Overpass filter per group keeps each query small enough not to time out.
# Only named features are useful to travelers, so every filter requires a name.
QUERY_GROUPS = {
    "nature": [
        'nwr["waterway"="waterfall"]["name"]',
        'nwr["natural"="waterfall"]["name"]',
        'nwr["natural"="water"]["water"~"^(lake|pond|reservoir|oxbow)$"]["name"]',
        'node["natural"~"^(peak|volcano|saddle)$"]["name"]',
        'node["mountain_pass"="yes"]["name"]',
        'nwr["natural"~"^(glacier|valley|meadow)$"]["name"]',
        'nwr["tourism"~"^(viewpoint|picnic_site)$"]["name"]',
        'nwr["boundary"~"^(national_park|protected_area)$"]["name"]',
        'nwr["leisure"~"^(nature_reserve|park|garden)$"]["name"]',
    ],
    "culture": [
        'nwr["amenity"~"^(place_of_worship|monastery)$"]["name"]',
        'nwr["historic"]["name"]',
        'nwr["tourism"~"^(museum|gallery|attraction)$"]["name"]',
    ],
    "trekking": [
        'relation["route"~"^(hiking|foot)$"]["name"]',
    ],
    "activities": [
        'nwr["sport"~"^(paragliding|skiing|canoe|rafting|climbing|zipline)$"]["name"]',
        'nwr["tourism"~"^(theme_park|zoo|aquarium)$"]["name"]',
        'nwr["leisure"~"^(water_park|adventure_park)$"]["name"]',
    ],
    "stays": [
        'nwr["tourism"~"^(hotel|motel|guest_house|hostel|chalet|camp_site|alpine_hut|apartment|wilderness_hut)$"]["name"]',
    ],
    "food": [
        'nwr["amenity"~"^(restaurant|cafe|fast_food|food_court|bar|pub)$"]["name"]',
    ],
}

# OSM areas are tagged with ISO 3166-2 codes. Add states here as coverage grows.
STATES = {
    "HP": "IN-HP",  # Himachal Pradesh
    "UT": "IN-UK",  # Uttarakhand (OSM uses IN-UK; the app keeps the short code UT)
}


def classify(tags: dict) -> tuple[str, str] | None:
    """Return (category, 'key=value') for the first matching rule, or None."""
    for category, key, values in RULES:
        value = tags.get(key)
        if value is None:
            continue
        if values is None or value in values:
            return category, f"{key}={value}"
    return None
