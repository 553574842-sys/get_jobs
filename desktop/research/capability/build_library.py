"""从 capability/library.json 导出打包用 capability_library.json（角色->方向->六字段能力）。"""
import json
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent
OUT = ROOT.parent / "capability_library.json"


def main():
    lib = json.loads((ROOT / "library.json").read_text(encoding="utf-8"))
    refs = json.loads((ROOT.parent / "reference_material.json").read_text(encoding="utf-8"))
    display = {r["roleId"]: r["displayName"] for r in refs["roles"]}
    roles = {}
    for cap in lib["capabilities"].values():
        if cap["status"] not in ("verified", "fallback"):
            continue
        record = {"id": cap["id"], "name": cap["name"], "status": cap["status"],
                  "fields": cap["fields"]}
        for assignment in cap.get("roles", []):
            rid = assignment["roleId"]
            role = roles.setdefault(rid, {"displayName": display.get(rid, rid), "directions": {}})
            direction = assignment.get("direction", cap["name"])
            entry = role["directions"].setdefault(direction, {"jdKeywords": [], "capabilities": []})
            entry["capabilities"].append({**record, "priority": assignment.get("priority", 2)})
            for keyword in cap.get("jdKeywords", []):
                if keyword not in entry["jdKeywords"]:
                    entry["jdKeywords"].append(keyword)
    for role in roles.values():
        role["directions"] = [
            {"direction": name, "jdKeywords": data["jdKeywords"],
             "capabilities": sorted(data["capabilities"], key=lambda c: c["priority"])}
            for name, data in role["directions"].items()
        ]
    out = {"version": 1,
           "generatedAt": datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds"),
           "capabilityCount": len(lib["capabilities"]), "roles": roles}
    OUT.write_text(json.dumps(out, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"导出 {len(roles)} 岗，{len(lib['capabilities'])} 能力 -> {OUT.name}")


if __name__ == "__main__":
    main()