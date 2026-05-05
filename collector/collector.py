import time
import os
import sys
from pathlib import Path

import psutil
import requests


DEFAULT_ESP32_IP = "192.168.1.100"
INTERVAL_SECONDS = 2


def read_temperature():
    temperatures = psutil.sensors_temperatures(fahrenheit=False)
    for entries in temperatures.values():
        for entry in entries:
            label = (entry.label or "").lower()
            if entry.current is not None and (
                "package" in label or "core" in label or "tctl" in label or "cpu" in label
            ):
                return round(float(entry.current), 1)

    for entries in temperatures.values():
        if entries and entries[0].current is not None:
            return round(float(entries[0].current), 1)

    return 0.0


def read_battery():
    battery = psutil.sensors_battery()
    if battery:
        return round(float(battery.percent), 1)

    for name in ("BAT0", "BAT1"):
        path = Path(f"/sys/class/power_supply/{name}/capacity")
        if path.exists():
            return int(path.read_text(encoding="utf-8").strip())

    return 100


def collect_metrics():
    return {
        "cpu": float(psutil.cpu_percent(interval=1)),
        "ram": float(psutil.virtual_memory().percent),
        "temp": read_temperature(),
        "battery": read_battery(),
    }


def resolve_esp32_url():
    if len(sys.argv) > 1:
        esp32_ip = sys.argv[1]
    else:
        esp32_ip = os.getenv("ESP32_IP", DEFAULT_ESP32_IP)

    if esp32_ip.startswith("http://") or esp32_ip.startswith("https://"):
        return esp32_ip.rstrip("/") + "/update"

    return f"http://{esp32_ip}/update"


def main():
    update_url = resolve_esp32_url()
    print(f"Enviando metricas para {update_url}")
    while True:
        payload = collect_metrics()
        try:
            response = requests.post(
                update_url,
                json=payload,
                timeout=3,
                proxies={"http": None, "https": None},
            )
            response.raise_for_status()
            print(f"OK: {payload}")
        except requests.exceptions.ConnectionError:
            print("Aviso: nao foi possivel conectar ao ESP32. Tentando novamente...")
        except requests.exceptions.RequestException as exception:
            print(f"Aviso: falha ao enviar metricas: {exception}")

        time.sleep(INTERVAL_SECONDS)


if __name__ == "__main__":
    main()
