"""把紧凑能力规格 specs/*.json 解析为 seeds/*.json（自动分配证据 URL）。

规格 ev 项 src 取值：
  onet      -> 主岗位（首个 roles）的 O*NET 职业页
  prospects -> 主岗位的 Prospects profile
  docN      -> 本族 family_docs 第 N 个官方文档
  以 http 开头 -> 直接 URL
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))

SOURCES = json.loads((ROOT / "sources.json").read_text(encoding="utf-8"))
FAMILY_DOCS = json.loads((ROOT / "family_docs.json").read_text(encoding="utf-8"))
VERIFY = ROOT / "_url_verify.json"
BAD = set()
if VERIFY.exists():
    BAD = {u for u, r in json.loads(VERIFY.read_text(encoding="utf-8")).items() if r["status"] != "ok"}
FVERIFY = ROOT / "_familydoc_verify.json"
if FVERIFY.exists():
    BAD |= {u for u, r in json.loads(FVERIFY.read_text(encoding="utf-8")).items() if r["status"] != "ok"}


def resolve(src, family, primary_role):
    if src.startswith("http"):
        return src, "doc"
    if src == "onet":
        return SOURCES.get(primary_role, {}).get("onet"), "occupation-profile"
    if src == "prospects":
        return SOURCES.get(primary_role, {}).get("prospects"), "job-profile"
    if src.startswith("doc"):
        docs = FAMILY_DOCS.get(family, [])
        index = int(src[3:])
        return (docs[index] if index < len(docs) else None), "doc"
    return None, "doc"


def main():
    specs_dir = ROOT / "specs"
    seeds_dir = ROOT / "seeds"
    seeds_dir.mkdir(exist_ok=True)
    total = 0
    for path in sorted(specs_dir.glob("*.json")):
        spec = json.loads(path.read_text(encoding="utf-8"))
        family = spec.get("family", path.stem)
        caps = []
        for cap in spec["capabilities"]:
            primary = cap["roles"][0]["roleId"] if cap.get("roles") else None
            plan = []
            for ev in cap.get("ev", []):
                url, kind = resolve(ev["src"], family, primary)
                if not url or url in BAD:
                    # 回退到主岗位 O*NET 职业页（全岗已验证可靠）
                    url = SOURCES.get(primary, {}).get("onet")
                    kind = "occupation-profile"
                if not url or url in BAD:
                    continue
                plan.append({"kind": kind, "url": url, "expect": ev.get("expect", []),
                             "supports": ev.get("supports", []),
                             "region": ev.get("region", "global")})
            caps.append({"id": cap["id"], "name": cap["name"],
                         "jdKeywords": cap.get("jdKeywords", []),
                         "roles": cap.get("roles", []), "fields": cap["fields"],
                         "evidencePlan": plan})
        out = seeds_dir / (path.stem + ".json")
        out.write_text(json.dumps({"family": family, "capabilities": caps}, ensure_ascii=False, indent=1),
                       encoding="utf-8")
        total += len(caps)
        print(f"{path.stem}: {len(caps)} 能力 -> {out.name}")
        for ext in spec.get("extend", []):
            _extend(seeds_dir, ext["id"], ext.get("roles", []))
    print(f"共生成 {total} 能力")


def _extend(seeds_dir, cap_id, roles):
    for path in seeds_dir.glob("*.json"):
        data = json.loads(path.read_text(encoding="utf-8"))
        for cap in data.get("capabilities", []):
            if cap["id"] == cap_id:
                existing = {(r["roleId"], r.get("direction")) for r in cap.get("roles", [])}
                for role in roles:
                    if (role["roleId"], role.get("direction")) not in existing:
                        cap.setdefault("roles", []).append(role)
                path.write_text(json.dumps(data, ensure_ascii=False, indent=1), encoding="utf-8")
                print(f"  extend {cap_id} += {len(roles)} 岗 ({path.name})")
                return


if __name__ == "__main__":
    main()