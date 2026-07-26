package com.jwerba.checkin.strategies;

import java.util.Map;

public interface DetectionListener {
    void onDetected(Class<? extends DetectionStrategy> detectionStrategy, Map<String, String> context);
}
