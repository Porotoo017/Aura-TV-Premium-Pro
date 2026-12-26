import requests
import json
import logging
import sys

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("AuraWatchdog")

# Ruta corregida respecto a la raíz del repo (el script se ejecuta en la raiz)
SOURCES_FILE = "app/src/main/assets/sources.json"

def check_stream(url):
    try:
        headers = {'User-Agent': 'Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36'}
        response = requests.get(url, timeout=10, allow_redirects=True, headers=headers)
        return response.status_code == 200
    except Exception as e:
        logger.warning(f"Error accediendo a {url}: {e}")
        return False

def run_watchdog():
    try:
        with open(SOURCES_FILE, 'r') as f:
            data = json.load(f)
    except FileNotFoundError:
        logger.error(f"Archivo de fuentes no encontrado en {SOURCES_FILE}")
        sys.exit(0) # Salir con 0 para no romper el pipeline
    except Exception as e:
        logger.error(f"Error leyendo fuentes: {e}")
        sys.exit(0)

    updated = False
    if 'live_channels' in data:
        for channel in data['live_channels']:
            if 'url' in channel:
                is_active = check_stream(channel['url'])
                if channel.get('active') != is_active:
                    channel['active'] = is_active
                    updated = True
                    logger.info(f"Estado de {channel.get('name')} cambiado a: {is_active}")

    if updated:
        with open(SOURCES_FILE, 'w') as f:
            json.dump(data, f, indent=4)
        logger.info("Watchdog: Fuentes actualizadas.")
    
    sys.exit(0) # Éxito siempre

if __name__ == "__main__":
    run_watchdog()
