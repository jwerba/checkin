package com.jwerba.checkin.extensions.plugins.detection;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

/** specs/009-detection-plugin-base/ Foundational — deja el contrato de {@link DetectionCheckResult} documentado en un test. */
public class DetectionCheckResultTest {

    @Test
    public void notDetected_isNotDetected() {
        assertThat(DetectionCheckResult.notDetected().detected).isFalse();
    }

    @Test
    public void detected_isDetected() {
        assertThat(DetectionCheckResult.detected().detected).isTrue();
    }
}
