"""批量核验 sources.json 的 O*NET / Prospects URL，报告失败项。"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))
import net


def main():
    urls = json.loads((ROOT / "_urls_to_verify.json").read_text(encoding="utf-8"))
    results = {}
    for kind in ("onet", "prospects"):
        for url in urls[kind]:
            meta = net.fetch(url)
            results[url] = {"status": meta["status"], "len": meta["textLen"], "title": meta["title"][:60]}
            print(f"{meta['status']:10} {meta['textLen']:6} {url}", flush=True)
    (ROOT / "_url_verify.json").write_text(json.dumps(results, ensure_ascii=False, indent=1), encoding="utf-8")
    bad = {u: r for u, r in results.items() if r["status"] != "ok"}
    print(f"\n=== 失败 {len(bad)} / {len(results)}")
    for u, r in bad.items():
        print(f"  {r['status']:10} {u}")


if __name__ == "__main__":
    main()