#!/usr/bin/env python3
"""Prevent accidental bundling of a local plant directory or downloaded API data."""
from hashlib import sha256
from pathlib import Path

main = Path(__file__).resolve().parents[1] / "app/src/main"
for folder in [main / "assets", *main.glob("res/raw*")]:
    for path in folder.rglob("*"):
        if path.suffix.lower() in (".json", ".sqlite", ".db", ".csv", ".jsonl"):
            raise SystemExit(f"Unexpected embedded data at {path.relative_to(main)}")
print("No static plant directory in the app assets")

model = main / "assets/models/verdant-110.onnx"
if sha256(model.read_bytes()).hexdigest() != "63fc7e20c9c6fd287dfa38322fa27d0f1c4f8cd84cd26c8bbad48685505a933e":
    raise SystemExit("Unexpected Verdant model. Check the weights, input pipeline and label order.")
print("Verified Verdant species model")
