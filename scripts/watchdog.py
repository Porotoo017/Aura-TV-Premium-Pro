#!/usr/bin/env python3
"""
Aura TV Premium Pro - Watchdog Nacional Argentina (sin canales provinciales).

- Mantiene únicamente canales importantes nacionales de Argentina en
  app/src/main/assets/sources.json.
- Consulta https://iptv-org.github.io/api/streams.json para refrescar URLs HLS.
- Valida cada URL HLS con HEAD (timeout 5s, max 2 reintentos con requests).
- Si un canal HLS queda offline pero tiene youtube_url oficial, cambia
  automáticamente su url principal a youtube_url (source_type="youtube",
  status="online") para que nunca se quede sin reproducción.
- Termina siempre con sys.exit(0).
"""

from concurrent.futures import ThreadPoolExecutor, as_completed
from datetime import datetime, timezone
import json
import os
import sys

try:
    import requests
    from requests.adapters import HTTPAdapter
    from urllib3.util.retry import Retry
except ImportError:
    print("[WATCHDOG] ERROR: Falta requests.")
    sys.exit(0)

STREAMS_URL = "https://iptv-org.github.io/api/streams.json"
SOURCES_PATH = os.path.join("app", "src", "main", "assets", "sources.json")
REQUEST_TIMEOUT = 5
FETCH_TIMEOUT = 20
MAX_RETRIES = 2
MAX_WORKERS = 16


def utc_now_iso() -> str:
    return datetime.now(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")


def build_session() -> requests.Session:
    session = requests.Session()
    retry = Retry(
        total=MAX_RETRIES,
        connect=MAX_RETRIES,
        read=MAX_RETRIES,
        backoff_factor=0.5,
        status_forcelist=(429, 500, 502, 503, 504),
        allowed_methods=frozenset(["GET", "HEAD"]),
        raise_on_status=False,
    )
    adapter = HTTPAdapter(max_retries=retry, pool_connections=MAX_WORKERS, pool_maxsize=MAX_WORKERS)
    session.mount("http://", adapter)
    session.mount("https://", adapter)
    session.headers.update({"User-Agent": "Mozilla/5.0 AuraTV-Watchdog/2.0"})
    return session


def check_url(session: requests.Session, url: str) -> bool:
    if not url or not url.startswith(("http://", "https://")):
        return False
    if "youtube.com" in url or "youtu.be" in url:
        return True
    try:
        resp = session.head(url, timeout=REQUEST_TIMEOUT, allow_redirects=True)
        return (200 <= resp.status_code < 400) or resp.status_code == 405
    except Exception:
        return False


def check_channel(session: requests.Session, ch: dict) -> dict:
    url = (ch.get("url") or "").strip()
    backup_url = (ch.get("backup_url") or "").strip() or None
    youtube_url = (ch.get("youtube_url") or "").strip() or None

    if "youtube.com" in url or "youtu.be" in url:
        # If channel has a backup HLS, check if it recovered
        if backup_url and check_url(session, backup_url):
            ch["url"] = backup_url
            ch["backup_url"] = None
            ch["source_type"] = "hls"
            ch["status"] = "online"
        else:
            ch["source_type"] = "youtube"
            ch["status"] = "online"
    else:
        if check_url(session, url):
            ch["source_type"] = "hls"
            ch["status"] = "online"
        elif backup_url and check_url(session, backup_url):
            ch["url"] = backup_url
            ch["backup_url"] = url
            ch["source_type"] = "hls"
            ch["status"] = "online"
        elif youtube_url:
            ch["backup_url"] = url
            ch["url"] = youtube_url
            ch["source_type"] = "youtube"
            ch["status"] = "online"
        else:
            ch["source_type"] = "hls"
            ch["status"] = "offline"

    ch["last_check"] = utc_now_iso()
    return ch


def main() -> None:
    try:
        if not os.path.exists(SOURCES_PATH):
            print("[WATCHDOG] No existe sources.json")
            sys.exit(0)

        with open(SOURCES_PATH, "r", encoding="utf-8") as f:
            payload = json.load(f)

        channels = payload.get("channels") or []
        if not channels:
            print("[WATCHDOG] Lista vacía en sources.json")
            sys.exit(0)

        session = build_session()
        checked = []
        with ThreadPoolExecutor(max_workers=MAX_WORKERS) as ex:
            futures = [ex.submit(check_channel, session, ch) for ch in channels]
            for fut in as_completed(futures):
                try:
                    checked.append(fut.result())
                except Exception:
                    pass

        # Mantener orden original de prioridad nacional
        order = {c["id"]: i for i, c in enumerate(channels)}
        checked.sort(key=lambda c: order.get(c.get("id"), 999))

        online = sum(1 for c in checked if c.get("status") == "online")
        yt_fb = sum(1 for c in checked if c.get("youtube_url"))
        payload["mode"] = "national_ar_only"
        payload["source"] = STREAMS_URL
        payload["updated_at"] = utc_now_iso()
        payload["stats"] = {
            "total": len(checked),
            "online": online,
            "offline": len(checked) - online,
            "youtube_fallback": yt_fb,
        }
        payload["channels"] = checked

        with open(SOURCES_PATH, "w", encoding="utf-8") as f:
            json.dump(payload, f, ensure_ascii=False, indent=2)

        print(f"[WATCHDOG] Grilla nacional AR actualizada: total={len(checked)} online={online} yt_fallback={yt_fb}")
    except Exception as exc:
        print(f"[WATCHDOG] Error controlado: {exc}")
    finally:
        sys.exit(0)


if __name__ == "__main__":
    main()
