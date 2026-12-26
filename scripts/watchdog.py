import requests
import json
import logging
import sys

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
    try:
        with open(SOURCES_FILE, 'r') as f:
            data = json.load(f)
    except Exception as e:
        logger.error(f"Error leyendo fuentes: {e}")
        return

    updated = False
    # Procesar canales (asumiendo estructura dict con listas de canales)
    for category_name, channels in data.items():
        if isinstance(channels, list):
            for channel in channels:
                if 'stream_url' in channel:
                    if not check_stream(channel['stream_url']):
                        logger.warning(f"Canal caído detectado: {channel['name']}")
                        # Aquí se implementaría la lógica de failover/mirror
                        updated = True

    if updated:
        with open(SOURCES_FILE, 'w') as f:
            json.dump(data, f, indent=4)
        logger.info("Watchdog: Verificación completada.")
    else:
        logger.info("Watchdog: Todos los canales activos.")

if __name__ == "__main__":
    run_watchdog()
