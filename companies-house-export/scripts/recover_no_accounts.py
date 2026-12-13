import csv
import json
import re
import sys
from collections import Counter
from pathlib import Path

csv.field_size_limit(10_000_000)
src = Path(sys.argv[1])
base = Path(sys.argv[2])
outdir = base / "output_uk"
cities_dir = outdir / "cities"

role_map = json.loads((base / "output" / "sic_role_mapping.json").read_text(encoding="utf-8"))
biz = json.loads((base / "output" / "sic_business_labels.json").read_text(encoding="utf-8"))
overrides, divs, common = role_map["class_overrides"], role_map["division_defaults"], set(role_map["common_tags"])
low_conf = set(role_map["low_confidence_codes"])
biz_labels, city_zh = biz["labels"], biz["city_zh"]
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
DROP_EXACT = {"未申报行业", "休眠公司", "非经营公司"}

def norm(s):
    return re.sub(r"\s+", " ", (s or "").strip().upper())

def city_of(row):
    p = (row.get("RegAddress.PostCode") or "").upper().replace(" ", "")
    if INNER.match(p):
        return "LONDON"
    return norm(row.get("RegAddress.PostTown")) or norm(row.get("RegAddress.County")) or "UNKNOWN"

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
        label = biz_labels.get(code, desc or code)
        if label not in biz_list:
            biz_list.append(label)
    note = "行业未知" if tags == common else ("含未分类行业,标签仅供参考" if has_low else "")
    return ";".join(biz_list), ";".join(sorted(tags)), note

kept = 0
dropped = Counter()
total = 0
with src.open("r", encoding="utf-8-sig", errors="replace", newline="") as f, \
     (outdir / "uk_no_accounts_filed.csv").open("w", encoding="utf-8-sig", newline="") as oh:
    reader = csv.DictReader(f)
    reader.fieldnames = [c.strip() for c in reader.fieldnames]
    w = csv.writer(oh)
    w.writerow(OUT_HEADER)
    for row in reader:
        total += 1
        if (row.get("CompanyStatus") or "").strip().lower() != "active":
            continue
        if (row.get("Accounts.AccountCategory") or "").strip().upper() != "NO ACCOUNTS FILED":
            continue
        biz_s, tags_s, note = enrich(row)
        if not biz_s or biz_s in DROP_EXACT or biz_s.isascii() or "(未分类)" in biz_s:
            dropped[biz_s if biz_s in DROP_EXACT else ("英文回退" if biz_s.isascii() else "未分类")] += 1
            continue
        city = city_of(row)
        w.writerow([row.get(c, "") for c in KEEP_COLS] +
                   ["no_accounts", city, city_zh.get(city, ""), biz_s, tags_s, note])
        kept += 1
        if total % 1_000_000 == 0:
            print(f"scanned {total:,} kept {kept:,}", flush=True)
print(f"pass1 done: kept={kept:,} dropped={sum(dropped.values()):,} {dict(dropped)}", flush=True)

# 重建城市文件与统计（四个规模档）
BAND_FILES = ["uk_micro_entity.csv", "uk_small.csv", "uk_full_group.csv", "uk_no_accounts_filed.csv"]
city_band = {}
header = None
for fname in BAND_FILES:
    with (outdir / fname).open("r", encoding="utf-8-sig", newline="") as f:
        reader = csv.reader(f)
        h = next(reader)
        header = header or h
        i_city, i_band = h.index("城市"), h.index("SizeBand")
        for r in reader:
            cb = city_band.setdefault(r[i_city], Counter())
            cb[r[i_band]] += 1

stats_rows = []
for city, cb in city_band.items():
    stats_rows.append([city, city_zh.get(city, ""), cb.get("micro", 0), cb.get("small", 0),
                       cb.get("full_group", 0), cb.get("no_accounts", 0), sum(cb.values())])
stats_rows.sort(key=lambda r: -r[6])
with (outdir / "city_stats.csv").open("w", encoding="utf-8-sig", newline="") as f:
    w = csv.writer(f)
    w.writerow(["城市", "城市中文", "微型", "小型", "中大型", "未报账", "合计"])
    w.writerows(stats_rows)

for old in cities_dir.glob("*.csv"):
    old.unlink()
THRESHOLD = 5000
big_cities = {r[0] for r in stats_rows if r[6] >= THRESHOLD and r[0] != "UNKNOWN"}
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
summary["recover_no_accounts_2026_11_23"] = {
    "kept": kept,
    "dropped": dict(dropped.most_common()),
    "total_dataset": sum(r[6] for r in stats_rows),
    "cities_with_own_file": len(big_cities),
    "note": "找回未报账Active公司作为第四档no_accounts，沿用清洗规则；城市文件与统计已含未报账列",
}
(outdir / "uk_summary.json").write_text(json.dumps(summary, indent=1, ensure_ascii=False), encoding="utf-8")
print(f"DONE dataset_total={sum(r[6] for r in stats_rows):,} city_files={len(big_cities)+1}", flush=True)