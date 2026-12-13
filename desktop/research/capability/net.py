"""经系统代理的检索与抓取层：Bing 搜索、curl 抓取、HTML 转文本、本地缓存。"""
import base64
import hashlib
import html
import json
import os
import re
import subprocess
import time
import urllib.parse
from datetime import datetime, timezone
from html.parser import HTMLParser
from pathlib import Path

ROOT = Path(__file__).resolve().parent
CACHE = ROOT / "cache"
PROXY = os.environ.get("GETJOBS_RESEARCH_PROXY", "http://127.0.0.1:7890")
UA = ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
SEARCH_PAUSE = float(os.environ.get("GETJOBS_SEARCH_PAUSE", "2.5"))


def now():
    return datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds")


def log(event, **details):
    with (ROOT / "retrieval.jsonl").open("a", encoding="utf-8") as stream:
        stream.write(json.dumps({"time": now(), "event": event, **details}, ensure_ascii=False) + "\n")


class TextExtractor(HTMLParser):
    SKIP = {"script", "style", "noscript", "svg", "head"}

    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.parts = []
        self.title = ""
        self._skip = 0
        self._in_title = False

    def handle_starttag(self, tag, attrs):
        if tag in self.SKIP:
            self._skip += 1
        if tag == "title":
            self._in_title = True
        if tag in ("p", "div", "li", "tr", "h1", "h2", "h3", "h4", "br", "section"):
            self.parts.append("\n")

    def handle_endtag(self, tag):
        if tag in self.SKIP and self._skip:
            self._skip -= 1
        if tag == "title":
            self._in_title = False

    def handle_data(self, data):
        if self._in_title:
            self.title += data
        elif not self._skip:
            self.parts.append(data)

    def text(self):
        raw = "".join(self.parts)
        raw = re.sub(r"[ \t\r\f\v]+", " ", raw)
        raw = re.sub(r"\n\s*\n+", "\n", raw)
        return raw.strip()


def html_to_text(markup):
    parser = TextExtractor()
    try:
        parser.feed(markup)
    except Exception:
        pass
    return parser.title.strip(), parser.text()


def curl(url, timeout=30, binary=False):
    command = ["curl", "-s", "--proxy", PROXY, "-L", "-m", str(timeout),
               "-A", UA, "--compressed", url]
    result = subprocess.run(command, capture_output=True, timeout=timeout + 15)
    if result.returncode != 0:
        raise OSError(f"curl 退出码 {result.returncode}: {result.stderr.decode('utf-8', 'replace')[:200]}")
    return result.stdout if binary else result.stdout.decode("utf-8", "replace")


def cache_path(url):
    return CACHE / (hashlib.sha1(url.encode("utf-8")).hexdigest()[:16] + ".txt")


def _pdf_text(data):
    import tempfile
    with tempfile.NamedTemporaryFile(suffix=".pdf", delete=False) as handle:
        handle.write(data)
        path = handle.name
    try:
        result = subprocess.run(["pdftotext", "-layout", path, "-"],
                                capture_output=True, timeout=60)
        return result.stdout.decode("utf-8", "replace")
    finally:
        os.unlink(path)


def fetch(url, timeout=30, refresh=False):
    """抓取页面并转文本（HTML 或 PDF），带缓存。返回 {url,title,text,status,fetchedAt}。"""
    path = cache_path(url)
    meta_path = path.with_suffix(".json")
    if not refresh and path.exists() and meta_path.exists():
        meta = json.loads(meta_path.read_text(encoding="utf-8"))
        meta["text"] = path.read_text(encoding="utf-8")
        return meta
    CACHE.mkdir(parents=True, exist_ok=True)
    status, title, text = "ok", "", ""
    is_pdf = url.lower().split("?")[0].endswith(".pdf")
    try:
        if is_pdf:
            data = curl(url, timeout, binary=True)
            if data[:4] != b"%PDF":
                status = "not-pdf"
            else:
                text = _pdf_text(data)
                title = url.rsplit("/", 1)[-1]
                if len(text) < 200:
                    status = "pdf-empty"
        else:
            markup = curl(url, timeout)
            if markup.lstrip()[:4] == "%PDF":
                text = _pdf_text(markup.encode("utf-8", "replace"))
                title = url.rsplit("/", 1)[-1]
            else:
                title, text = html_to_text(markup)
            low = text.casefold()
            tlow = title.casefold()
            if ("page not found" in tlow or tlow.strip() in ("404", "404 not found")
                    or "page not found" in low[:600] or "404 - page not found" in low):
                status = "not-found"
            elif len(text) < 400 or "enable javascript" in low or "please enable js" in low:
                status = "js-shell"
            elif len(text) < 1200 and ("captcha" in low or "verify you are human" in low or "access denied" in low):
                status = "blocked"
    except (OSError, subprocess.TimeoutExpired) as error:
        status = "error"
        text = str(error)
    meta = {"url": url, "title": title, "status": status,
            "fetchedAt": now(), "textLen": len(text)}
    path.write_text(text, encoding="utf-8")
    meta_path.write_text(json.dumps(meta, ensure_ascii=False), encoding="utf-8")
    log("fetch", url=url, status=status, textLen=len(text), title=title[:120])
    meta["text"] = text
    return meta


def _ddg_links(markup):
    links = []
    for href in re.findall(r'class="result__a"[^>]*href="([^"]+)"', markup):
        href = html.unescape(href)
        if "uddg=" in href:
            match = re.search(r"uddg=([^&]+)", href)
            if match:
                href = urllib.parse.unquote(match.group(1))
        if href.startswith("http") and "duckduckgo.com" not in href:
            links.append(href)
    seen, out = set(), []
    for link in links:
        if link not in seen:
            seen.add(link)
            out.append(link)
    return out


def search(query, count=15, pause=True):
    """DuckDuckGo HTML（POST）搜索，返回候选 URL 列表。Bing 仅作备用。"""
    try:
        result = subprocess.run(
            ["curl", "-s", "--proxy", PROXY, "-m", "25", "-A", UA, "--compressed",
             "--data-urlencode", "q=" + query, "https://html.duckduckgo.com/html/"],
            capture_output=True, timeout=40)
        markup = result.stdout.decode("utf-8", "replace")
        links = _ddg_links(markup)
    except (OSError, subprocess.TimeoutExpired) as error:
        log("search", query=query, status="error", detail=str(error)[:200])
        return []
    log("search", query=query, status="ok" if links else "no-results", results=len(links))
    if pause:
        time.sleep(SEARCH_PAUSE)
    return links[:count]


def find_quote(text, keywords, width=260):
    """在页面文本中找包含全部关键词（或任一关键词）的句子片段，作为证据摘录。"""
    sentences = re.split(r"(?<=[.!?。！？;；])\s+|\n", text)
    keywords = [k.casefold() for k in keywords if k]
    best, best_score = "", 0
    for i, sentence in enumerate(sentences):
        low = sentence.casefold()
        hits = sum(1 for k in keywords if k in low)
        if hits == 0:
            continue
        window = " ".join(sentences[i:i + 2]).strip()
        score = hits * 100 + min(len(window), width)
        if score > best_score:
            best, best_score = window, score
    if not best:
        return ""
    best = re.sub(r"\s+", " ", best).strip()
    return best[:width]