package com.example.desk32;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ApiService {
    public interface MetricsCallback {
        void onSuccess(MetricsData metricsData);

        void onFailure(Exception exception);
    }

    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    public void fetchMetrics(String esp32Ip, MetricsCallback callback) {
        executorService.execute(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL("http://" + esp32Ip + "/");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(3000);
                connection.setReadTimeout(3000);
                connection.setRequestProperty("Accept", "application/json");

                int responseCode = connection.getResponseCode();
                if (responseCode < 200 || responseCode >= 300) {
                    throw new IllegalStateException("HTTP " + responseCode);
                }

                String body = readStream(connection.getInputStream());
                JSONObject jsonObject = new JSONObject(body);

                MetricsData metricsData = new MetricsData();
                metricsData.cpu = (float) jsonObject.optDouble("cpu", 0);
                metricsData.ram = (float) jsonObject.optDouble("ram", 0);
                metricsData.temp = (float) jsonObject.optDouble("temp", 0);
                metricsData.battery = (float) jsonObject.optDouble("battery", 0);

                callback.onSuccess(metricsData);
            } catch (Exception exception) {
                callback.onFailure(exception);
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    public void shutdown() {
        executorService.shutdownNow();
    }

    private String readStream(InputStream inputStream) throws Exception {
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
        }
        return builder.toString();
    }
}
