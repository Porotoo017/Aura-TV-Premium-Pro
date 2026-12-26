import requests
import json
import logging

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("AuraWatchdog")

SOURCES_FILE = "app/src/main/assets/sources.json"

def check_stream(url):
    try:
        # Usar un User-Agent real para evitar bloqueos
        headers = {'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36'}
        response = requests.head(url, timeout=10, allow_redirects=True, headers=headers)
        return response.status_code == 200
    except Exception:
        return False

def run_watchdog():
    try:
        with open(SOURCES_FILE, 'r') as f:
            data = json.load(f)
    except Exception as e:
        logger.error(f"Error leyendo fuentes: {e}")
        return

    updated = False
    # Procesar canales
    if 'live_channels' in data:
        for channel in data['live_channels']:
            if 'url' in channel:
                if not check_stream(channel['url']):
                    logger.warning(f"Canal caído: {channel['name']} - Marcando como inactivo")
                    channel['active'] = False
                    updated = True
                else:
                    channel['active'] = True

    if updated:
        with open(SOURCES_FILE, 'w') as f:
            json.dump(data, f, indent=4)
        logger.info("Watchdog: Fuentes actualizadas y guardadas.")
    else:
        logger.info("Watchdog: Todos los canales activos.")

if __name__ == "__main__":
    run_watchdog()
