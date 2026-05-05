package com.example.desk32;

import android.animation.ValueAnimator;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private static final String PREFS_NAME = "desk_pulse_prefs";
    private static final String KEY_ESP32_IP = "esp32_ip";
    private static final long POLLING_DELAY_MS = 3000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private ApiService apiService;
    private SharedPreferences sharedPreferences;

    private MaterialToolbar topAppBar;
    private Chip statusChip;
    private TextView lastUpdateText;
    private TextInputEditText ipEditText;
    private MetricCard cpuCard;
    private MetricCard ramCard;
    private MetricCard tempCard;
    private MetricCard batteryCard;
    private boolean isPolling;
    private Boolean lastConnectedState;
    private String currentIp = "";

    private final Runnable pollingRunnable = new Runnable() {
        @Override
        public void run() {
            fetchMetrics();
            if (isPolling) {
                handler.postDelayed(this, POLLING_DELAY_MS);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        apiService = new ApiService();
        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        bindViews();
        currentIp = sharedPreferences.getString(KEY_ESP32_IP, "");
        ipEditText.setText(currentIp);
        updateToolbarSubtitle();
        updateStatus(false);

        MaterialButton connectButton = findViewById(R.id.connectButton);
        connectButton.setOnClickListener(view -> saveIpAndReconnect());
    }

    @Override
    protected void onResume() {
        super.onResume();
        startPolling();
    }

    @Override
    protected void onPause() {
        stopPolling();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        apiService.shutdown();
        super.onDestroy();
    }

    private void bindViews() {
        topAppBar = findViewById(R.id.topAppBar);
        statusChip = findViewById(R.id.statusChip);
        lastUpdateText = findViewById(R.id.lastUpdateText);
        ipEditText = findViewById(R.id.ipEditText);
        cpuCard = new MetricCard(findViewById(R.id.cpuValue), findViewById(R.id.cpuProgress), "%");
        ramCard = new MetricCard(findViewById(R.id.ramValue), findViewById(R.id.ramProgress), "%");
        tempCard = new MetricCard(findViewById(R.id.tempValue), findViewById(R.id.tempProgress), "°C");
        batteryCard = new MetricCard(findViewById(R.id.batteryValue), findViewById(R.id.batteryProgress), "%");
    }

    private void saveIpAndReconnect() {
        String typedIp = String.valueOf(ipEditText.getText()).trim();
        currentIp = typedIp;
        sharedPreferences.edit().putString(KEY_ESP32_IP, typedIp).apply();
        updateToolbarSubtitle();
        stopPolling();
        startPolling();
    }

    private void startPolling() {
        if (isPolling) {
            return;
        }
        isPolling = true;
        handler.post(pollingRunnable);
    }

    private void stopPolling() {
        isPolling = false;
        handler.removeCallbacks(pollingRunnable);
    }

    private void fetchMetrics() {
        if (currentIp == null || currentIp.trim().isEmpty()) {
            updateStatus(false);
            lastUpdateText.setText("Informe o IP do ESP32");
            return;
        }

        apiService.fetchMetrics(currentIp, new ApiService.MetricsCallback() {
            @Override
            public void onSuccess(MetricsData metricsData) {
                runOnUiThread(() -> {
                    updateStatus(true);
                    lastUpdateText.setText("Atualizado agora");
                    updateMetricCards(metricsData);
                });
            }

            @Override
            public void onFailure(Exception exception) {
                runOnUiThread(() -> {
                    updateStatus(false);
                    lastUpdateText.setText("Sem resposta do ESP32");
                });
            }
        });
    }

    private void updateMetricCards(MetricsData metricsData) {
        cpuCard.update(metricsData.cpu);
        ramCard.update(metricsData.ram);
        tempCard.update(metricsData.temp);
        batteryCard.update(metricsData.battery);
    }

    private void updateToolbarSubtitle() {
        topAppBar.setTitle("Desk32");
        String subtitle = currentIp == null || currentIp.isEmpty() ? "IP não configurado" : currentIp;
        topAppBar.setSubtitle(subtitle);
    }

    private void updateStatus(boolean connected) {
        String label = connected ? "● Conectado" : "✕ Offline";
        int color = ContextCompat.getColor(this, connected ? R.color.accent_green : R.color.accent_red);

        if (lastConnectedState != null && lastConnectedState == connected) {
            statusChip.setText(label);
            statusChip.setTextColor(color);
            statusChip.setChipBackgroundColor(ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.surface_elevated)));
            statusChip.setChipStrokeColor(ColorStateList.valueOf(color));
            return;
        }
        lastConnectedState = connected;

        // O fade destaca a transicao de estado sem bloquear o ciclo de polling.
        statusChip.animate()
                .alpha(0f)
                .setDuration(120)
                .withEndAction(() -> {
                    statusChip.setText(label);
                    statusChip.setTextColor(color);
                    statusChip.setChipBackgroundColor(ColorStateList.valueOf(
                            ContextCompat.getColor(this, R.color.surface_elevated)));
                    statusChip.setChipStrokeColor(ColorStateList.valueOf(color));
                    statusChip.animate().alpha(1f).setDuration(160).start();
                })
                .start();
    }

    private int colorForValue(float value) {
        if (value < 60f) {
            return ContextCompat.getColor(this, R.color.accent_green);
        }
        if (value <= 85f) {
            return ContextCompat.getColor(this, R.color.accent_yellow);
        }
        return ContextCompat.getColor(this, R.color.accent_red);
    }

    private final class MetricCard {
        private final TextView valueText;
        private final LinearProgressIndicator progressIndicator;
        private final String unit;
        private float currentValue;

        private MetricCard(TextView valueText, LinearProgressIndicator progressIndicator, String unit) {
            this.valueText = valueText;
            this.progressIndicator = progressIndicator;
            this.unit = unit;
        }

        private void update(float newValue) {
            float boundedValue = Math.max(0f, Math.min(100f, newValue));
            int indicatorColor = colorForValue(boundedValue);
            progressIndicator.setIndicatorColor(indicatorColor);
            progressIndicator.setProgressCompat(Math.round(boundedValue), true);

            ValueAnimator animator = ValueAnimator.ofFloat(currentValue, newValue);
            animator.setDuration(450);
            animator.setInterpolator(new AccelerateDecelerateInterpolator());
            animator.addUpdateListener(animation -> {
                float animatedValue = (float) animation.getAnimatedValue();
                valueText.setText(formatValue(animatedValue));
            });
            animator.start();
            currentValue = newValue;
        }

        private String formatValue(float value) {
            if ("°C".equals(unit)) {
                return String.format(Locale.US, "%.0f%s", value, unit);
            }


            return String.format(Locale.US, "%.0f%s", value, unit);
        }
    }
}
