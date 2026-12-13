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
DROP_EXACT = {"未申报行业", "休眠公司", "非经营公司"}

def classify(biz):
    if not biz or biz in DROP_EXACT or biz.isascii():
        return "drop"
    if "未分类" in biz or "其他" in biz:
        return "ambiguous"
    return "clean"

dropped = Counter()
ambiguous_n = 0
band_counts = Counter()
city_band = {}
header = None

review_fh = (outdir / "uk_ambiguous_business.csv").open("w", encoding="utf-8-sig", newline="")
review_w = csv.writer(review_fh)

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
            review_w.writerow(h)
        w = csv.writer(oh)
        w.writerow(h)
        i_biz = h.index("业务标签")
        i_city = h.index("城市")
        i_band = h.index("SizeBand")
        for r in reader:
            kind = classify(r[i_biz])
            if kind == "drop":
                removed += 1
                dropped[r[i_biz] if r[i_biz] in DROP_EXACT else "英文回退"] += 1
                continue
            kept += 1
            w.writerow(r)
            band_counts[r[i_band]] += 1
            cb = city_band.setdefault(r[i_city], Counter())
            cb[r[i_band]] += 1
            if kind == "ambiguous":
                ambiguous_n += 1
                review_w.writerow(r)
    tmp.replace(src)
    print(f"{fname}: kept={kept:,} removed={removed:,}", flush=True)

review_fh.close()

stats_rows = []
for city, cb in city_band.items():
    stats_rows.append([city, "", cb.get("micro", 0), cb.get("small", 0), cb.get("full_group", 0), sum(cb.values())])
stats_rows.sort(key=lambda r: -r[5])
biz = json.loads((outdir.parent / "output" / "sic_business_labels.json").read_text(encoding="utf-8"))
for r in stats_rows:
    r[1] = biz["city_zh"].get(r[0], "")
with (outdir / "city_stats.csv").open("w", encoding="utf-8-sig", newline="") as f:
    w = csv.writer(f)
    w.writerow(["城市", "城市中文", "微型", "小型", "中大型", "合计"])
    w.writerows(stats_rows)

# 重建城市文件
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
summary["cleanup_2026_11_22"] = {
    "dropped_total": sum(dropped.values()),
    "dropped_breakdown": dict(dropped.most_common()),
    "kept_active_in_bands": sum(band_counts.values()),
    "per_band": dict(band_counts),
    "ambiguous_extracted_for_review": ambiguous_n,
    "ambiguous_note": "含其他/未分类字样的公司单独导出 uk_ambiguous_business.csv 供审查，主名单暂保留",
    "cities_with_own_file": len(big_cities),
}
(outdir / "uk_summary.json").write_text(json.dumps(summary, indent=1, ensure_ascii=False), encoding="utf-8")
print(f"DONE kept={sum(band_counts.values()):,} dropped={sum(dropped.values()):,} ambiguous={ambiguous_n:,} city_files={len(big_cities)+1}", flush=True)
print(json.dumps(dict(dropped.most_common()), ensure_ascii=False), flush=True)