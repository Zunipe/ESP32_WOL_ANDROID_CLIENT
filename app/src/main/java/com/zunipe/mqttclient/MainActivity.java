package com.zunipe.mqttclient;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zunipe.mqttclient.databinding.ActivityMainBinding;

import java.nio.charset.StandardCharsets;

public class MainActivity extends AppCompatActivity {
    public static final String TAG = MainActivity.class.getSimpleName();

    private static final Gson gson = new Gson();
    ActivityMainBinding binding;
    private Handler handler;
    private MqttClientWrapper mqttClientWrapper;
    private String mac = "FF:FF:FF:FF:FF:FF";
    private final Object refreshTimeout = new Object();
    private final Object bootTimeout = new Object();
    private final Object lightTimeout = new Object();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());

        EdgeToEdge.enable(this);
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        init();

        handler = new Handler(Looper.getMainLooper());
        mqttClientWrapper = MqttClientWrapper.getInstance();

        mqttClientWrapper.connect(mqtt3ConnAck -> {
            mqttClientWrapper.subscribeToTopic("home/message/+", publish -> {
                String topic = publish.getTopic().toString();
                String message = new String(publish.getPayloadAsBytes(), StandardCharsets.UTF_8);
                Log.d(TAG, "subscribeToTopic callback: topic = " + topic + " message = " + message);
                handler.post(() -> {
                    JsonObject jsonObject = JsonParser.parseString(message).getAsJsonObject();
                    switch (topic) {
                        case "home/message/status":
                            mac = jsonObject.get("target_mac").getAsString();
                            binding.tvWifi.setText(getString(R.string.wifi_signal, jsonObject.get("wifi_signal").getAsInt()));
                            binding.tvMac.setText(getString(R.string.target_mac, mac));
                            binding.btnLight.setChecked(jsonObject.get("light").getAsBoolean());
                            handler.removeCallbacksAndMessages(refreshTimeout);
                            binding.btnRefresh.setEnabled(true);
                            break;
                        case "home/message/boot":
                            Toast.makeText(this, "远程已接收到开机指令", Toast.LENGTH_SHORT).show();
                            handler.removeCallbacksAndMessages(bootTimeout);
                            binding.btnBoot.setEnabled(true);
                            break;
                        case "home/message/setmac":
                            boolean result = jsonObject.get("result").getAsBoolean();
                            if (result) {
                                Toast.makeText(this, "目标MAC已设置成功", Toast.LENGTH_SHORT).show();
                                mqttClientWrapper.publishMessage("home/action/status", "");
                            } else {
                                Toast.makeText(this, "无效的MAC地址", Toast.LENGTH_SHORT).show();
                            }
                            break;
                        case "home/message/light":
                            Toast.makeText(this, "灯光设置成功", Toast.LENGTH_SHORT).show();
                            handler.removeCallbacksAndMessages(lightTimeout);
                            binding.btnLight.setEnabled(true);
                            break;
                    }
                });
            });
            mqttClientWrapper.publishMessage("home/action/status", "");
        });
        binding.btnBoot.setOnClickListener(v -> {
            binding.btnBoot.setEnabled(false);
            handler.postDelayed(() -> {
                binding.btnBoot.setEnabled(true);
                Toast.makeText(this, "开机超时", Toast.LENGTH_SHORT).show();
            }, bootTimeout, 5000);
            mqttClientWrapper.publishMessage("home/action/boot", "");

        });
        binding.btnRefresh.setOnClickListener(v -> {
            init();
            binding.btnRefresh.setEnabled(false);
            handler.postDelayed(() -> {
                binding.btnRefresh.setEnabled(true);
                Toast.makeText(this, "刷新超时", Toast.LENGTH_SHORT).show();
            }, refreshTimeout, 5000);
            mqttClientWrapper.publishMessage("home/action/status", "");
        });
        binding.btnMac.setOnClickListener(v -> {
            EditText editText = new EditText(this);
            editText.setText(mac);
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle(R.string.dialog_edit_mac_title)
                    .setView(editText)
                    .setPositiveButton(R.string.btn_ok, (dialogInterface, i) -> {
                        String mac = editText.getText().toString();
                        mqttClientWrapper.publishMessage("home/action/setmac", mac);
                    })
                    .setNegativeButton(R.string.btn_cancel, null)
                    .create();
            dialog.show();
        });
        binding.btnLight.setOnCheckedChangeListener((compoundButton, b) -> {
            if (compoundButton.isPressed()) {
                binding.btnLight.setEnabled(false);
                handler.postDelayed(() -> {
                    binding.btnLight.setEnabled(true);
                    Toast.makeText(this, "设置灯光超时", Toast.LENGTH_SHORT).show();
                }, lightTimeout, 5000);
                mqttClientWrapper.publishMessage("home/action/light", b ? "on" : "off");
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        mqttClientWrapper.disconnect();
    }

    private void init() {
        binding.tvWifi.setText(getString(R.string.wifi_signal, -99));
        binding.tvMac.setText(getString(R.string.target_mac, "FF:FF:FF:FF:FF:FF"));
    }
}