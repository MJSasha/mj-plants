#!/usr/bin/env python3
"""Check offline content and links without making a network request."""
import json
import re
from pathlib import Path
from urllib.parse import urlsplit

main = Path(__file__).resolve().parents[1] / "app/src/main"
plants = json.loads((main / "assets/plants.json").read_text(encoding="utf-8"))
images = main / "res/drawable-nodpi"
ids = set()
if not isinstance(plants, list) or not plants:
    raise SystemExit("Catalog must be a non-empty array")
for plant in plants:
    for field in ("id", "name", "latin", "aliases", "water", "light", "lightGroup", "tip", "source"):
        if not isinstance(plant.get(field), str) or not plant[field].strip():
            raise SystemExit(f"Missing {field} for {plant.get('id')}")
    key = plant["id"]
    if not re.fullmatch("[a-z][a-z0-9_]+", key) or key in ids:
        raise SystemExit(f"Invalid or duplicate id {key}")
    ids.add(key)
    if plant["lightGroup"] not in ("shade", "bright", "sun"):
        raise SystemExit(f"Unknown light group for {key}")
    if type(plant.get("days")) is not int or not 1 <= plant["days"] <= 365:
        raise SystemExit(f"Invalid check interval for {key}")
    url = urlsplit(plant["source"])
    if (url.scheme, url.netloc) != ("https", "plants.ces.ncsu.edu") or not url.path.startswith("/plants/"):
        raise SystemExit(f"Unexpected botanical source for {key}")
for name in sorted(ids | {"dew"}):
    data = (images / f"{name}.webp").read_bytes()
    if data[:4] != b"RIFF" or data[8:12] != b"WEBP" or len(data) <= 20:
        raise SystemExit(f"Invalid WebP for {name}")
print(f"Checked {len(ids)} plant entries and {len(ids) + 1} images")
