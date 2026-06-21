package com.zunipe.mqttclient;

import android.util.Log;

import com.hivemq.client.mqtt.MqttClient;
import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt3.Mqtt3AsyncClient;
import com.hivemq.client.mqtt.mqtt3.message.connect.connack.Mqtt3ConnAck;
import com.hivemq.client.mqtt.mqtt3.message.publish.Mqtt3Publish;

import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

public class MqttClientWrapper {
    public static final String TAG = MqttClientWrapper.class.getSimpleName();
    private static final String USERNAME = "esp32_wol";
    private static final String PASSWORD = "qq1742986756";

    private static MqttClientWrapper sInstance = null;
    private final Mqtt3AsyncClient mClient;
    private boolean mIsConnected = false;

    public MqttClientWrapper() {
        mClient = MqttClient.builder()
                .useMqttVersion3()
                .identifier("android_client_" + System.currentTimeMillis())
                .serverHost("8.134.118.221")
                .serverPort(1883)
                .buildAsync();
    }

    public static MqttClientWrapper getInstance() {
        if (sInstance == null) {
            sInstance = new MqttClientWrapper();
        }
        return sInstance;
    }

    public void connect(Consumer<Mqtt3ConnAck> consumer) {
        if (!mIsConnected) {
            mClient.connectWith()
                    .simpleAuth()
                    .username(USERNAME)
                    .password(PASSWORD.getBytes(StandardCharsets.UTF_8))
                    .applySimpleAuth()
                    .send()
                    .whenComplete((mqtt3ConnAck, throwable) -> {
                        if (throwable != null) {
                            Log.e(TAG, "MQTT 连接失败", throwable);
                        } else {
                            Log.d(TAG, "MQTT 连接成功!");
                            mIsConnected = true;
                            consumer.accept(mqtt3ConnAck);
                        }
                    });
        }
    }

    public void subscribeToTopic(String topic, Consumer<Mqtt3Publish> consumer) {
        mClient.subscribeWith()
                .topicFilter(topic)
                .qos(MqttQos.AT_LEAST_ONCE)
                .callback(consumer)
                .send()
                .whenComplete((subAck, throwable) -> {
                    if (throwable != null) {
                        Log.e(TAG, "订阅失败:", throwable);
                    } else {
                        Log.d(TAG, "订阅成功: " + topic);
                    }
                });
    }

    public void publishMessage(String topic, String payload) {
        mClient.publishWith()
                .topic(topic)
                .payload(payload.getBytes(StandardCharsets.UTF_8))
                .qos(com.hivemq.client.mqtt.datatypes.MqttQos.AT_LEAST_ONCE)
                .retain(false)
                .send()
                .whenComplete((publish, throwable) -> {
                    if (throwable != null) {
                        Log.e(TAG, "消息发布失败", throwable);
                    } else {
                        Log.d(TAG, "消息发布成功: " + topic);
                    }
                });
    }

    public void disconnect() {
        if (mIsConnected && mClient != null) {
            mClient.disconnect();
            mIsConnected = false;
        }
    }
}
