package com.zunipe.mqttclient.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.zunipe.mqttclient.model.DeviceStatus;

public final class DeviceStatusParser {

    private DeviceStatusParser() {
    }

    public static DeviceStatus parse(String json) throws JsonSyntaxException {
        JsonObject jsonObject = JsonParser.parseString(json).getAsJsonObject();
        DeviceStatus status = new DeviceStatus();

        if (jsonObject.has("wifi_signal")) {
            status.setWifiSignal(jsonObject.get("wifi_signal").getAsInt());
        }
        if (jsonObject.has("target_mac")) {
            status.setTargetMac(jsonObject.get("target_mac").getAsString());
        }
        if (jsonObject.has("light")) {
            status.setLightSetting(jsonObject.get("light").getAsBoolean());
        }
        if (jsonObject.has("light_on")) {
            status.setLightOn(jsonObject.get("light_on").getAsBoolean());
        }
        if (jsonObject.has("time_synced")) {
            status.setTimeSynced(jsonObject.get("time_synced").getAsBoolean());
        }
        if (jsonObject.has("local_time")) {
            status.setLocalTime(jsonObject.get("local_time").getAsString());
        }

        return status;
    }

    public static boolean parseSetMacResult(String json) {
        JsonObject jsonObject = JsonParser.parseString(json).getAsJsonObject();
        return jsonObject.has("result") && jsonObject.get("result").getAsBoolean();
    }
}
