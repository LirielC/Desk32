# Desk32

[![Android Studio](https://img.shields.io/badge/Android%20Studio-3DDC84?style=for-the-badge&logo=androidstudio&logoColor=white)](https://developer.android.com/studio)
[![Java](https://img.shields.io/badge/Java-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Python](https://img.shields.io/badge/Python-3776AB?style=for-the-badge&logo=python&logoColor=white)](https://www.python.org/)
[![C++](https://img.shields.io/badge/C%2B%2B-00599C?style=for-the-badge&logo=cplusplus&logoColor=white)](https://isocpp.org/)
[![Arduino](https://img.shields.io/badge/Arduino-00878F?style=for-the-badge&logo=arduino&logoColor=white)](https://www.arduino.cc/)
[![ESP32](https://img.shields.io/badge/ESP32-E7352C?style=for-the-badge&logo=espressif&logoColor=white)](https://www.espressif.com/en/products/socs/esp32)

Desk32 is an IoT monitoring project that displays notebook metrics on an Android app through an ESP32 gateway.

The notebook runs a Python collector that reads system metrics with `psutil` and sends them to the ESP32 over HTTP. The ESP32 stores the latest payload in memory and exposes it as JSON. The Android app polls the ESP32 every few seconds and renders the current values in a Material Design interface.

## App Preview

[![Desk32 Android app preview](https://i.imgur.com/9CXWqqR.png)](https://imgur.com/9CXWqqR)

## Architecture

```text
Notebook
Python + psutil
    |
    | HTTP POST /update
    v
ESP32
HTTP server
    |
    | HTTP GET /
    v
Android app
Java + Material Components
```

## Project Structure

```text
.
├── app/                  # Android app
├── collector/            # Python notebook collector
│   ├── collector.py
│   └── requirements.txt
├── esp32/
│   └── desk32_esp32/     # ESP32 firmware
│       ├── desk32_esp32.ino
│       └── secrets.example.h
├── README.md
└── .gitignore
```

## Features

- CPU usage monitoring
- RAM usage monitoring
- Battery percentage monitoring
- Temperature monitoring when available
- ESP32 HTTP API
- Android app with 3-second polling
- Offline and connected status indicator
- Animated metric values and progress bars
- Configurable ESP32 IP inside the Android app

## Requirements

### Notebook

- Python 3.8 or newer
- `psutil`
- `requests`

### ESP32

- ESP32 board
- Arduino IDE or compatible environment
- Arduino libraries:
  - `ESPAsyncWebServer`
  - `AsyncTCP`
  - `ArduinoJson`

### Android

- Android Studio
- Android SDK 34
- Minimum Android version: API 23
- Material Components `1.11.0`

## ESP32 Setup

The ESP32 firmware is located at:

```text
esp32/desk32_esp32/desk32_esp32.ino
```

Do not commit your Wi-Fi credentials to GitHub. The project includes a template file:

```text
esp32/desk32_esp32/secrets.example.h
```

Create your local credentials file:

```bash
cp esp32/desk32_esp32/secrets.example.h esp32/desk32_esp32/secrets.h
```

Edit `secrets.h`:

```cpp
#define WIFI_SSID "your-wifi-name"
#define WIFI_PASS "your-wifi-password"
```

Upload the firmware to the ESP32. After booting, open the Serial Monitor at `115200` baud and copy the printed IP address.

The ESP32 exposes two endpoints:

| Method | Route | Description |
|---|---|---|
| `GET` | `/` | Returns the latest metrics as JSON |
| `POST` | `/update` | Receives a JSON payload from the Python collector |

Example JSON payload:

```json
{
  "cpu": 45.2,
  "ram": 63.1,
  "temp": 58.0,
  "battery": 82
}
```

## Python Collector Setup

The collector is located at:

```text
collector/collector.py
```

Install the dependencies:

```bash
cd collector
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
```

Run the collector by passing the ESP32 IP:

```bash
python3 collector.py 192.168.1.100
```

You can also use an environment variable:

```bash
ESP32_IP=192.168.1.100 python3 collector.py
```

The collector sends metrics to:

```text
http://<ESP32_IP>/update
```

By default, it sends a new payload every 2 seconds.

## Android App Setup

Open the project root in Android Studio:

```text
Desk32/
```

Build and run the app on an Android device connected to the same Wi-Fi network as the ESP32.

Inside the app:

1. Enter the ESP32 IP address.
2. Tap the connect button.
3. The app will poll the ESP32 and update the metric cards.

You can also build the debug APK from the terminal:

```bash
./gradlew :app:assembleDebug
```

## API Contract

### POST `/update`

Request body:

```json
{
  "cpu": 45.2,
  "ram": 63.1,
  "temp": 58.0,
  "battery": 82
}
```

Response:

```json
{
  "status": "ok"
}
```

### GET `/`

Response:

```json
{
  "cpu": 45.2,
  "ram": 63.1,
  "temp": 58.0,
  "battery": 82
}
```

## Security

Wi-Fi credentials are stored locally in `secrets.h`, which is ignored by Git. Use `secrets.example.h` as the template for your own network configuration.
The ESP32 API is intended for local network use.
