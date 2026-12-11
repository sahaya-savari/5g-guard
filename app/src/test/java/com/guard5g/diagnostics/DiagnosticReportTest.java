package com.guard5g.diagnostics;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.guard5g.monitoring.MonitoringHealth;
import org.junit.Test;

public final class DiagnosticReportTest {
    @Test public void formatsPrivacySafeReportWithOptionalModelRedaction() {
        var health = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, true, true, true, true, true, false, false, true, true, false));
        String redacted = DiagnosticReport.format(new DiagnosticReport.Input(
                "2.0.0", 37, "17", "CPH2569", false,
                true, true, true, true, health, "Cellular", "balanced", 30, 7));
        assertFalse(redacted.contains("CPH2569"));
        assertTrue(redacted.contains("[Redacted by user]"));
        assertTrue(redacted.contains("Excluded: phone number, IMSI, IMEI"));

        String withModel = DiagnosticReport.format(new DiagnosticReport.Input(
                "1.0.1", 37, "17", "CPH2569", true,
                true, true, true, true, health, "Cellular", "balanced", 30, 10,
                true, true, true));
        assertTrue(withModel.contains("CPH2569"));
        assertTrue(withModel.contains("Signal history recording: On"));
        assertTrue(withModel.contains("Mobile plan assistant: Configured"));
        assertTrue(withModel.contains("Database schema: v10"));
    }
}
