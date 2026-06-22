package com.zunipe.mqttclient.model;

public class DeviceStatus {

    public static final int UNKNOWN_WIFI = -99;
    public static final String UNKNOWN_MAC = "--:--:--:--:--:--";

    private int wifiSignal = UNKNOWN_WIFI;
    private String targetMac = UNKNOWN_MAC;
    private boolean lightSetting;
    private boolean lightOn;
    private boolean timeSynced;
    private String localTime = "--";

    public int getWifiSignal() {
        return wifiSignal;
    }

    public void setWifiSignal(int wifiSignal) {
        this.wifiSignal = wifiSignal;
    }

    public String getTargetMac() {
        return targetMac;
    }

    public void setTargetMac(String targetMac) {
        this.targetMac = targetMac;
    }

    public boolean isLightSetting() {
        return lightSetting;
    }

    public void setLightSetting(boolean lightSetting) {
        this.lightSetting = lightSetting;
    }

    public boolean isLightOn() {
        return lightOn;
    }

    public void setLightOn(boolean lightOn) {
        this.lightOn = lightOn;
    }

    public boolean isTimeSynced() {
        return timeSynced;
    }

    public void setTimeSynced(boolean timeSynced) {
        this.timeSynced = timeSynced;
    }

    public String getLocalTime() {
        return localTime;
    }

    public void setLocalTime(String localTime) {
        this.localTime = localTime;
    }
}
