"""相近岗位差异测试 + 全量覆盖检查。python pipeline.py test 运行。"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
RESEARCH = ROOT.parent
for path in (str(ROOT), str(RESEARCH)):
    if path not in sys.path:
        sys.path.insert(0, path)

import company_directory as directory
import pipeline

RAG_JD = """岗位职责：
1. 负责知识库问答产品的检索增强（RAG）方案设计与优化
2. 设计召回与重排评测集，衡量 Recall@K 与 NDCG
3. 核验生成回答的引用准确性，区分检索失败与生成失败
任职要求：
1. 熟悉向量检索、chunk 切片与 embedding
2. 具备评测集设计与坏例归因能力
加分项：
1. 有引用核验或幻觉治理经验优先"""

AGENT_JD = """岗位职责：
1. 负责 Agent 平台的工具调用编排与参数校验
2. 设计超时重试、失败恢复与转人工判准
3. 衡量单步工具调用成功率与整任务完成率
任职要求：
1. 熟悉 function calling 与工具 schema
2. 具备 Agent 可靠性与失败恢复设计能力
加分项：
1. 有转人工或熔断降级经验优先"""


def test_ai_pm_directions_differ():
    rag = directory.match_role_capabilities("ai-product-manager", RAG_JD)
    agent = directory.match_role_capabilities("ai-product-manager", AGENT_JD)
    rag_ids = {r["id"] for r in rag["capabilityRecords"]}
    agent_ids = {r["id"] for r in agent["capabilityRecords"]}
    assert any(i.startswith("cap-rag") for i in rag_ids), "RAG JD 应命中 RAG 能力"
    assert any(i.startswith("cap-agent") for i in agent_ids), "Agent JD 应命中 Agent 能力"
    assert rag_ids != agent_ids, "两方向应提取不同能力"
    assert not (rag_ids & {i for i in agent_ids if i.startswith("cap-agent")}), "RAG JD 不应命中 Agent 能力"
    # JD 要求链接
    assert any(r["jdRequirements"] for r in rag["capabilityRecords"]), "RAG 能力应链接 JD 要求"
    print(f"  AI PM 差异：RAG {sorted(rag_ids)} vs Agent {sorted(agent_ids)}")
    print(f"  RAG 方向 {rag['matchedDirections']}；Agent 方向 {agent['matchedDirections']}")


def test_no_jd_common_profile():
    profile = directory.match_role_capabilities("ai-product-manager", "")
    ids = {r["id"] for r in profile["capabilityRecords"]}
    assert any(i.startswith("cap-rag") for i in ids) and any(i.startswith("cap-agent") for i in ids)
    assert profile["jdGaps"] == []
    print(f"  无 JD 共通画像含 {len(ids)} 能力，覆盖全部方向")


def test_cross_role_distinction():
    roles = {"accountant": "会计", "marketing-specialist": "市场营销", "quality-engineer": "质量工程"}
    artifacts = {}
    for rid in roles:
        profile = directory.match_role_capabilities(rid, "")
        deliverables = set()
        metrics = set()
        for record in profile["capabilityRecords"]:
            deliverables.update(record["fields"]["deliverable"].split("、"))
            metrics.add(record["fields"]["metric"][:20])
        artifacts[rid] = deliverables
    acc, mkt, qual = artifacts["accountant"], artifacts["marketing-specialist"], artifacts["quality-engineer"]
    assert not (acc & mkt), "会计与营销交付物不应重叠"
    assert not (acc & qual), "会计与质量交付物不应重叠"
    assert not (mkt & qual), "营销与质量交付物不应重叠"
    print(f"  跨岗交付物区分：会计{len(acc)}项 / 营销{len(mkt)}项 / 质量{len(qual)}项，互不重叠")


def test_full_coverage():
    names = pipeline.catalog_names()
    refs = pipeline.reference_roles()
    synonym_index = {}
    for rid, role in refs.items():
        for synonym in [role["displayName"], role["roleId"], *role.get("synonyms", [])]:
            synonym_index.setdefault(pipeline.normalize(synonym), rid)
    lib = pipeline.library()["capabilities"]
    role_caps = {}
    for cap in lib.values():
        if cap["status"] in ("verified", "fallback"):
            for assignment in cap.get("roles", []):
                role_caps.setdefault(assignment["roleId"], []).append(cap)
    uncovered, generic = [], []
    for key, entry in names.items():
        rid = synonym_index.get(key)
        caps = role_caps.get(rid, [])
        if not caps:
            uncovered.append(entry["name"])
            continue
        if all(not pipeline.review_capability(c)[0] for c in caps):
            generic.append(entry["name"])
    assert not uncovered, f"未覆盖目录名：{uncovered[:10]}"
    assert not generic, f"仅通用词目录名：{generic[:10]}"
    print(f"  全量覆盖：{len(names)} 个目录名全部映射到非通用深能力，未覆盖 0，仅通用词 0")


def test_generic_rejection():
    generic = {"id": "x", "name": "通用", "fields": {
        "object": "负责日常业务数据处理与系统维护工作",
        "method": "负责需求分析、跨部门沟通、协调跟进，完成领导安排的日常工作",
        "judgment": "做好沟通协作与团队合作，确保项目顺利推进",
        "internTask": "协助参与需求分析与跨部门沟通协调跟进",
        "deliverable": "做好相关工作", "metric": "完成工作任务"}}
    passed, issues = pipeline.review_capability(generic)
    assert not passed and any("通用词" in i for i in issues)
    print(f"  通用词条目被退回：{len(issues)} 项问题")


def main():
    tests = [test_ai_pm_directions_differ, test_no_jd_common_profile,
             test_cross_role_distinction, test_full_coverage, test_generic_rejection]
    failed = 0
    for test in tests:
        try:
            test()
            print(f"PASS {test.__name__}")
        except AssertionError as error:
            failed += 1
            print(f"FAIL {test.__name__}: {error}")
    print(f"\n{len(tests) - failed}/{len(tests)} 通过")
    return failed


if __name__ == "__main__":
    sys.exit(1 if main() else 0)