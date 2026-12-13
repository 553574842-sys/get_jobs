import csv
import json
import re
import sys
from pathlib import Path

csv.field_size_limit(10_000_000)
# 用法: python match_jd.py <config.json>
# config: {name, city, core_sic[], related_sic[], role, adjacent_roles[], keywords[],
#          min_B=0.6, min_R=0.6, weights={B,R,S}, size_multiplier{band:factor}}
cfg = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
base = Path(__file__).resolve().parent.parent
outdir = base / "output_uk"
match_dir = outdir / "matches"
match_dir.mkdir(exist_ok=True)

city = re.sub(r"\s+", " ", cfg["city"].strip().upper())
core = set(cfg.get("core_sic", []))
related = set(cfg.get("related_sic", []))
role = cfg.get("role", "")
adjacent = set(cfg.get("adjacent_roles", []))
keywords = [k.lower() for k in cfg.get("keywords", [])]
min_B = cfg.get("min_B", 0.6)
min_R = cfg.get("min_R", 0.6)
W = cfg.get("weights", {"B": 0.45, "R": 0.35, "S": 0.20})
size_mult = cfg.get("size_multiplier", {})
S_BASE = {"full_group": 1.0, "small": 0.7, "micro": 0.4}

def norm_city(s):
    return re.sub(r"\s+", " ", (s or "").strip().upper())

def evaluate(row):
    sics = []
    for i in range(1, 5):
        v = (row.get(f"SICCode.SicText_{i}") or "").strip()
        if v:
            sics.append(v.split(" - ", 1)[0].strip())
    reasons = []
    B = 0.0
    if sics:
        if sics[0] in core:
            B = 1.0; reasons.append("主行业=核心")
        elif sics[0] in related:
            B = 0.6; reasons.append("主行业=相关")
        if any(s in core for s in sics[1:]):
            if B < 0.5:
                B = 0.5
            reasons.append("副行业命中核心")
    biz = (row.get("业务标签") or "").lower()
    hit_kw = [k for k in keywords if k in biz]
    if hit_kw and B < 0.3:
        B = 0.3
    if hit_kw:
        reasons.append("业务关键词:" + "/".join(hit_kw[:3]))
    tags = set((row.get("岗位标签") or "").split(";"))
    if role and role in tags:
        R = 1.0; reasons.append(f"岗位命中:{role}")
    elif tags & adjacent:
        R = 0.6; reasons.append("相邻岗位:" + "/".join(sorted(tags & adjacent)[:3]))
    else:
        R = 0.2
    band = row.get("SizeBand", "")
    S = S_BASE.get(band, 0.4) * size_mult.get(band, 1.0)
    score = W["B"] * B + W["R"] * R + W["S"] * S
    return B, R, score, ";".join(reasons)

# 选数据源：有独立城市文件就用，否则扫 OTHER_CITIES
def city_fname(c):
    return re.sub(r"[^A-Z0-9]+", "_", c).strip("_") + ".csv"
src = outdir / "cities" / city_fname(city)
if not src.exists():
    src = outdir / "cities" / "OTHER_CITIES.csv"

results = []
scanned = 0
with src.open("r", encoding="utf-8-sig", newline="") as f:
    reader = csv.DictReader(f)
    header = reader.fieldnames
    for row in reader:
        if norm_city(row.get("城市")) != city:
            continue
        scanned += 1
        B, R, score, reason = evaluate(row)
        if B >= min_B and R >= min_R:
            results.append((score, row, reason))

results.sort(key=lambda x: (-x[0], x[1].get("IncorporationDate", "")))
out = match_dir / (cfg.get("name", "jd_match") + ".csv")
with out.open("w", encoding="utf-8-sig", newline="") as f:
    w = csv.writer(f)
    w.writerow(header + ["相关度得分", "匹配理由"])
    for score, row, reason in results:
        w.writerow([row[c] for c in header] + [f"{score:.3f}", reason])

print(json.dumps({"city": city, "scanned_in_city": scanned, "matched": len(results),
                  "output": str(out)}, ensure_ascii=False))