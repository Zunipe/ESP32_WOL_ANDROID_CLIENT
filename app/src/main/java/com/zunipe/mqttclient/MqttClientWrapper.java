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

    public interface ConnectionListener {
        void onConnected();

        void onConnectionFailed(Throwable error);
    }

    public interface MessageListener {
        void onMessage(String topic, String payload);
    }

    public static final String TAG = MqttClientWrapper.class.getSimpleName();

    private static MqttClientWrapper sInstance;

    private final Mqtt3AsyncClient client;
    private boolean connected;
    private boolean subscribed;
    private ConnectionListener connectionListener;
    private MessageListener messageListener;

    private MqttClientWrapper() {
        client = MqttClient.builder()
                .useMqttVersion3()
                .identifier("android_client_" + System.currentTimeMillis())
                .serverHost(MqttConfig.SERVER_HOST)
                .serverPort(MqttConfig.SERVER_PORT)
                .buildAsync();
    }

    public static synchronized MqttClientWrapper getInstance() {
        if (sInstance == null) {
            sInstance = new MqttClientWrapper();
        }
        return sInstance;
    }

    public boolean isConnected() {
        return connected;
    }

    public void setConnectionListener(ConnectionListener listener) {
        this.connectionListener = listener;
    }

    public void setMessageListener(MessageListener listener) {
        this.messageListener = listener;
    }

    public void connect() {
        if (connected) {
            notifyConnected();
            return;
        }

        client.connectWith()
                .simpleAuth()
                .username(MqttConfig.USERNAME)
                .password(MqttConfig.PASSWORD.getBytes(StandardCharsets.UTF_8))
                .applySimpleAuth()
                .send()
                .whenComplete((Mqtt3ConnAck ack, Throwable error) -> {
                    if (error != null) {
                        Log.e(TAG, "MQTT 连接失败", error);
                        connected = false;
                        notifyConnectionFailed(error);
                        return;
                    }

                    connected = true;
                    Log.d(TAG, "MQTT 连接成功");
                    ensureSubscribed();
                    notifyConnected();
                });
    }

    public void disconnect() {
        subscribed = false;
        if (!connected) {
            return;
        }

        client.disconnect()
                .whenComplete((unused, error) -> {
                    connected = false;
                    if (error != null) {
                        Log.w(TAG, "MQTT 断开失败", error);
                    }
                });
    }

    public void publishMessage(String topic, String payload) {
        if (!connected) {
            Log.w(TAG, "MQTT 未连接，无法发布: " + topic);
            return;
        }

        client.publishWith()
                .topic(topic)
                .payload(payload.getBytes(StandardCharsets.UTF_8))
                .qos(MqttQos.AT_LEAST_ONCE)
                .retain(false)
                .send()
                .whenComplete((publish, error) -> {
                    if (error != null) {
                        Log.e(TAG, "消息发布失败: " + topic, error);
                    } else {
                        Log.d(TAG, "消息发布成功: " + topic);
                    }
                });
    }

    private void ensureSubscribed() {
        if (subscribed) {
            return;
        }

        client.subscribeWith()
                .topicFilter(MqttConfig.TOPIC_MESSAGE_WILDCARD)
                .qos(MqttQos.AT_LEAST_ONCE)
                .callback(this::dispatchMessage)
                .send()
                .whenComplete((subAck, error) -> {
                    if (error != null) {
                        Log.e(TAG, "订阅失败", error);
                        subscribed = false;
                    } else {
                        Log.d(TAG, "订阅成功: " + MqttConfig.TOPIC_MESSAGE_WILDCARD);
                        subscribed = true;
                    }
                });
    }

    private void dispatchMessage(Mqtt3Publish publish) {
        if (messageListener == null) {
            return;
        }

        String topic = publish.getTopic().toString();
        String payload = new String(publish.getPayloadAsBytes(), StandardCharsets.UTF_8);
        messageListener.onMessage(topic, payload);
    }

    private void notifyConnected() {
        if (connectionListener != null) {
            connectionListener.onConnected();
        }
    }

    private void notifyConnectionFailed(Throwable error) {
        if (connectionListener != null) {
            connectionListener.onConnectionFailed(error);
        }
    }
}
