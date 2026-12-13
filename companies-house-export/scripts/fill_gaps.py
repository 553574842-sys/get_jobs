import sys
import threading
import time
import urllib.request
from pathlib import Path

out = Path(sys.argv[1])
SIZE = 494554856
url = "https://download.companieshouse.gov.uk/BasicCompanyDataAsOneFile-2026-11-01.zip"
opener = urllib.request.build_opener()

BLOCK = 512
if len(sys.argv) > 2:
    a, b = sys.argv[2].split(":")
    gaps = [(int(a), int(b))]
else:
    gaps = []
    with open(out, "rb") as f:
        start = None
        for off in range(0, SIZE, BLOCK):
            f.seek(off)
            buf = f.read(min(BLOCK, SIZE - off))
            zero = not any(buf)
            if zero and start is None:
                start = off
            elif not zero and start is not None:
                gaps.append((start, off - 1))
                start = None
        if start is not None:
            gaps.append((start, SIZE - 1))
    gaps = [(a, b) for a, b in gaps if b - a > BLOCK]
print("gaps:", [(a, b, (b - a + 1) // 1048576) for a, b in gaps], flush=True)
if not gaps:
    print("no gaps", flush=True)
    sys.exit(0)

tasks = []
for a, b in gaps:
    n = max(1, min(8, (b - a) // (4 << 20) + 1))
    step = (b - a + 1) // n
    for i in range(n):
        s = a + i * step
        e = b if i == n - 1 else s + step - 1
        tasks.append((s, e))

errors = []
def fetch(s, e):
    for attempt in range(6):
        req = urllib.request.Request(url, headers={"Range": f"bytes={s}-{e}"})
        try:
            with opener.open(req, timeout=45) as resp:
                data = resp.read()
            if len(data) != e - s + 1:
                raise IOError(f"short read {len(data)} != {e-s+1}")
            with open(out, "r+b") as f:
                f.seek(s)
                f.write(data)
            return
        except Exception as ex:
            errors.append(str(ex))
            time.sleep(2)
    errors.append(f"FAILED {s}-{e}")

print(f"filling with {len(tasks)} connections...", flush=True)
t0 = time.time()
threads = [threading.Thread(target=fetch, args=t, daemon=True) for t in tasks]
for t in threads:
    t.start()
for t in threads:
    t.join()
print(f"fill done in {time.time()-t0:.0f}s errors={len(errors)}", flush=True)
for e in errors[-8:]:
    print(e, flush=True)