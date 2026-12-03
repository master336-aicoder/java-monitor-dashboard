package com.gien.monitor.alert.engine;

public record AlertChangedEvent(String type, Object payload) {
}