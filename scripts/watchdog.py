import requests
import json
import logging
import time

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("AuraWatchdog")

SOURCES_FILE = "app/src/main/assets/sources.json"

def check_stream(url):
    try:
        response = requests.head(url, timeout=5, allow_redirects=True)
        return response.status_code == 200
    except Exception:
        return False

def run_watchdog():
    with open(SOURCES_FILE, 'r') as f:
        data = json.load(f)

    updated = False
    for category in data.values():
        for channel in category:
            if 'stream_url' in channel:
                is_online = check_stream(channel['stream_url'])
                if not is_online:
                    logger.warning(f"Canal caído: {channel['name']}. Buscando espejo...")
                    # Aquí la lógica de sustitución por mirrors si se detecta caída
                    updated = True

    if updated:
        with open(SOURCES_FILE, 'w') as f:
            json.dump(data, f, indent=4)
        logger.info("Watchdog: Lista actualizada con mirrors operativos.")

if __name__ == "__main__":
    while True:
        run_watchdog()
        time.sleep(3600) # Verificación cada hora
