import sys
import threading
import time
import urllib.request

url = "https://download.companieshouse.gov.uk/BasicCompanyDataAsOneFile-2026-11-01.zip"
out = sys.argv[1]
n = int(sys.argv[2]) if len(sys.argv) > 2 else 16
proxy = sys.argv[3] if len(sys.argv) > 3 else None
SIZE = 494554856

handlers = []
if proxy:
    handlers.append(urllib.request.ProxyHandler({"http": proxy, "https": proxy}))
opener = urllib.request.build_opener(*handlers)

with open(out, "wb") as f:
    f.truncate(SIZE)

chunk = SIZE // n
ranges = [(i * chunk, SIZE - 1 if i == n - 1 else (i + 1) * chunk - 1) for i in range(n)]
done = [0] * n
errors = []
lock = threading.Lock()

def fetch(i):
    start, end = ranges[i]
    for attempt in range(5):
        pos = start + done[i]
        if pos > end:
            return
        req = urllib.request.Request(url, headers={"Range": f"bytes={pos}-{end}"})
        try:
            with opener.open(req, timeout=60) as resp, open(out, "r+b") as f:
                f.seek(pos)
                while True:
                    buf = resp.read(262144)
                    if not buf:
                        break
                    f.write(buf)
                    with lock:
                        done[i] += len(buf)
            if start + done[i] > end:
                return
        except Exception as e:
            with lock:
                errors.append(f"chunk{i} attempt{attempt}: {e}")
            time.sleep(2)
    errors.append(f"chunk{i} FAILED after retries")

threads = [threading.Thread(target=fetch, args=(i,), daemon=True) for i in range(n)]
t0 = time.time()
for t in threads:
    t.start()
while any(t.is_alive() for t in threads):
    time.sleep(10)
    total = sum(done)
    el = time.time() - t0
    print(f"{total/SIZE*100:5.1f}%  {total/1e6:7.1f}MB  {total/el/1024:7.0f}KB/s", flush=True)
for t in threads:
    t.join()
total = sum(done)
print(f"finished {total}/{SIZE} bytes, errors={len(errors)}", flush=True)
for e in errors[-10:]:
    print(e, flush=True)
sys.exit(0 if total == SIZE else 1)