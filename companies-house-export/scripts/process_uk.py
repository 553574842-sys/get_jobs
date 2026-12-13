import csv
import json
import re
import sys
from collections import Counter
from pathlib import Path

csv.field_size_limit(10_000_000)
src = Path(sys.argv[1])
base = Path(sys.argv[2])          # companies-house-export 根目录
outdir = base / "output_uk"
outdir.mkdir(parents=True, exist_ok=True)
(outdir / "cities").mkdir(exist_ok=True)

role_map = json.loads((base / "output" / "sic_role_mapping.json").read_text(encoding="utf-8"))
biz = json.loads((base / "output" / "sic_business_labels.json").read_text(encoding="utf-8"))
overrides, divs, common = role_map["class_overrides"], role_map["division_defaults"], set(role_map["common_tags"])
low_conf = set(role_map["low_confidence_codes"])
biz_labels, city_zh = biz["labels"], biz["city_zh"]

BANDS = {
    "MICRO ENTITY": "micro", "MICRO": "micro",
    "SMALL": "small", "TOTAL EXEMPTION FULL": "small",
    "FULL": "full_group", "GROUP": "full_group", "MEDIUM": "full_group",
}
BAND_FILES = {"micro": "uk_micro_entity.csv", "small": "uk_small.csv", "full_group": "uk_full_group.csv"}
INNER = re.compile(r"^(E|EC|N|NW|SE|SW|W|WC)\d")

KEEP_COLS = [
    "CompanyName", "CompanyNumber", "CompanyCategory", "CompanyStatus",
    "IncorporationDate", "Accounts.AccountCategory",
    "RegAddress.AddressLine1", "RegAddress.AddressLine2",
    "RegAddress.PostTown", "RegAddress.County", "RegAddress.Country",
    "RegAddress.PostCode",
    "SICCode.SicText_1", "SICCode.SicText_2", "SICCode.SicText_3", "SICCode.SicText_4",
    "Mortgages.NumMortCharges", "URI",
]
OUT_HEADER = KEEP_COLS + ["SizeBand", "城市", "城市中文", "业务标签", "岗位标签", "标签备注"]

def norm(s):
    return re.sub(r"\s+", " ", (s or "").strip().upper())

def city_of(row):
    p = (row.get("RegAddress.PostCode") or "").upper().replace(" ", "")
    if INNER.match(p):
        return "LONDON"
    c = norm(row.get("RegAddress.PostTown"))
    if c:
        return c
    c = norm(row.get("RegAddress.County"))
    return c or "UNKNOWN"

def enrich(row):
    tags = set(common)
    biz_list = []
    has_low = False
    for col in ("SICCode.SicText_1", "SICCode.SicText_2", "SICCode.SicText_3", "SICCode.SicText_4"):
        v = (row.get(col) or "").strip()
        if not v:
            continue
        code = v.split(" - ", 1)[0].strip()
        desc = v.split(" - ", 1)[1].strip() if " - " in v else ""
        if code in low_conf:
            has_low = True
        if code in overrides:
            tags |= set(overrides[code])
        elif code.isdigit() and len(code) == 5:
            tags |= set(divs.get(code[:2], []))
        label = biz_labels.get(code)
        if label is None:
            label = desc or code
            missing_codes[code] += 1
        if label not in biz_list:
            biz_list.append(label)
    if tags == common:
        note = "行业未知"
    elif has_low:
        note = "含未分类行业,标签仅供参考"
    else:
        note = ""
    return ";".join(biz_list), ";".join(sorted(tags)), note

missing_codes = Counter()
band_counts = Counter()
city_band = {}
skipped_status = Counter()
skipped_cat = Counter()
total = 0

writers, files = {}, {}
for band, fname in BAND_FILES.items():
    fh = (outdir / fname).open("w", encoding="utf-8-sig", newline="")
    w = csv.writer(fh)
    w.writerow(OUT_HEADER)
    files[band], writers[band] = fh, w

with src.open("r", encoding="utf-8-sig", errors="replace", newline="") as f:
    reader = csv.DictReader(f)
    reader.fieldnames = [c.strip() for c in reader.fieldnames]
    for row in reader:
        total += 1
        status = (row.get("CompanyStatus") or "").strip().lower()
        if status != "active":
            skipped_status[status] += 1
            continue
        cat = (row.get("Accounts.AccountCategory") or "").strip().upper()
        band = BANDS.get(cat)
        if band is None:
            skipped_cat[cat] += 1
            continue
        city = city_of(row)
        biz_s, tags_s, note = enrich(row)
        writers[band].writerow([row.get(c, "") for c in KEEP_COLS] +
                               [band, city, city_zh.get(city, ""), biz_s, tags_s, note])
        band_counts[band] += 1
        cb = city_band.setdefault(city, Counter())
        cb[band] += 1
        if total % 1_000_000 == 0:
            print(f"pass1 scanned {total:,}", flush=True)

for fh in files.values():
    fh.close()
print(f"pass1 done: total={total:,} kept={sum(band_counts.values()):,} cities={len(city_band):,}", flush=True)

# 城市统计表
stats_rows = []
for city, cb in city_band.items():
    stats_rows.append([city, city_zh.get(city, ""), cb.get("micro", 0), cb.get("small", 0),
                       cb.get("full_group", 0), sum(cb.values())])
stats_rows.sort(key=lambda r: -r[5])
with (outdir / "city_stats.csv").open("w", encoding="utf-8-sig", newline="") as f:
    w = csv.writer(f)
    w.writerow(["城市", "城市中文", "微型", "小型", "中大型", "合计"])
    w.writerows(stats_rows)

# 第二遍：按城市拆分（>=5000 家的城市单独成文件，其余并入 其他城市）
THRESHOLD = 5000
big_cities = {r[0] for r in stats_rows if r[5] >= THRESHOLD and r[0] != "UNKNOWN"}
def city_fname(c):
    return re.sub(r"[^A-Z0-9]+", "_", c).strip("_") + ".csv"

city_files, city_writers = {}, {}
def get_city_writer(c):
    key = c if c in big_cities else "OTHERS"
    if key not in city_files:
        fname = city_fname(key) if key != "OTHERS" else "OTHER_CITIES.csv"
        fh = (outdir / "cities" / fname).open("w", encoding="utf-8-sig", newline="")
        w = csv.writer(fh)
        w.writerow(OUT_HEADER)
        city_files[key], city_writers[key] = fh, w
    return city_writers[key]

for band, fname in BAND_FILES.items():
    with (outdir / fname).open("r", encoding="utf-8-sig", newline="") as f:
        reader = csv.reader(f)
        next(reader)
        for r in reader:
            city = r[len(KEEP_COLS) + 1]
            get_city_writer(city).writerow(r)

for fh in city_files.values():
    fh.close()

summary = {
    "snapshot": "2026-11-01",
    "total_rows": total,
    "kept_active_in_bands": sum(band_counts.values()),
    "per_band": dict(band_counts),
    "skipped_non_active": dict(skipped_status.most_common()),
    "skipped_active_other_categories": dict(skipped_cat.most_common()),
    "distinct_cities": len(city_band),
    "cities_with_own_file": len(big_cities),
    "city_file_threshold": THRESHOLD,
    "missing_business_label_codes": dict(missing_codes.most_common()),
    "top30_cities": [{"city": r[0], "zh": r[1], "total": r[5]} for r in stats_rows[:30]],
}
(outdir / "uk_summary.json").write_text(json.dumps(summary, indent=1, ensure_ascii=False), encoding="utf-8")
print("pass2 done", flush=True)
print(json.dumps({k: summary[k] for k in ("kept_active_in_bands", "per_band", "distinct_cities", "cities_with_own_file")}, ensure_ascii=False), flush=True)