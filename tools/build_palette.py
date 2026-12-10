#!/usr/bin/env python3
"""
Erzeugt app/src/main/assets/palette.json aus den öffentlichen Rebrickable-CSV-Downloads.

Datenbasis
  colors.csv           Farbname, RGB, transparent ja/nein
  elements.csv         LEGO-Elemente (Teil + Farbe) -> "wurde produziert"
  inventory_parts.csv  Teile in offiziellen Sets
  inventories.csv      Inventar -> Set
  sets.csv             Set -> Erscheinungsjahr  (für "aktuell"/"ausgelaufen")

Externe IDs (BrickLink-Farb-ID, LEGO-Farb-ID/-Name)
  * Mit Umgebungsvariable REBRICKABLE_API_KEY werden sie direkt von der Rebrickable-API
    (/api/v3/lego/colors/) gelesen.
  * Ohne Key: LEGO-ID/-Name aus der LDraw-Farbtabelle (LDConfig.ldr, Abgleich über den
    Farbnamen), BrickLink-IDs aus der kuratierten Tabelle tools/color_overrides.csv.

Aufruf
  python3 tools/build_palette.py                 # lädt fehlende CSVs nach tools/.cache
  python3 tools/build_palette.py --current-since 2025 --refresh

Nur Python-Standardbibliothek.
"""
from __future__ import annotations

import argparse
import csv
import datetime as dt
import gzip
import io
import json
import os
import re
import sys
import urllib.request
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools" / ".cache"
OUT = ROOT / "app" / "src" / "main" / "assets" / "palette.json"
OVERRIDES = ROOT / "tools" / "color_overrides.csv"

RB_DOWNLOADS = "https://cdn.rebrickable.com/media/downloads/{name}.csv.gz"
LDCONFIG_URL = "https://library.ldraw.org/library/official/LDConfig.ldr"
RB_API_COLORS = "https://rebrickable.com/api/v3/lego/colors/?page_size=1000"

# Teile der App. Rebrickable-Teilenummern == LEGO-Designnummern hier.
PARTS = [
    {"id": "3070b", "type": "TILE_SQUARE"},
    {"id": "98138", "type": "TILE_ROUND"},
]

csv.field_size_limit(sys.maxsize)


def fetch(url: str, dest: Path, refresh: bool, headers: dict | None = None) -> Path:
    if dest.exists() and not refresh:
        return dest
    dest.parent.mkdir(parents=True, exist_ok=True)
    print(f"  lade {url}", file=sys.stderr)
    req = urllib.request.Request(url, headers={"User-Agent": "brickline-palette-builder", **(headers or {})})
    with urllib.request.urlopen(req, timeout=120) as r:
        dest.write_bytes(r.read())
    return dest


def read_rb_csv(name: str, refresh: bool):
    path = fetch(RB_DOWNLOADS.format(name=name), CACHE / f"{name}.csv.gz", refresh)
    with gzip.open(path, "rt", encoding="utf-8", newline="") as f:
        yield from csv.DictReader(f)


def norm(name: str) -> str:
    n = name.lower().replace("_", " ").replace("grey", "gray").replace("-", " ")
    return re.sub(r"\s+", " ", n).strip()


def finish_of(name: str, transparent: bool) -> str:
    n = name.lower()
    if "glow" in n:
        return "glow"
    if "glitter" in n:
        return "glitter"
    if "opal" in n:
        return "opal"
    if transparent or n.startswith("trans"):
        return "transparent"
    if any(k in n for k in ("metallic", "pearl", "chrome", "flat silver", "satin")):
        return "metallic"
    return "solid"


def ldraw_lego_names(refresh: bool) -> dict[str, tuple[int, str]]:
    """normierter LDraw-Name -> (LEGO-ID, LEGO-Name)"""
    path = fetch(LDCONFIG_URL, CACHE / "LDConfig.ldr", refresh)
    result: dict[str, tuple[int, str]] = {}
    pending = None
    for line in path.read_text(encoding="utf-8", errors="replace").splitlines():
        m = re.search(r"//\s*LEGOID\s+(\d+)\s*-\s*(.+)$", line)
        if m:
            pending = (int(m.group(1)), m.group(2).strip())
            continue
        m = re.match(r"0\s+!COLOUR\s+(\S+)\s+CODE\s+(\d+)", line)
        if m:
            if pending:
                result[norm(m.group(1))] = pending
            pending = None
    return result


def api_external_ids(key: str, refresh: bool) -> dict[int, dict]:
    path = fetch(RB_API_COLORS, CACHE / "api_colors.json", refresh, {"Authorization": f"key {key}"})
    data = json.loads(path.read_text(encoding="utf-8"))
    out: dict[int, dict] = {}
    for c in data["results"]:
        ext = c.get("external_ids") or {}
        bl = ext.get("BrickLink", {})
        lego = ext.get("LEGO", {})
        out[c["id"]] = {
            "bricklinkId": bl.get("ext_ids", [None])[0] if bl.get("ext_ids") else None,
            "legoId": lego.get("ext_ids", [None])[0] if lego.get("ext_ids") else None,
            "legoName": (lego.get("ext_descrs") or [[None]])[0][0] if lego.get("ext_descrs") else None,
        }
    return out


def read_overrides() -> dict[int, dict]:
    out: dict[int, dict] = {}
    with OVERRIDES.open(encoding="utf-8") as f:
        rows = [l for l in f if not l.startswith("#")]
    for r in csv.DictReader(io.StringIO("".join(rows))):
        out[int(r["rebrickable_id"])] = {
            "bricklinkId": int(r["bricklink_id"]) if r["bricklink_id"] else None,
            "legoId": int(r["lego_id"]) if r["lego_id"] else None,
            "legoName": r["lego_name"] or None,
        }
    return out


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--refresh", action="store_true", help="CSVs neu herunterladen")
    ap.add_argument("--current-since", type=int, default=dt.date.today().year - 1,
                    help="Teil/Farbe gilt als aktuell, wenn es in einem Set ab diesem Jahr vorkommt")
    ap.add_argument("--out", type=Path, default=OUT)
    args = ap.parse_args()

    part_ids = {p["id"] for p in PARTS}

    print("Lese Rebrickable-Daten …", file=sys.stderr)
    colors = {int(r["id"]): r for r in read_rb_csv("colors", args.refresh)}
    part_names = {r["part_num"]: r["name"] for r in read_rb_csv("parts", args.refresh) if r["part_num"] in part_ids}

    # Teil+Farbe mit LEGO-Element -> produziert
    produced: dict[tuple[str, int], set[str]] = defaultdict(set)
    for r in read_rb_csv("elements", args.refresh):
        if r["part_num"] in part_ids:
            produced[(r["part_num"], int(r["color_id"]))].add(r["element_id"])

    set_year = {r["set_num"]: int(r["year"]) for r in read_rb_csv("sets", args.refresh)}
    inv_year = {}
    for r in read_rb_csv("inventories", args.refresh):
        y = set_year.get(r["set_num"])
        if y is not None:
            inv_year[r["id"]] = y

    years: dict[tuple[str, int], list[int]] = defaultdict(list)
    for r in read_rb_csv("inventory_parts", args.refresh):
        if r["part_num"] in part_ids:
            y = inv_year.get(r["inventory_id"])
            if y is not None:
                years[(r["part_num"], int(r["color_id"]))].append(y)

    keys = set(produced) | set(years)

    api_key = os.environ.get("REBRICKABLE_API_KEY")
    if api_key:
        print("Externe IDs: Rebrickable-API", file=sys.stderr)
        external = api_external_ids(api_key, args.refresh)
        source_ext = "Rebrickable API"
    else:
        print("Externe IDs: LDraw LDConfig.ldr + tools/color_overrides.csv", file=sys.stderr)
        ldraw = ldraw_lego_names(args.refresh)
        overrides = read_overrides()
        external = {}
        for cid, row in colors.items():
            lego = ldraw.get(norm(row["name"]))
            ov = overrides.get(cid, {})
            if lego and ov.get("legoId") and ov["legoId"] != lego[0]:
                print(f"  Hinweis: LEGO-ID für {row['name']}: LDraw {lego[0]} vs. Tabelle {ov['legoId']} – nehme LDraw",
                      file=sys.stderr)
            external[cid] = {
                "bricklinkId": ov.get("bricklinkId"),
                "legoId": lego[0] if lego else ov.get("legoId"),
                "legoName": lego[1] if lego else ov.get("legoName"),
            }
        source_ext = "LDraw LDConfig.ldr + tools/color_overrides.csv"

    out_colors = []
    for cid in sorted({c for _, c in keys}):
        row = colors[cid]
        if cid < 0:
            continue  # [Unknown] / [No Color]
        transparent = row["is_trans"].strip().lower() == "true"
        parts = {}
        for pid in sorted(part_ids):
            k = (pid, cid)
            if k not in keys:
                continue
            ys = years.get(k, [])
            last = max(ys) if ys else None
            parts[pid] = {
                "firstYear": min(ys) if ys else None,
                "lastYear": last,
                "current": last is not None and last >= args.current_since,
                "elementIds": sorted(produced.get(k, set())),
            }
        if not parts:
            continue
        ext = external.get(cid, {})
        out_colors.append({
            "rebrickableId": cid,
            "name": row["name"],
            "rgb": row["rgb"].upper(),
            "bricklinkId": ext.get("bricklinkId"),
            "legoId": ext.get("legoId"),
            "legoName": ext.get("legoName"),
            "transparent": transparent,
            "finish": finish_of(row["name"], transparent),
            "current": any(p["current"] for p in parts.values()),
            "parts": parts,
        })

    doc = {
        "schema": 1,
        "generated": dt.date.today().isoformat(),
        "source": "Rebrickable CSV downloads (rebrickable.com/downloads); external IDs: " + source_ext,
        "currentSince": args.current_since,
        "note": "RGB values are approximations of the real plastic colours.",
        "parts": [
            {"id": p["id"], "type": p["type"], "name": part_names.get(p["id"], p["id"])} for p in PARTS
        ],
        "colors": out_colors,
    }
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(json.dumps(doc, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")

    n_cur = sum(1 for c in out_colors if c["current"])
    missing_bl = [c["name"] for c in out_colors if c["bricklinkId"] is None]
    print(f"{len(out_colors)} Farben geschrieben ({n_cur} aktuell) -> {args.out.relative_to(ROOT)}", file=sys.stderr)
    for p in PARTS:
        n = sum(1 for c in out_colors if p["id"] in c["parts"])
        print(f"  {p['id']}: {n} Farben", file=sys.stderr)
    if missing_bl:
        print(f"  ohne BrickLink-ID ({len(missing_bl)}): {', '.join(missing_bl)}", file=sys.stderr)


if __name__ == "__main__":
    main()
