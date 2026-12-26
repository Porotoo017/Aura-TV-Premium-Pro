import requests
import json
import time

def check_stream(url):
    try:
        return requests.head(url, timeout=5).status_code == 200
    except:
        return False

def update_sources():
    with open('sources.json', 'r') as f:
        data = json.load(f)
    
    for channel in data['channels']:
        if not check_stream(channel['url']):
            channel['status'] = 'down'
            # Trigger alert or failover logic
    
    with open('sources.json', 'w') as f:
        json.dump(data, f, indent=4)

if __name__ == '__main__':
    update_sources()