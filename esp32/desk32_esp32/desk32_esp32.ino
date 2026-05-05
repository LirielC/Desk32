#include <Arduino.h>
#include <ArduinoJson.h>
#include <AsyncTCP.h>
#include <ESPAsyncWebServer.h>
#include <WiFi.h>

// Copie secrets.example.h para secrets.h e preencha com os dados da sua rede.
#include "secrets.h"

struct Metrics {
  float cpu = 0;
  float ram = 0;
  float temp = 0;
  float battery = 0;
};

Metrics lastMetrics;
AsyncWebServer server(80);

void addCorsHeaders(AsyncWebServerResponse *response) {
  response->addHeader("Access-Control-Allow-Origin", "*");
  response->addHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
  response->addHeader("Access-Control-Allow-Headers", "Content-Type");
}

String metricsToJson() {
  StaticJsonDocument<160> document;
  document["cpu"] = lastMetrics.cpu;
  document["ram"] = lastMetrics.ram;
  document["temp"] = lastMetrics.temp;
  document["battery"] = lastMetrics.battery;

  String output;
  serializeJson(document, output);
  return output;
}

void sendJson(AsyncWebServerRequest *request, int statusCode, const String &body) {
  AsyncWebServerResponse *response = request->beginResponse(statusCode, "application/json", body);
  addCorsHeaders(response);
  request->send(response);
}

void connectWifi() {
  WiFi.mode(WIFI_STA);
  WiFi.begin(WIFI_SSID, WIFI_PASS);

  Serial.print("Conectando ao Wi-Fi");
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }

  Serial.println();
  Serial.print("IP do ESP32: ");
  Serial.println(WiFi.localIP());
}

void setupRoutes() {
  server.on("/", HTTP_GET, [](AsyncWebServerRequest *request) {
    sendJson(request, 200, metricsToJson());
  });

  server.on("/update", HTTP_OPTIONS, [](AsyncWebServerRequest *request) {
    AsyncWebServerResponse *response = request->beginResponse(204);
    addCorsHeaders(response);
    request->send(response);
  });

  server.on(
      "/update",
      HTTP_POST,
      [](AsyncWebServerRequest *request) {},
      NULL,
      [](AsyncWebServerRequest *request, uint8_t *data, size_t len, size_t index, size_t total) {
        static String body;
        if (index == 0) {
          body = "";
        }

        for (size_t i = 0; i < len; i++) {
          body += static_cast<char>(data[i]);
        }

        if (index + len != total) {
          return;
        }

        StaticJsonDocument<160> document;
        DeserializationError error = deserializeJson(document, body);
        if (error) {
          sendJson(request, 400, "{\"status\":\"invalid_json\"}");
          return;
        }

        lastMetrics.cpu = document["cpu"] | 0;
        lastMetrics.ram = document["ram"] | 0;
        lastMetrics.temp = document["temp"] | 0;
        lastMetrics.battery = document["battery"] | 0;

        sendJson(request, 200, "{\"status\":\"ok\"}");
      });

  server.begin();
}

void setup() {
  Serial.begin(115200);
  connectWifi();
  setupRoutes();
}

void loop() {
}
