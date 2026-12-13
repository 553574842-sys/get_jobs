import csv
import json
import re
import sys
from collections import Counter
from pathlib import Path

csv.field_size_limit(10_000_000)
outdir = Path(sys.argv[1])
cities_dir = outdir / "cities"
BAND_FILES = ["uk_micro_entity.csv", "uk_small.csv", "uk_full_group.csv"]

band_counts = Counter()
city_band = {}
removed_total = 0
header = None

for fname in BAND_FILES:
    src = outdir / fname
    tmp = outdir / (fname + ".tmp")
    kept = removed = 0
    with src.open("r", encoding="utf-8-sig", newline="") as fh, \
         tmp.open("w", encoding="utf-8-sig", newline="") as oh:
        reader = csv.reader(fh)
        h = next(reader)
        if header is None:
            header = h
        w = csv.writer(oh)
        w.writerow(h)
        i_biz = h.index("业务标签")
        i_city = h.index("城市")
        i_band = h.index("SizeBand")
        for r in reader:
            if "(未分类)" in r[i_biz]:
                removed += 1
                continue
            kept += 1
            w.writerow(r)
            band_counts[r[i_band]] += 1
            cb = city_band.setdefault(r[i_city], Counter())
            cb[r[i_band]] += 1
    tmp.replace(src)
    removed_total += removed
    print(f"{fname}: kept={kept:,} removed={removed:,}", flush=True)

biz = json.loads((outdir.parent / "output" / "sic_business_labels.json").read_text(encoding="utf-8"))
stats_rows = []
for city, cb in city_band.items():
    stats_rows.append([city, biz["city_zh"].get(city, ""), cb.get("micro", 0), cb.get("small", 0),
                       cb.get("full_group", 0), sum(cb.values())])
stats_rows.sort(key=lambda r: -r[5])
with (outdir / "city_stats.csv").open("w", encoding="utf-8-sig", newline="") as f:
    w = csv.writer(f)
    w.writerow(["城市", "城市中文", "微型", "小型", "中大型", "合计"])
    w.writerows(stats_rows)

for old in cities_dir.glob("*.csv"):
    old.unlink()
THRESHOLD = 5000
big_cities = {r[0] for r in stats_rows if r[5] >= THRESHOLD and r[0] != "UNKNOWN"}
def city_fname(c):
    return re.sub(r"[^A-Z0-9]+", "_", c).strip("_") + ".csv"
city_files, city_writers = {}, {}
def get_city_writer(c):
    key = c if c in big_cities else "OTHERS"
    if key not in city_files:
        fname = city_fname(key) if key != "OTHERS" else "OTHER_CITIES.csv"
        fh = (cities_dir / fname).open("w", encoding="utf-8-sig", newline="")
        w = csv.writer(fh)
        w.writerow(header)
        city_files[key], city_writers[key] = fh, w
    return city_writers[key]

i_city = header.index("城市")
for fname in BAND_FILES:
    with (outdir / fname).open("r", encoding="utf-8-sig", newline="") as f:
        reader = csv.reader(f)
        next(reader)
        for r in reader:
            get_city_writer(r[i_city]).writerow(r)
for fh in city_files.values():
    fh.close()

summary = json.loads((outdir / "uk_summary.json").read_text(encoding="utf-8"))
summary["drop_vague_2026_11_22"] = {
    "dropped_unclassified_suffix": removed_total,
    "kept_active_in_bands": sum(band_counts.values()),
    "per_band": dict(band_counts),
    "cities_with_own_file": len(big_cities),
    "note": "删除业务标签带(未分类)后缀的公司；带其他字样但方向明确的保留",
}
(outdir / "uk_summary.json").write_text(json.dumps(summary, indent=1, ensure_ascii=False), encoding="utf-8")
print(f"DONE kept={sum(band_counts.values()):,} removed={removed_total:,} city_files={len(big_cities)+1}", flush=True)