import subprocess
import sys
import time
import zipfile
from pathlib import Path

base = Path(r"D:\get_jobs\companies-house-export")
zip_path = base / "raw" / "BasicCompanyDataAsOneFile-2026-11-01.zip"
csv_path = base / "extracted" / "BasicCompanyDataAsOneFile-2026-11-01.csv"
SIZE = 494554856

print("waiting for download...", flush=True)
t0 = time.time()
while True:
    if zip_path.exists() and zip_path.stat().st_size == SIZE:
        with open(zip_path, "rb") as f:
            f.seek(-65557, 2)
            tail = f.read()
        if b"PK\x05\x06" in tail:
            try:
                with zipfile.ZipFile(zip_path) as z:
                    if z.testzip() is None:
                        break
                print("zip verified", flush=True)
            except Exception as e:
                print("zip not ready:", e, flush=True)
    if time.time() - t0 > 3600:
        print("TIMEOUT waiting for download", flush=True)
        sys.exit(1)
    time.sleep(20)

print("download complete, extracting...", flush=True)
(base / "extracted").mkdir(exist_ok=True)
with zipfile.ZipFile(zip_path) as z:
    z.extractall(base / "extracted")
print("extracted:", csv_path.stat().st_size, "bytes", flush=True)

py = sys.executable
for script, args in [
    ("recover_no_accounts.py", [str(csv_path), str(base)]),
    ("search_ai_startups.py", [str(base / "output_uk"), "2023"]),
]:
    print("running", script, flush=True)
    r = subprocess.run([py, "-I", "-X", "utf8", str(base / "scripts" / script)] + args)
    if r.returncode != 0:
        print(script, "FAILED", r.returncode, flush=True)
        sys.exit(r.returncode)
print("PIPELINE DONE", flush=True)