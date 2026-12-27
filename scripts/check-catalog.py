#!/usr/bin/env python3
"""Prevent accidental bundling of a local plant directory or downloaded API data."""
from pathlib import Path

main = Path(__file__).resolve().parents[1] / "app/src/main"
for folder in [main / "assets", *main.glob("res/raw*")]:
    for path in folder.rglob("*"):
        if path.suffix.lower() in (".json", ".sqlite", ".db", ".csv", ".jsonl", ".onnx"):
            raise SystemExit(f"Unexpected embedded data at {path.relative_to(main)}")
print("No static plant directory in the app assets")
