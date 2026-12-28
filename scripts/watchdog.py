#!/usr/bin/env python3
"""
Aura TV Premium Pro - Watchdog real de canales IPTV (Argentina).

- Descarga canales y streams reales desde iptv-org:
    https://iptv-org.github.io/api/channels.json
    https://iptv-org.github.io/api/streams.json
    https://iptv-org.github.io/api/logos.json
  Fallback:
    https://dearbulut.github.io/iptv/api/v1/by-country/ar.json
- Filtra country == "AR", excluye NSFW/cerrados y cualquier dominio inventado.
- Ejecuta peticiones HEAD con timeout=5s y hasta 2 reintentos usando requests.
- Actualiza "status" ("online" / "offline") y "last_check" (ISO-8601 UTC) en
  app/src/main/assets/sources.json.
- Siempre finaliza con sys.exit(0) para no romper el pipeline de CI.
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
    print("[WATCHDOG] ERROR: Falta la librería 'requests'. Ejecuta: pip install requests")
    sys.exit(0)

CHANNELS_URL = "https://iptv-org.github.io/api/channels.json"
STREAMS_URL = "https://iptv-org.github.io/api/streams.json"
LOGOS_URL = "https://iptv-org.github.io/api/logos.json"
FALLBACK_AR_URL = "https://dearbulut.github.io/iptv/api/v1/by-country/ar.json"
M3U_AR_URL = "https://iptv-org.github.io/iptv/countries/ar.m3u"

SOURCES_PATH = os.path.join("app", "src", "main", "assets", "sources.json")
REQUEST_TIMEOUT = 5
FETCH_TIMEOUT = 20
MAX_RETRIES = 2
MAX_WORKERS = 20

BAD_DOMAINS = (
    "telefe-live.com",
    "tn-live.com",
    "premium-cdn.com",
    "edge-hls.telefe.com",
    "live-hls.tn.com.ar",
    "live-hls.eltrecetv.com.ar",
    "stream.c5n.com",
    "lnmas.edge-hls.clarin.com",
    "live-hls.tycsports.com",
)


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
    session.headers.update({"User-Agent": "Mozilla/5.0 AuraTV-Watchdog/1.0"})
    return session


def is_clean_url(url: str) -> bool:
    if not url or not url.startswith(("http://", "https://")):
        return False
    lowered = url.lower()
    return not any(domain in lowered for domain in BAD_DOMAINS)


def stream_score(stream: dict) -> tuple:
    url = stream.get("url") or ""
    quality = str(stream.get("quality") or "")
    digits = quality.lower().replace("p", "")
    q_num = int(digits) if digits.isdigit() else 0
    return (1 if url.startswith("https://") else 0, q_num)


def fetch_ar_channels(session: requests.Session) -> list:
    try:
        channels_resp = session.get(CHANNELS_URL, timeout=FETCH_TIMEOUT)
        streams_resp = session.get(STREAMS_URL, timeout=FETCH_TIMEOUT)
        channels_resp.raise_for_status()
        streams_resp.raise_for_status()

        channels_raw = channels_resp.json()
        streams_raw = streams_resp.json()

        logo_map = {}
        try:
            logos_resp = session.get(LOGOS_URL, timeout=FETCH_TIMEOUT)
            if logos_resp.ok:
                for logo in logos_resp.json():
                    cid = logo.get("channel")
                    lurl = logo.get("url")
                    if cid and lurl and cid not in logo_map:
                        logo_map[cid] = lurl
        except Exception as logo_err:
            print(f"[WATCHDOG] Aviso logos.json no disponible: {logo_err}")

        stream_map = {}
        for s in streams_raw:
            cid = s.get("channel")
            surl = (s.get("url") or "").strip()
            if cid and is_clean_url(surl):
                stream_map.setdefault(cid, []).append(s)

        ar_channels = [
            c for c in channels_raw
            if c.get("country") == "AR" and not c.get("is_nsfw") and not c.get("closed")
        ]

        result = []
        for ch in sorted(ar_channels, key=lambda x: (x.get("name") or "").lower()):
            cid = ch.get("id")
            streams = stream_map.get(cid, [])
            if not streams:
                continue
            best = sorted(streams, key=stream_score, reverse=True)[0]
            cats = ch.get("categories") or []
            result.append({
                "id": cid,
                "name": ch.get("name") or cid,
                "country": "AR",
                "logoUrl": logo_map.get(cid),
                "url": best["url"].strip(),
                "category": cats[0] if cats else "general",
                "quality": best.get("quality") or "auto",
                "status": "unknown",
                "last_check": None,
            })
        if result:
            print(f"[WATCHDOG] iptv-org AR: {len(result)} canales cargados.")
            return result
    except Exception as exc:
        print(f"[WATCHDOG] Error descargando iptv-org: {exc}. Probando fallback...")

    # Fallback real: IPTV Nexus (dearbulut)
    try:
        fb_resp = session.get(FALLBACK_AR_URL, timeout=FETCH_TIMEOUT)
        fb_resp.raise_for_status()
        fb_data = fb_resp.json()
        result = []
        for ch in fb_data:
            if ch.get("is_nsfw") or ch.get("closed"):
                continue
            streams = [s for s in (ch.get("streams") or []) if is_clean_url((s.get("url") or "").strip())]
            if not streams:
                continue
            best = sorted(streams, key=stream_score, reverse=True)[0]
            cats = ch.get("categories") or []
            result.append({
                "id": ch.get("id"),
                "name": ch.get("name") or ch.get("id"),
                "country": "AR",
                "logoUrl": ch.get("logo"),
                "url": best["url"].strip(),
                "category": cats[0] if cats else "general",
                "quality": best.get("quality") or ch.get("best_quality") or "auto",
                "status": "unknown",
                "last_check": None,
            })
        print(f"[WATCHDOG] Fallback AR: {len(result)} canales cargados.")
        return result
    except Exception as fb_exc:
        print(f"[WATCHDOG] Error en fallback AR: {fb_exc}")
        return []


def check_channel(session: requests.Session, entry: dict) -> dict:
    url = entry.get("url", "")
    status = "offline"
    try:
        resp = session.head(url, timeout=REQUEST_TIMEOUT, allow_redirects=True)
        if 200 <= resp.status_code < 400 or resp.status_code == 405:
            status = "online"
        else:
            status = "offline"
    except requests.RequestException:
        status = "offline"
    except Exception:
        status = "offline"
    entry["status"] = status
    entry["last_check"] = utc_now_iso()
    return entry


def main() -> None:
    try:
        session = build_session()
        channels = fetch_ar_channels(session)
        if not channels:
            print("[WATCHDOG] No se obtuvieron canales nuevos; se conserva sources.json actual.")
            sys.exit(0)

        checked = []
        with ThreadPoolExecutor(max_workers=MAX_WORKERS) as executor:
            futures = [executor.submit(check_channel, session, ch) for ch in channels]
            for fut in as_completed(futures):
                try:
                    checked.append(fut.result())
                except Exception:
                    pass

        checked.sort(key=lambda x: (0 if x["status"] == "online" else 1, (x.get("name") or "").lower()))
        online_count = sum(1 for c in checked if c["status"] == "online")
        offline_count = len(checked) - online_count

        os.makedirs(os.path.dirname(SOURCES_PATH), exist_ok=True)
        payload = {
            "source": CHANNELS_URL,
            "streams_source": STREAMS_URL,
            "fallback_source": FALLBACK_AR_URL,
            "m3u_source": M3U_AR_URL,
            "country": "AR",
            "vod_source": "tmdb",
            "updated_at": utc_now_iso(),
            "stats": {
                "total": len(checked),
                "online": online_count,
                "offline": offline_count,
            },
            "channels": checked,
        }
        with open(SOURCES_PATH, "w", encoding="utf-8") as f:
            json.dump(payload, f, ensure_ascii=False, indent=2)

        print(f"[WATCHDOG] Actualizado {SOURCES_PATH}: total={len(checked)} online={online_count} offline={offline_count}")
    except Exception as fatal_exc:
        print(f"[WATCHDOG] Error inesperado controlado (no bloquea CI): {fatal_exc}")
    finally:
        sys.exit(0)


if __name__ == "__main__":
    main()
