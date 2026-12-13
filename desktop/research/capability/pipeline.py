"""Get Jobs 全量岗位专业能力研究管线。

可断点续跑：每个能力按 ingest→search→fetch→bind→review 推进，状态写入 library.json，
检索结果缓存于 state.json，重跑自动跳过已完成项。

用法：
  python pipeline.py ingest            载入 seeds/*.json 能力稿
  python pipeline.py run [--family F]  顺序执行 search/fetch/bind/review/map/report
  python pipeline.py search|fetch|bind|review|map|report
  python pipeline.py status            覆盖与进度统计
  python pipeline.py test              相近岗位差异测试 + 全量覆盖检查
"""
import argparse
import hashlib
import json
import re
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))
import net

REPO = ROOT.parents[2]
CATALOG = REPO / "front" / "public" / "experience-roles.json"
REFERENCE = ROOT.parent / "reference_material.json"
SEEDS = ROOT / "seeds"
LIBRARY = ROOT / "library.json"
STATE = ROOT / "state.json"
EVIDENCE = ROOT / "evidence.jsonl"
ROLE_MAP = ROOT / "role_map.json"
NAME_MAP = ROOT / "name_map.json"

FIELD_KEYS = ("object", "method", "judgment", "internTask", "deliverable", "metric")
FIELD_MIN = {"object": 18, "method": 28, "judgment": 28, "internTask": 22, "deliverable": 12, "metric": 22}
GENERIC_TERMS = ["需求分析", "跨部门沟通", "协调跟进", "沟通协作", "团队合作", "团队协作",
                 "项目管理", "数据分析", "报告撰写", "沟通协调", "领导安排", "日常工作",
                 "communication", "teamwork", "coordination", "ad-hoc"]


def now():
    return datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds")


def load(path, default):
    if path.exists():
        return json.loads(path.read_text(encoding="utf-8"))
    return default


def save(path, data):
    tmp = path.with_suffix(path.suffix + ".tmp")
    tmp.write_text(json.dumps(data, ensure_ascii=False, indent=1), encoding="utf-8")
    tmp.replace(path)


def library():
    return load(LIBRARY, {"capabilities": {}, "updatedAt": None})


def state():
    return load(STATE, {"seedHashes": {}, "searches": {}})


def normalize(value):
    return re.sub(r"\s+", "", str(value).strip()).casefold()


def catalog_names():
    data = json.loads(CATALOG.read_text(encoding="utf-8"))
    names = {}
    for catalog in data["catalogs"]:
        for group in catalog["groups"]:
            for role in group["roles"]:
                key = normalize(role)
                entry = names.setdefault(key, {"name": role, "groups": []})
                if group["name"] not in entry["groups"]:
                    entry["groups"].append(group["name"])
    return names


def reference_roles():
    data = json.loads(REFERENCE.read_text(encoding="utf-8"))
    return {r["roleId"]: r for r in data["roles"]}


# ---------- 复核门槛 ----------

def review_capability(cap):
    """返回 (passed, issues)。六字段齐全、具体、可验收；退回只有通用词的条目。"""
    issues = []
    fields = cap.get("fields", {})
    for key in FIELD_KEYS:
        value = (fields.get(key) or "").strip()
        if len(value) < FIELD_MIN[key]:
            issues.append(f"{key}:内容过短或缺失({len(value)}<{FIELD_MIN[key]})")
    method = (fields.get("method") or "")
    judgment = (fields.get("judgment") or "")
    metric = (fields.get("metric") or "")
    intern = (fields.get("internTask") or "")
    # 通用词密度：剔除通用词后剩余实质内容过少 → 退回
    for key, value in (("method", method), ("judgment", judgment), ("internTask", intern)):
        residual = value
        for term in GENERIC_TERMS:
            residual = residual.replace(term, "")
        residual = re.sub(r"[\s，。、；;,.和与及负责协助参与]", "", residual)
        if len(value) >= FIELD_MIN[key] and len(residual) < 8:
            issues.append(f"{key}:仅通用词，缺乏岗位区分度")
    # 量化口径须含计算方式或计数/单位
    if metric and not re.search(r"[=÷/]|计算|公式|率|笔数|条数|次数|个数|占比|天数|工时|轮次|[一-鿿]数|[一-鿿]量|时长|周期|耗时", metric):
        issues.append("metric:缺少计算方式或计数口径")
    if metric and not re.search(r"[=÷/]|率|数|占比|比|量|时长|轮次|周期", metric):
        issues.append("metric:缺少可计算指标")
    # 判断须含异常/区分/通过标准之一以上
    if judgment and not re.search(r"异常|区分|差异|错误|失败|通过|合格|标准|判|阈值|正常", judgment):
        issues.append("judgment:缺少异常判别或验收标准")
    # 交付物须是可检查成果：含成果词，或为多项并列的具体清单
    deliverable = (fields.get("deliverable") or "")
    artifact = re.search(r"表|底稿|报告|清单|台账|记录|集|文档|稿|图|库|案|单|评测|看板|纪要|规范|脚本|说明书|模型|矩阵|标准|方案|配置|代码|用例|规则|计划|合同|图纸|规程|预测|评估|分析", deliverable)
    listed = len([x for x in re.split(r"[、，,]", deliverable) if x.strip()]) >= 2
    if deliverable and not (artifact or listed):
        issues.append("deliverable:未命名可检查成果")
    return (not issues), issues


# ---------- 阶段 ----------

def stage_ingest():
    lib = library()
    st = state()
    added = updated = 0
    for path in sorted(SEEDS.glob("*.json")):
        digest = hashlib.sha1(path.read_bytes()).hexdigest()
        if st["seedHashes"].get(path.name) == digest:
            continue
        seed = json.loads(path.read_text(encoding="utf-8"))
        family = seed.get("family", path.stem)
        for cap in seed.get("capabilities", []):
            cid = cap["id"]
            record = lib["capabilities"].get(cid, {})
            old_fields = record.get("fields")
            fields_changed = old_fields != cap["fields"]
            new_plan = cap.get("evidencePlan", [])
            old_plan = {(p.get("url"), p.get("query")): p for p in record.get("evidencePlan", [])}
            for item in new_plan:
                old = old_plan.get((item.get("url"), item.get("query")))
                if old:
                    for flag in ("resolvedUrl", "failed", "gap", "candidates"):
                        if flag in old:
                            item[flag] = old[flag]
            record.update({
                "id": cid, "name": cap["name"], "family": family,
                "fields": cap["fields"], "jdKeywords": cap.get("jdKeywords", []),
                "roles": cap.get("roles", []),
                "evidencePlan": new_plan,
                "evidence": record.get("evidence", []),
                "ingestedAt": now(),
            })
            if fields_changed or "status" not in record:
                record["status"] = "authored"
                record["review"] = None
            lib["capabilities"][cid] = record
            if fields_changed or not old_fields:
                added += 1
            else:
                updated += 1
        st["seedHashes"][path.name] = digest
    lib["updatedAt"] = now()
    save(LIBRARY, lib)
    save(STATE, st)
    print(f"ingest: 载入 {added} 新能力，更新 {updated}；库内共 {len(lib['capabilities'])}")


def _plan_items(cap, kind):
    return [item for item in cap.get("evidencePlan", []) if item.get("kind") == kind]


def stage_search(family=None):
    lib = library()
    st = state()
    queries = 0
    for cap in lib["capabilities"].values():
        if family and cap.get("family") != family:
            continue
        for item in cap.get("evidencePlan", []):
            if not item.get("query") or item.get("resolvedUrl") or item.get("failed"):
                continue
            query = item["query"]
            if query not in st["searches"]:
                st["searches"][query] = net.search(query)
                queries += 1
            item["candidates"] = st["searches"][query][:8]
    save(STATE, st)
    save(LIBRARY, lib)
    print(f"search: 新检索 {queries} 条查询")


def stage_fetch(family=None):
    lib = library()
    urls = set()
    for cap in lib["capabilities"].values():
        if family and cap.get("family") != family:
            continue
        for item in cap.get("evidencePlan", []):
            if item.get("url"):
                urls.add(item["url"])
            urls.update(item.get("candidates", []) or [])
    done = 0
    for url in sorted(urls):
        meta = net.fetch(url)
        if meta["status"] == "ok":
            done += 1
    print(f"fetch: 处理 {len(urls)} 个 URL，正文可用 {done}")


def _page_ok(url):
    path = net.cache_path(url)
    meta_path = path.with_suffix(".json")
    if not path.exists() or not meta_path.exists():
        return None
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    if meta["status"] != "ok":
        return None
    meta["text"] = path.read_text(encoding="utf-8")
    return meta


def _bind_item(cap, item):
    """为一个证据计划项找支持页面：直接 URL 优先，其次候选；关键词须命中。"""
    expect = [k.casefold() for k in item.get("expect", [])]
    urls = ([item["url"]] if item.get("url") else []) + (item.get("candidates", []) or [])
    for url in urls:
        meta = _page_ok(url)
        if not meta:
            continue
        low = meta["text"].casefold()
        hits = sum(1 for k in expect if k in low)
        if expect and hits < max(1, len(expect) - 1):
            continue
        quote = net.find_quote(meta["text"], item.get("expect", []))
        if not quote:
            continue
        return {"url": url, "title": meta["title"], "quote": quote,
                "published": item.get("published", "unknown"),
                "verified": meta["fetchedAt"][:10],
                "supports": item.get("supports", []),
                "kind": item.get("kind"), "level": item.get("level", "any"),
                "region": item.get("region", "global")}
    return None


def stage_bind(family=None):
    lib = library()
    bound = failed = 0
    evidence_records = []
    for cap in lib["capabilities"].values():
        if family and cap.get("family") != family:
            continue
        cap.setdefault("evidence", [])
        existing = {e["url"] for e in cap["evidence"]}
        for item in cap.get("evidencePlan", []):
            if item.get("resolvedUrl") or item.get("failed"):
                continue
            result = _bind_item(cap, item)
            if result:
                item["resolvedUrl"] = result["url"]
                if result["url"] not in existing:
                    record = {"capabilityId": cap["id"], **result}
                    cap["evidence"].append(record)
                    evidence_records.append(record)
                    existing.add(result["url"])
                bound += 1
            else:
                # 自动扩查：放宽关键词或换查询变体
                alt = _auto_expand(cap, item)
                if alt:
                    item["resolvedUrl"] = alt["url"]
                    if alt["url"] not in existing:
                        record = {"capabilityId": cap["id"], **alt}
                        cap["evidence"].append(record)
                        evidence_records.append(record)
                        existing.add(alt["url"])
                    bound += 1
                else:
                    item["failed"] = True
                    item["gap"] = "未找到命中关键词的可抓来源"
                    failed += 1
    save(LIBRARY, lib)
    if evidence_records:
        with EVIDENCE.open("a", encoding="utf-8") as stream:
            for record in evidence_records:
                stream.write(json.dumps(record, ensure_ascii=False) + "\n")
    print(f"bind: 绑定证据 {bound}，失败 {failed}")


def _auto_expand(cap, item):
    """缺口自动处理：对 jd 项尝试查询变体（地区/职级），对 doc 项尝试搜索。"""
    if item.get("kind") == "jd":
        base = item["query"]
        variants = [base + " uk", base + " junior OR entry level",
                    re.sub(r'"', "", base) + " job description"]
        st = state()
        for query in variants:
            if query not in st["searches"]:
                st["searches"][query] = net.search(query)
            for url in st["searches"][query][:6]:
                meta = net.fetch(url)
                if meta["status"] != "ok":
                    continue
                low = meta["text"].casefold()
                expect = [k.casefold() for k in item.get("expect", [])]
                if expect and sum(1 for k in expect if k in low) < 1:
                    continue
                quote = net.find_quote(meta["text"], item.get("expect", []))
                if quote:
                    save(STATE, st)
                    return {"url": url, "title": meta["title"], "quote": quote,
                            "published": "unknown", "verified": meta["fetchedAt"][:10],
                            "supports": item.get("supports", []), "kind": "jd",
                            "level": item.get("level", "any"), "region": "global",
                            "note": "自动扩查命中"}
        save(STATE, st)
    return None


def stage_review(family=None):
    lib = library()
    counts = {"verified": 0, "fallback": 0, "rejected": 0}
    for cap in lib["capabilities"].values():
        if family and cap.get("family") != family:
            continue
        passed, issues = review_capability(cap)
        has_evidence = bool(cap.get("evidence"))
        if not passed:
            status = "rejected"
        elif has_evidence:
            status = "verified"
        else:
            status = "fallback"
        cap["status"] = status
        cap["review"] = {"passed": passed, "issues": issues,
                         "evidenceCount": len(cap.get("evidence", [])), "reviewedAt": now()}
        counts[status] += 1
    lib["updatedAt"] = now()
    save(LIBRARY, lib)
    print(f"review: 专岗证据 {counts['verified']}，通用回退 {counts['fallback']}，退回 {counts['rejected']}")


def stage_map():
    lib = library()
    refs = reference_roles()
    names = catalog_names()
    # 角色 -> 方向 -> 能力
    role_map = {}
    for cap in lib["capabilities"].values():
        if cap["status"] == "rejected":
            continue
        for assignment in cap.get("roles", []):
            rid = assignment["roleId"]
            role = role_map.setdefault(rid, {"roleId": rid, "directions": {}})
            direction = assignment.get("direction", cap["name"])
            entry = role["directions"].setdefault(direction, {"capabilities": [], "jdKeywords": []})
            entry["capabilities"].append({"id": cap["id"], "name": cap["name"],
                                          "priority": assignment.get("priority", 2),
                                          "status": cap["status"]})
            for keyword in cap.get("jdKeywords", []):
                if keyword not in entry["jdKeywords"]:
                    entry["jdKeywords"].append(keyword)
    # 标准岗同义词 -> 原名映射
    synonym_index = {}
    for rid, role in refs.items():
        for synonym in [role["displayName"], role["roleId"], *role.get("synonyms", [])]:
            synonym_index.setdefault(normalize(synonym), rid)
    name_map = {}
    for key, entry in names.items():
        rid = synonym_index.get(key)
        role = role_map.get(rid) if rid else None
        directions = []
        if role:
            for direction, data in role["directions"].items():
                directions.append({"direction": direction,
                                   "capabilities": sorted(data["capabilities"], key=lambda c: c["priority"])})
        name_map[key] = {"name": entry["name"], "groups": entry["groups"],
                         "roleId": rid, "directions": directions}
    save(ROLE_MAP, role_map)
    save(NAME_MAP, name_map)
    mapped = sum(1 for v in name_map.values() if v["roleId"] and v["directions"])
    print(f"map: 目录 {len(name_map)} 名，已映射到深能力 {mapped}")


def coverage():
    lib = library()
    names = load(NAME_MAP, {})
    refs = reference_roles()
    synonym_index = {}
    for rid, role in refs.items():
        for synonym in [role["displayName"], role["roleId"], *role.get("synonyms", [])]:
            synonym_index.setdefault(normalize(synonym), rid)
    role_caps = {}
    for cap in lib["capabilities"].values():
        if cap["status"] == "rejected":
            continue
        for assignment in cap.get("roles", []):
            role_caps.setdefault(assignment["roleId"], []).append(cap)
    stats = {"专岗证据": 0, "继承能力": 0, "通用回退": 0, "待补": 0}
    detail = {}
    for key, entry in names.items():
        rid = synonym_index.get(key)
        caps = role_caps.get(rid, [])
        # 专岗证据：该岗是某能力的主岗（证据按该岗职业页采集）；否则为继承共享能力
        own = [c for c in caps if c["status"] == "verified"
               and c.get("roles") and c["roles"][0]["roleId"] == rid]
        inherited = [c for c in caps if c["status"] == "verified" and c not in own]
        fallback = [c for c in caps if c["status"] == "fallback"]
        if own:
            bucket = "专岗证据"
        elif inherited:
            bucket = "继承能力"
        elif fallback:
            bucket = "通用回退"
        else:
            bucket = "待补"
        stats[bucket] += 1
        detail[key] = {"name": entry["name"], "roleId": rid, "bucket": bucket,
                       "capabilityCount": len(caps)}
    return stats, detail


def stage_report():
    lib = library()
    stats, detail = coverage()
    total = sum(stats.values())
    caps = lib["capabilities"].values()
    cap_status = {}
    for cap in caps:
        cap_status[cap["status"]] = cap_status.get(cap["status"], 0) + 1
    report = {
        "generatedAt": now(),
        "catalogNames": total,
        "standardRoles": len(reference_roles()),
        "capabilities": len(lib["capabilities"]),
        "capabilityStatus": cap_status,
        "nameCoverage": stats,
        "evidenceRecords": sum(1 for _ in EVIDENCE.open(encoding="utf-8")) if EVIDENCE.exists() else 0,
    }
    save(ROOT / "coverage.json", report)
    # 补查任务书：列出退回/回退/待补能力及其缺口
    gaps = []
    for cap in caps:
        if cap["status"] in ("rejected", "fallback"):
            failed_plans = [p for p in cap.get("evidencePlan", []) if p.get("failed")]
            gaps.append({"id": cap["id"], "name": cap["name"], "status": cap["status"],
                         "issues": (cap.get("review") or {}).get("issues", []),
                         "failedPlans": [{"query": p.get("query"), "url": p.get("url"),
                                          "gap": p.get("gap")} for p in failed_plans],
                         "roles": [a["roleId"] for a in cap.get("roles", [])]})
    pending_roles = sorted({rid for rid in reference_roles()
                            if not any(c["status"] in ("verified", "fallback")
                                       for c in caps for a in c.get("roles", []) if a["roleId"] == rid)})
    save(ROOT / "gaps.json", {"gaps": gaps, "pendingRoles": pending_roles})
    lines = ["# 全量岗位专业能力研究覆盖报告", "",
             f"生成时间：{report['generatedAt']}", "",
             f"- 目录原名：{total}",
             f"- 标准岗：{report['standardRoles']}",
             f"- 能力记录：{report['capabilities']}（{cap_status}）",
             f"- 证据记录：{report['evidenceRecords']}", "",
             "## 目录覆盖", ""]
    for bucket, count in stats.items():
        lines.append(f"- {bucket}：{count}（{count * 100 // max(total, 1)}%）")
    lines += ["", "## 待补标准岗", ", ".join(pending_roles) or "无", "",
              f"## 补查能力缺口：{len(gaps)} 条（详见 gaps.json）", ""]
    (ROOT / "report.md").write_text("\n".join(lines), encoding="utf-8")
    print(f"report: 目录 {total}，覆盖 {stats}，缺口 {len(gaps)}，待补岗 {len(pending_roles)}")


def stage_status():
    lib = library()
    caps = list(lib["capabilities"].values())
    by_status = {}
    for cap in caps:
        by_status[cap["status"]] = by_status.get(cap["status"], 0) + 1
    print(f"能力 {len(caps)}：{by_status}")
    if NAME_MAP.exists():
        stats, _ = coverage()
        print(f"目录覆盖：{stats}")


def stage_run(family=None):
    stage_ingest()
    stage_search(family)
    stage_fetch(family)
    stage_bind(family)
    stage_review(family)
    stage_map()
    stage_report()


def main():
    parser = argparse.ArgumentParser(description="Get Jobs 全量岗位专业能力研究")
    parser.add_argument("stage", choices=["ingest", "search", "fetch", "bind", "review",
                                          "map", "report", "run", "status", "test"])
    parser.add_argument("--family", help="限定能力族")
    args = parser.parse_args()
    if args.stage == "test":
        import tests
        tests.main()
        return
    {"ingest": stage_ingest, "search": lambda: stage_search(args.family),
     "fetch": lambda: stage_fetch(args.family), "bind": lambda: stage_bind(args.family),
     "review": lambda: stage_review(args.family), "map": stage_map,
     "report": stage_report, "run": lambda: stage_run(args.family),
     "status": stage_status}[args.stage]()


if __name__ == "__main__":
    main()