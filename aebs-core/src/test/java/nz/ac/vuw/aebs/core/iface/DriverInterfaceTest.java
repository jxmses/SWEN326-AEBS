package nz.ac.vuw.aebs.core.iface;

import nz.ac.vuw.aebs.core.fault.SystemMode;
import nz.ac.vuw.aebs.core.threat.ThreatLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** UT-025, UT-026, UT-027, UT-028, UT-029, UT-030 — REQ-014, REQ-015, REQ-016, REQ-017, REQ-018 */
class DriverInterfaceTest {

    private DriverInterface driverInterface;

    @BeforeEach
    void setUp() {
        driverInterface = new DriverInterface();
    }

    // UT-025 — REQ-014
    @Test
    void toggleFromActiveToInactiveSetsInactiveState() {
        // UT-025 — REQ-014: toggle from ACTIVE → INACTIVE
        // AEBS starts enabled by default
        assertTrue(driverInterface.isAesbEnabled());

        driverInterface.toggle();

        assertFalse(driverInterface.isAesbEnabled());
        assertEquals(DisplayState.INACTIVE, driverInterface.getDisplayState());
        assertEquals(AlertType.NONE, driverInterface.getCurrentAlert());
    }

    // UT-026 — REQ-014
    @Test
    void toggleFromInactiveToActiveSetsReadyState() {
        // UT-026 — REQ-014: toggle INACTIVE → ACTIVE
        driverInterface.toggle(); // disable
        assertFalse(driverInterface.isAesbEnabled());

        driverInterface.toggle(); // re-enable

        assertTrue(driverInterface.isAesbEnabled());
        assertEquals(DisplayState.READY, driverInterface.getDisplayState());
    }

    // UT-027 — REQ-015
    @Test
    void warningThreatSetsCorrectVisualDisplay() {
        // UT-027 — REQ-015: WARNING threat → WARNING display state
        driverInterface.update(SystemMode.NORMAL, ThreatLevel.WARNING, false);

        assertEquals(DisplayState.WARNING, driverInterface.getDisplayState());
        assertEquals(AlertType.SINGLE_BEEP, driverInterface.getCurrentAlert());
    }

    // UT-028 — REQ-016
    @Test
    void emergencyThreatEmitsContinuousToneAlert() {
        // UT-028 — REQ-016: EMERGENCY threat → continuous tone auditory alert
        driverInterface.update(SystemMode.NORMAL, ThreatLevel.EMERGENCY, false);

        assertEquals(DisplayState.EMERGENCY, driverInterface.getDisplayState());
        assertEquals(AlertType.CONTINUOUS_TONE, driverInterface.getCurrentAlert());
    }

    // UT-029 — REQ-017
    @Test
    void sensitivitySetTo4sUpdatesTtcWarningThreshold() {
        // UT-029 — REQ-017: driver sets sensitivity to 4s → config updated
        driverInterface.setSensitivity(4.0);

        assertEquals(4.0,
                driverInterface.getSensitivityConfig().getTtcWarningThresholdSeconds(),
                0.001);
    }

    // UT-030 — REQ-018
    @Test
    void degradedSystemModeDisplaysDegradedReadiness() {
        // UT-030 — REQ-018: DEGRADED mode with no threat → DEGRADED display state
        driverInterface.update(SystemMode.DEGRADED, ThreatLevel.NONE, false);

        assertEquals(DisplayState.DEGRADED, driverInterface.getDisplayState());
        assertEquals(AlertType.TRIPLE_BEEP, driverInterface.getCurrentAlert());
    }
}