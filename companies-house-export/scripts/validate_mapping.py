import csv
import json
import sys
from pathlib import Path

outdir = Path(sys.argv[1])
m = json.loads((outdir / "sic_role_mapping.json").read_text(encoding="utf-8"))
dist = json.loads((outdir / "sic_distribution.json").read_text(encoding="utf-8"))

overrides = m["class_overrides"]
divs = m["division_defaults"]
common = m["common_tags"]

def resolve(code):
    if code in overrides:
        return overrides[code], "override"
    if code.isdigit() and len(code) == 5 and code[:2] in divs:
        return divs[code[:2]], "division"
    return None, "UNRESOLVED"

unresolved = []
rows = []
tag_counts = {}
covered_companies = 0
for r in dist["codes"]:
    tags, how = resolve(r["code"])
    if tags is None:
        unresolved.append(r)
        continue
    all_tags = sorted(set(tags) | set(common))
    covered_companies += r["as_primary"]
    for t in all_tags:
        tag_counts[t] = tag_counts.get(t, 0) + r["as_primary"]
    rows.append([r["code"], r["desc"], r["as_primary"], how, ";".join(tags), ";".join(common)])

with (outdir / "sic_role_mapping_table.csv").open("w", encoding="utf-8-sig", newline="") as f:
    w = csv.writer(f)
    w.writerow(["SIC代码", "行业描述", "作为主行业的公司数", "映射方式", "行业岗位标签", "通用标签"])
    w.writerows(rows)

print(f"codes total={len(dist['codes'])}, resolved={len(rows)}, unresolved={len(unresolved)}")
for r in unresolved:
    print("  UNRESOLVED:", r["code"], r["desc"], r["as_primary"])
print(f"companies covered (by primary SIC): {covered_companies}")
print("\ntag -> companies (primary SIC, top 40):")
for t, n in sorted(tag_counts.items(), key=lambda x: -x[1])[:40]:
    print(f"  {t:12s} {n:>8,}")