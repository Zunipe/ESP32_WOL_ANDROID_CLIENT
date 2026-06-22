package com.zunipe.mqttclient;

public final class MqttConfig {

    public static final String SERVER_HOST = "8.134.118.221";
    public static final int SERVER_PORT = 1883;
    public static final String USERNAME = "esp32_wol";
    public static final String PASSWORD = "qq1742986756";

    public static final String TOPIC_MESSAGE_WILDCARD = "home/message/+";
    public static final String TOPIC_ACTION_STATUS = "home/action/status";
    public static final String TOPIC_ACTION_BOOT = "home/action/boot";
    public static final String TOPIC_ACTION_SET_MAC = "home/action/setmac";
    public static final String TOPIC_ACTION_LIGHT = "home/action/light";

    public static final String TOPIC_MESSAGE_STATUS = "home/message/status";
    public static final String TOPIC_MESSAGE_BOOT = "home/message/boot";
    public static final String TOPIC_MESSAGE_SET_MAC = "home/message/setmac";
    public static final String TOPIC_MESSAGE_LIGHT = "home/message/light";

    public static final long REQUEST_TIMEOUT_MS = 5000L;

    private MqttConfig() {
    }
}
