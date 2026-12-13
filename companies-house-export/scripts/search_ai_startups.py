import csv
import json
import re
import sys
from collections import Counter
from pathlib import Path

csv.field_size_limit(10_000_000)
outdir = Path(sys.argv[1])
min_year = int(sys.argv[2]) if len(sys.argv) > 2 else 2023

AI_PAT = re.compile(
    r"\bAI\b|ARTIFICIAL INTELLIGENCE|NEURAL|COGNIT|SYNAPSE|DEEP ?LEARN|"
    r"MACHINE LEARNING|\bLLM\b|\bGPT\b|INTELLIGENCE|\bAGENTIC\b|GENERATIVE")
TECH_SIC = {"62012", "62020", "62090", "63110", "72190", "72110", "62011", "58290"}

hits = []
for band, fname in [("micro", "uk_micro_entity.csv"), ("small", "uk_small.csv"),
                    ("no_accounts", "uk_no_accounts_filed.csv")]:
    p = outdir / fname
    if not p.exists():
        continue
    with p.open("r", encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            name = row["CompanyName"].upper()
            if not AI_PAT.search(name):
                continue
            sics = [(row.get(f"SICCode.SicText_{i}") or "").split(" - ")[0].strip() for i in range(1, 5)]
            if not (set(sics) & TECH_SIC):
                continue
            year = int(row["IncorporationDate"][-4:])
            if year < min_year:
                continue
            hits.append({
                "name": row["CompanyName"], "number": row["CompanyNumber"],
                "city": row["城市"], "city_zh": row["城市中文"],
                "inc": row["IncorporationDate"], "band": band,
                "biz": row["业务标签"], "tags": row["岗位标签"],
            })

hits.sort(key=lambda h: (h["inc"][-4:], h["inc"][3:5], h["inc"][:2]), reverse=True)
(outdir / "matches" / "new_ai_companies.json").write_text(
    json.dumps(hits, indent=1, ensure_ascii=False), encoding="utf-8")
with (outdir / "matches" / "new_ai_companies.csv").open("w", encoding="utf-8-sig", newline="") as f:
    w = csv.writer(f)
    w.writerow(["公司名", "公司编号", "城市", "城市中文", "成立日期", "规模档", "业务标签", "岗位标签"])
    for h in hits:
        w.writerow([h["name"], h["number"], h["city"], h["city_zh"], h["inc"], h["band"], h["biz"], h["tags"]])

report = {
    "total": len(hits),
    "by_year": dict(sorted(Counter(h["inc"][-4:] for h in hits).items())),
    "by_band": dict(Counter(h["band"] for h in hits)),
    "by_city_top15": Counter(h["city"] for h in hits).most_common(15),
    "newest_40": hits[:40],
}
(outdir / "matches" / "new_ai_report.json").write_text(
    json.dumps(report, indent=1, ensure_ascii=False), encoding="utf-8")
print(f"total={len(hits)} by_year={report['by_year']} by_band={report['by_band']}", flush=True)