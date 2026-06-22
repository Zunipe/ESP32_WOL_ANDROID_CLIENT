package com.zunipe.mqttclient;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.LinearLayout;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.JsonSyntaxException;
import com.zunipe.mqttclient.databinding.ActivityMainBinding;
import com.zunipe.mqttclient.model.DeviceStatus;
import com.zunipe.mqttclient.util.DeviceStatusParser;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = MainActivity.class.getSimpleName();

    private ActivityMainBinding binding;
    private Handler mainHandler;
    private MqttClientWrapper mqttClient;
    private DeviceStatus deviceStatus = new DeviceStatus();

    private final Object refreshTimeout = new Object();
    private final Object bootTimeout = new Object();
    private final Object lightTimeout = new Object();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        EdgeToEdge.enable(this);
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        mainHandler = new Handler(Looper.getMainLooper());
        mqttClient = MqttClientWrapper.getInstance();
        setupMqtt();
        setupActions();
        resetStatusUi();
    }

    @Override
    protected void onStart() {
        super.onStart();
        updateConnectionUi(false);
        mqttClient.connect();
    }

    @Override
    protected void onStop() {
        super.onStop();
        mqttClient.disconnect();
        mainHandler.removeCallbacksAndMessages(null);
    }

    private void setupMqtt() {
        mqttClient.setConnectionListener(new MqttClientWrapper.ConnectionListener() {
            @Override
            public void onConnected() {
                mainHandler.post(() -> {
                    updateConnectionUi(true);
                    requestStatus();
                });
            }

            @Override
            public void onConnectionFailed(Throwable error) {
                mainHandler.post(() -> {
                    updateConnectionUi(false);
                    showSnackbar(getString(R.string.error_mqtt_connect));
                });
            }
        });

        mqttClient.setMessageListener(this::handleMqttMessage);
    }

    private void setupActions() {
        binding.btnBoot.setOnClickListener(v -> sendBootCommand());
        binding.btnRefresh.setOnClickListener(v -> requestStatusWithTimeout());
        binding.btnMac.setOnClickListener(v -> showMacDialog());
        binding.switchLight.setOnCheckedChangeListener((buttonView, checked) -> {
            if (buttonView.isPressed()) {
                sendLightCommand(checked);
            }
        });
    }

    private void handleMqttMessage(String topic, String payload) {
        Log.d(TAG, "收到消息 topic=" + topic + " payload=" + payload);
        mainHandler.post(() -> {
            try {
                switch (topic) {
                    case MqttConfig.TOPIC_MESSAGE_STATUS:
                        onStatusReceived(DeviceStatusParser.parse(payload));
                        break;
                    case MqttConfig.TOPIC_MESSAGE_BOOT:
                        onBootAcknowledged();
                        break;
                    case MqttConfig.TOPIC_MESSAGE_SET_MAC:
                        onSetMacResult(DeviceStatusParser.parseSetMacResult(payload), payload);
                        break;
                    case MqttConfig.TOPIC_MESSAGE_LIGHT:
                        onLightAcknowledged();
                        break;
                    default:
                        break;
                }
            } catch (JsonSyntaxException | IllegalStateException exception) {
                Log.e(TAG, "解析消息失败", exception);
                showSnackbar(getString(R.string.error_parse_message));
            }
        });
    }

    private void onStatusReceived(DeviceStatus status) {
        deviceStatus = status;
        mainHandler.removeCallbacksAndMessages(refreshTimeout);
        binding.btnRefresh.setEnabled(true);
        binding.progressRefresh.setVisibility(View.GONE);
        updateStatusUi(status);
    }

    private void onBootAcknowledged() {
        mainHandler.removeCallbacksAndMessages(bootTimeout);
        binding.btnBoot.setEnabled(true);
        binding.progressBoot.setVisibility(View.GONE);
        showSnackbar(getString(R.string.msg_boot_sent));
    }

    private void onSetMacResult(boolean success, String payload) {
        if (success) {
            showSnackbar(getString(R.string.msg_mac_saved));
            requestStatus();
            return;
        }

        showSnackbar(getString(R.string.error_invalid_mac));
        try {
            DeviceStatus status = DeviceStatusParser.parse(payload);
            if (status.getTargetMac() != null) {
                deviceStatus.setTargetMac(status.getTargetMac());
                binding.tvMac.setText(status.getTargetMac());
            }
        } catch (JsonSyntaxException ignored) {
            // Keep current UI state.
        }
    }

    private void onLightAcknowledged() {
        mainHandler.removeCallbacksAndMessages(lightTimeout);
        binding.switchLight.setEnabled(true);
        binding.progressLight.setVisibility(View.GONE);
        showSnackbar(getString(R.string.msg_light_saved));
        requestStatus();
    }

    private void sendBootCommand() {
        binding.btnBoot.setEnabled(false);
        binding.progressBoot.setVisibility(View.VISIBLE);
        mainHandler.postDelayed(this::onBootTimeout, bootTimeout, MqttConfig.REQUEST_TIMEOUT_MS);
        mqttClient.publishMessage(MqttConfig.TOPIC_ACTION_BOOT, "");
    }

    private void requestStatusWithTimeout() {
        resetStatusUi();
        binding.btnRefresh.setEnabled(false);
        binding.progressRefresh.setVisibility(View.VISIBLE);
        mainHandler.postDelayed(this::onRefreshTimeout, refreshTimeout, MqttConfig.REQUEST_TIMEOUT_MS);
        mqttClient.publishMessage(MqttConfig.TOPIC_ACTION_STATUS, "");
    }

    private void requestStatus() {
        mqttClient.publishMessage(MqttConfig.TOPIC_ACTION_STATUS, "");
    }

    private void sendLightCommand(boolean enabled) {
        binding.switchLight.setEnabled(false);
        binding.progressLight.setVisibility(View.VISIBLE);
        mainHandler.postDelayed(this::onLightTimeout, lightTimeout, MqttConfig.REQUEST_TIMEOUT_MS);
        mqttClient.publishMessage(MqttConfig.TOPIC_ACTION_LIGHT, enabled ? "on" : "off");
    }

    private void showMacDialog() {
        TextInputLayout inputLayout = new TextInputLayout(this);
        inputLayout.setHint(getString(R.string.hint_mac_address));
        inputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        int padding = getResources().getDimensionPixelSize(R.dimen.dialog_padding);
        inputLayout.setPadding(padding, padding / 2, padding, 0);

        TextInputEditText editText = new TextInputEditText(inputLayout.getContext());
        editText.setInputType(InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        editText.setFilters(new InputFilter[]{new InputFilter.AllCaps()});
        editText.setText(deviceStatus.getTargetMac());
        inputLayout.addView(editText);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.addView(inputLayout);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_edit_mac_title)
                .setView(container)
                .setPositiveButton(R.string.btn_ok, (dialog, which) -> {
                    String mac = editText.getText() == null ? "" : editText.getText().toString().trim();
                    mqttClient.publishMessage(MqttConfig.TOPIC_ACTION_SET_MAC, mac);
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void resetStatusUi() {
        binding.tvWifiValue.setText(getString(R.string.placeholder_dash));
        binding.tvWifiDesc.setText(getString(R.string.wifi_unknown));
        binding.tvMac.setText(DeviceStatus.UNKNOWN_MAC);
        binding.tvDeviceTime.setText(getString(R.string.placeholder_dash));
        binding.chipTimeSync.setText(getString(R.string.time_not_synced));
        binding.chipTimeSync.setChipBackgroundColorResource(R.color.chip_warning_bg);
        binding.tvLightActual.setText(getString(R.string.light_actual_unknown));
        binding.switchLight.setChecked(false);
        updateSignalIndicator(DeviceStatus.UNKNOWN_WIFI);
    }

    private void updateStatusUi(DeviceStatus status) {
        binding.tvMac.setText(status.getTargetMac());
        binding.tvWifiValue.setText(getString(R.string.wifi_signal_dbm, status.getWifiSignal()));
        binding.tvWifiDesc.setText(describeWifiSignal(status.getWifiSignal()));
        updateSignalIndicator(status.getWifiSignal());

        binding.switchLight.setChecked(status.isLightSetting());
        binding.tvLightActual.setText(getLightActualText(status));

        if (status.isTimeSynced()) {
            binding.tvDeviceTime.setText(status.getLocalTime());
            binding.chipTimeSync.setText(getString(R.string.time_synced));
            binding.chipTimeSync.setChipBackgroundColorResource(R.color.chip_success_bg);
        } else {
            binding.tvDeviceTime.setText(getString(R.string.placeholder_dash));
            binding.chipTimeSync.setText(getString(R.string.time_not_synced));
            binding.chipTimeSync.setChipBackgroundColorResource(R.color.chip_warning_bg);
        }
    }

    private void updateConnectionUi(boolean connected) {
        binding.chipConnection.setText(connected
                ? getString(R.string.connection_connected)
                : getString(R.string.connection_disconnected));
        binding.chipConnection.setChipBackgroundColorResource(
                connected ? R.color.chip_success_bg : R.color.chip_error_bg);
        binding.tvServerInfo.setText(getString(
                R.string.server_info,
                MqttConfig.SERVER_HOST,
                MqttConfig.SERVER_PORT));
        binding.btnBoot.setEnabled(connected);
        binding.btnRefresh.setEnabled(connected);
        binding.btnMac.setEnabled(connected);
        binding.switchLight.setEnabled(connected);
    }

    private void updateSignalIndicator(int signal) {
        int colorRes;
        if (signal >= -50) {
            colorRes = R.color.signal_excellent;
        } else if (signal >= -70) {
            colorRes = R.color.signal_good;
        } else if (signal >= -85) {
            colorRes = R.color.signal_fair;
        } else {
            colorRes = R.color.signal_poor;
        }

        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(ContextCompat.getColor(this, colorRes));
        binding.viewSignalDot.setBackground(drawable);
    }

    private String describeWifiSignal(int signal) {
        if (signal >= -50) {
            return getString(R.string.wifi_excellent);
        }
        if (signal >= -70) {
            return getString(R.string.wifi_good);
        }
        if (signal >= -85) {
            return getString(R.string.wifi_fair);
        }
        return getString(R.string.wifi_poor);
    }

    private String getLightActualText(DeviceStatus status) {
        if (!status.isLightSetting()) {
            return getString(R.string.light_actual_off);
        }
        if (status.isLightOn()) {
            return getString(R.string.light_actual_on);
        }
        return getString(R.string.light_actual_scheduled_off);
    }

    private void onRefreshTimeout() {
        binding.btnRefresh.setEnabled(true);
        binding.progressRefresh.setVisibility(View.GONE);
        showSnackbar(getString(R.string.error_refresh_timeout));
    }

    private void onBootTimeout() {
        binding.btnBoot.setEnabled(true);
        binding.progressBoot.setVisibility(View.GONE);
        showSnackbar(getString(R.string.error_boot_timeout));
    }

    private void onLightTimeout() {
        binding.switchLight.setEnabled(true);
        binding.progressLight.setVisibility(View.GONE);
        showSnackbar(getString(R.string.error_light_timeout));
    }

    private void showSnackbar(String message) {
        Snackbar.make(binding.main, message, Snackbar.LENGTH_SHORT).show();
    }
}
