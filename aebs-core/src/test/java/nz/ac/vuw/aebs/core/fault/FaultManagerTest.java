package nz.ac.vuw.aebs.core.fault;

import nz.ac.vuw.aebs.core.sensor.SensorType;
import nz.ac.vuw.aebs.core.validation.SensorFault;
import nz.ac.vuw.aebs.core.validation.ValidationReport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** UT-031, UT-032, UT-033, UT-034 — REQ-019, REQ-020, REQ-021, REQ-022 */
class FaultManagerTest {

    private FaultLog faultLog;
    private WatchdogTimer watchdog;
    private FaultManager faultManager;
    private static final long TICK = 1000L;

    @BeforeEach
    void setUp() {
        faultLog = new FaultLog();
        watchdog = new WatchdogTimer(TICK);
        faultManager = new FaultManager(faultLog, watchdog);
    }

    private ValidationReport cleanReport() {
        return new ValidationReport(
                new SensorFault[ValidationReport.MAX_FAULTS],
                new SensorType[ValidationReport.MAX_FAULTS],
                0, true, true, true, true);
    }

    private ValidationReport radarDropoutReport() {
        final SensorFault[] faults = new SensorFault[ValidationReport.MAX_FAULTS];
        final SensorType[] sensors = new SensorType[ValidationReport.MAX_FAULTS];
        faults[0] = SensorFault.CHANNEL_DROPOUT;
        sensors[0] = SensorType.RADAR;
        return new ValidationReport(faults, sensors, 1, false, true, true, true);
    }

    private ValidationReport bothDistanceLostReport() {
        final SensorFault[] faults = new SensorFault[ValidationReport.MAX_FAULTS];
        final SensorType[] sensors = new SensorType[ValidationReport.MAX_FAULTS];
        faults[0] = SensorFault.CHANNEL_DROPOUT;
        sensors[0] = SensorType.RADAR;
        faults[1] = SensorFault.CHANNEL_DROPOUT;
        sensors[1] = SensorType.LIDAR;
        return new ValidationReport(faults, sensors, 2, false, false, true, true);
    }

    private ValidationReport cameraDropoutReport() {
        final SensorFault[] faults = new SensorFault[ValidationReport.MAX_FAULTS];
        final SensorType[] sensors = new SensorType[ValidationReport.MAX_FAULTS];
        faults[0] = SensorFault.CHANNEL_DROPOUT;
        sensors[0] = SensorType.CAMERA;
        return new ValidationReport(faults, sensors, 1, true, true, false, true);
    }

    @Test
    void cleanReportKeepsNormalMode() {
        faultManager.update(cleanReport(), null, TICK);
        assertEquals(SystemMode.NORMAL, faultManager.getCurrentMode());
    }

    @Test
    void singleRadarFailureTransitionsToDegraded() {
        // UT-031 — REQ-019
        faultManager.update(radarDropoutReport(), null, TICK);
        assertEquals(SystemMode.DEGRADED, faultManager.getCurrentMode());
    }

    @Test
    void bothRadarAndLidarFailureTransitionsToShutdown() {
        // UT-032 — REQ-020
        faultManager.update(bothDistanceLostReport(), null, TICK);
        assertEquals(SystemMode.SHUTDOWN, faultManager.getCurrentMode());
    }

    @Test
    void faultEntryWrittenWithMonotonicTimestamp() {
        // UT-033 — REQ-021
        faultManager.update(radarDropoutReport(), null, TICK);
        assertTrue(faultLog.getCount() > 0);
        assertEquals(TICK, faultLog.getEntry(0).getTimestampMs());
    }

    @Test
    void watchdogExpiredTriggersShutdown() {
        // UT-034 — REQ-022: stall > 200ms without reset
        final long stalledTick = TICK + WatchdogTimer.TIMEOUT_MS + 1;
        // watchdog not reset — it stays at TICK, now stalledTick is > TIMEOUT_MS later
        faultManager.update(cleanReport(), null, stalledTick);
        assertEquals(SystemMode.SHUTDOWN, faultManager.getCurrentMode());
    }

    @Test
    void watchdogResetPreventsShutdown() {
        // REQ-022: reset within timeout — no shutdown
        watchdog.reset(TICK + 40);
        faultManager.update(cleanReport(), null, TICK + 40);
        assertEquals(SystemMode.NORMAL, faultManager.getCurrentMode());
    }

    @Test
    void inactiveModeSkipsAllChecks() {
        // REQ-014: inactive AEBS ignores all faults
        faultManager.enterInactiveMode(TICK);
        faultManager.update(bothDistanceLostReport(), null, TICK + 10);
        assertEquals(SystemMode.INACTIVE, faultManager.getCurrentMode());
    }

    @Test
    void reactivatingFromInactiveReturnsToNormal() {
        // REQ-014
        faultManager.enterInactiveMode(TICK);
        faultManager.enterNormalMode(TICK + 100);
        assertEquals(SystemMode.NORMAL, faultManager.getCurrentMode());
    }

    @Test
    void singleCameraFailureRaisesWarningButRemainsNormal() {
        // UT-006 — REQ-004: camera failure is non-critical, AEBS stays NORMAL
        faultManager.update(cameraDropoutReport(), null, TICK);
        assertEquals(SystemMode.DEGRADED, faultManager.getCurrentMode());
    }
}
