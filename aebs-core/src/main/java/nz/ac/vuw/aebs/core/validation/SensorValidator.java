package nz.ac.vuw.aebs.core.validation;

import nz.ac.vuw.aebs.core.sensor.SensorReading;
import nz.ac.vuw.aebs.core.sensor.SensorSnapshot;
import nz.ac.vuw.aebs.core.sensor.SensorType;

/**
 * Validates a SensorSnapshot for staleness, range violations, and inter-sensor disagreement.
 * Stateless — all validation logic is pure functional (no side effects).
 * Power of Ten compliant: no recursion, fixed loop bounds, assertions, functions under 60 lines.
 * REQ-007
 */
public final class SensorValidator {

    // ── Staleness thresholds (ms) ─────────────────────────────────────
    private static final long RADAR_STALE_MS    = 200L;  // 2x 100ms update period
    private static final long LIDAR_STALE_MS    = 200L;
    private static final long CAMERA_STALE_MS   = 100L;  // 2x 50ms update period
    private static final long WHEEL_STALE_MS    = 20L;   // 2x 10ms update period

    // ── Range limits ─────────────────────────────────────────────────
    private static final double RADAR_MIN_DIST_M   = 0.5;
    private static final double RADAR_MAX_DIST_M   = 200.0;
    private static final double WHEEL_MAX_KPH      = 250.0;
    private static final double WHEEL_MIN_RPM      = 0.0;

    // ── Agreement tolerance ───────────────────────────────────────────
    private static final double DISTANCE_AGREE_PCT  = 0.10;  // 10% — REQ-007
    private static final double WHEEL_AGREE_PCT     = 0.05;  // 5%  — REQ-006

    /** No instances — stateless utility class. */
    public SensorValidator() { /* intentionally empty */ }

    /**
     * Validates the given snapshot and returns a ValidationReport.
     * This is the main entry point called each control loop tick.
     *
     * @param snapshot the snapshot to validate
     * @param tickMs   the current tick timestamp in milliseconds
     * @return a ValidationReport describing all detected faults
     */
    public ValidationReport validate(final SensorSnapshot snapshot, final long tickMs) {
        assert snapshot != null : "Pre: snapshot must not be null";
        assert tickMs >= 0 : "Pre: tick timestamp must be non-negative";

        final SensorFault[] faults = new SensorFault[ValidationReport.MAX_FAULTS];
        final SensorType[] sensors = new SensorType[ValidationReport.MAX_FAULTS];
        int faultCount = 0;

        faultCount = checkRadar(snapshot, tickMs, faults, sensors, faultCount);
        faultCount = checkLidar(snapshot, tickMs, faults, sensors, faultCount);
        faultCount = checkCamera(snapshot, tickMs, faults, sensors, faultCount);
        faultCount = checkWheelSpeed(snapshot, tickMs, faults, sensors, faultCount);

        final boolean radarOk = isDistanceSensorAvailable(
                snapshot.getRadar(0), snapshot.getRadar(1));
        final boolean lidarOk = isDistanceSensorAvailable(
                snapshot.getLidar(0), snapshot.getLidar(1));
        final boolean cameraOk = snapshot.getCamera(0) != null || snapshot.getCamera(1) != null;
        final boolean wheelOk = snapshot.getWheelSpeed(0) != null || snapshot.getWheelSpeed(1) != null;

        assert faultCount >= 0 && faultCount <= ValidationReport.MAX_FAULTS
                : "Post: faultCount out of range";

        return new ValidationReport(
                faults, sensors, faultCount, radarOk, lidarOk, cameraOk, wheelOk);
    }

    // ── Private checkers ─────────────────────────────────────────────

    private int checkRadar(
            final SensorSnapshot snap, final long tickMs,
            final SensorFault[] faults, final SensorType[] sensors, final int fc) {
        assert fc <= ValidationReport.MAX_FAULTS : "Pre: faultCount overflow";
        int faultCount = fc;
        final SensorReading r0 = snap.getRadar(0);
        final SensorReading r1 = snap.getRadar(1);

        if (r0 == null && r1 == null) {
            faultCount = addFault(faults, sensors, faultCount,
                    SensorFault.CHANNEL_DROPOUT, SensorType.RADAR);
            return faultCount;
        }
        faultCount = checkStaleness(r0, tickMs, RADAR_STALE_MS,
                SensorType.RADAR, faults, sensors, faultCount);
        faultCount = checkStaleness(r1, tickMs, RADAR_STALE_MS,
                SensorType.RADAR, faults, sensors, faultCount);
        faultCount = checkDistanceRange(r0, SensorType.RADAR, faults, sensors, faultCount);
        faultCount = checkDistanceRange(r1, SensorType.RADAR, faults, sensors, faultCount);
        faultCount = checkDistanceAgreement(r0, r1, SensorType.RADAR,
                DISTANCE_AGREE_PCT, faults, sensors, faultCount);

        assert faultCount >= fc : "Post: faultCount decreased";
        return faultCount;
    }

    private int checkLidar(
            final SensorSnapshot snap, final long tickMs,
            final SensorFault[] faults, final SensorType[] sensors, final int fc) {
        assert fc <= ValidationReport.MAX_FAULTS : "Pre: faultCount overflow";
        int faultCount = fc;
        final SensorReading r0 = snap.getLidar(0);
        final SensorReading r1 = snap.getLidar(1);

        if (r0 == null && r1 == null) {
            faultCount = addFault(faults, sensors, faultCount,
                    SensorFault.CHANNEL_DROPOUT, SensorType.LIDAR);
            return faultCount;
        }
        faultCount = checkStaleness(r0, tickMs, LIDAR_STALE_MS,
                SensorType.LIDAR, faults, sensors, faultCount);
        faultCount = checkStaleness(r1, tickMs, LIDAR_STALE_MS,
                SensorType.LIDAR, faults, sensors, faultCount);
        faultCount = checkDistanceRange(r0, SensorType.LIDAR, faults, sensors, faultCount);
        faultCount = checkDistanceRange(r1, SensorType.LIDAR, faults, sensors, faultCount);
        faultCount = checkDistanceAgreement(r0, r1, SensorType.LIDAR,
                DISTANCE_AGREE_PCT, faults, sensors, faultCount);

        assert faultCount >= fc : "Post: faultCount decreased";
        return faultCount;
    }

    private int checkCamera(
            final SensorSnapshot snap, final long tickMs,
            final SensorFault[] faults, final SensorType[] sensors, final int fc) {
        assert fc <= ValidationReport.MAX_FAULTS : "Pre: faultCount overflow";
        int faultCount = fc;
        faultCount = checkStaleness(snap.getCamera(0), tickMs, CAMERA_STALE_MS,
                SensorType.CAMERA, faults, sensors, faultCount);
        faultCount = checkStaleness(snap.getCamera(1), tickMs, CAMERA_STALE_MS,
                SensorType.CAMERA, faults, sensors, faultCount);
        assert faultCount >= fc : "Post: faultCount decreased";
        return faultCount;
    }

    private int checkWheelSpeed(
            final SensorSnapshot snap, final long tickMs,
            final SensorFault[] faults, final SensorType[] sensors, final int fc) {
        assert fc <= ValidationReport.MAX_FAULTS : "Pre: faultCount overflow";
        int faultCount = fc;
        final SensorReading w0 = snap.getWheelSpeed(0);
        final SensorReading w1 = snap.getWheelSpeed(1);

        faultCount = checkStaleness(w0, tickMs, WHEEL_STALE_MS,
                SensorType.WHEEL_SPEED, faults, sensors, faultCount);
        faultCount = checkStaleness(w1, tickMs, WHEEL_STALE_MS,
                SensorType.WHEEL_SPEED, faults, sensors, faultCount);
        faultCount = checkWheelRange(w0, faults, sensors, faultCount);
        faultCount = checkWheelAgreement(w0, w1, faults, sensors, faultCount);

        assert faultCount >= fc : "Post: faultCount decreased";
        return faultCount;
    }

    // ── Generic check helpers ─────────────────────────────────────────

    private int checkStaleness(
            final SensorReading reading, final long tickMs, final long thresholdMs,
            final SensorType type,
            final SensorFault[] faults, final SensorType[] sensors, final int fc) {
        assert thresholdMs > 0 : "Pre: threshold must be positive";
        if (reading == null) { return fc; }
        if ((tickMs - reading.getTimestampMs()) > thresholdMs) {
            return addFault(faults, sensors, fc, SensorFault.STALE_DATA, type);
        }
        return fc;
    }

    private int checkDistanceRange(
            final SensorReading reading, final SensorType type,
            final SensorFault[] faults, final SensorType[] sensors, final int fc) {
        if (reading == null || reading.getValueCount() < 1) { return fc; }
        final double dist = reading.getValue(0);
        if (dist < RADAR_MIN_DIST_M || dist > RADAR_MAX_DIST_M) {
            return addFault(faults, sensors, fc, SensorFault.RANGE_VIOLATION, type);
        }
        return fc;
    }

    private int checkDistanceAgreement(
            final SensorReading r0, final SensorReading r1, final SensorType type,
            final double tolerancePct,
            final SensorFault[] faults, final SensorType[] sensors, final int fc) {
        assert tolerancePct > 0.0 : "Pre: tolerance must be positive";
        if (r0 == null || r1 == null) { return fc; }
        if (r0.getValueCount() < 1 || r1.getValueCount() < 1) { return fc; }
        final double d0 = r0.getValue(0);
        final double d1 = r1.getValue(0);
        final double avg = (d0 + d1) / 2.0;
        if (avg <= 0.0) { return fc; }
        final double diff = Math.abs(d0 - d1) / avg;
        if (diff > tolerancePct) {
            return addFault(faults, sensors, fc, SensorFault.SENSOR_DISAGREEMENT, type);
        }
        return fc;
    }

    private int checkWheelRange(
            final SensorReading reading,
            final SensorFault[] faults, final SensorType[] sensors, final int fc) {
        if (reading == null) { return fc; }
        int faultCount = fc;
        // Power of Ten Rule 2: fixed bound
        for (int i = 0; i < reading.getValueCount(); i++) {
            final double rpm = reading.getValue(i);
            if (rpm < WHEEL_MIN_RPM || (rpm * 1.885 * 60.0 / 1000.0) > WHEEL_MAX_KPH) {
                faultCount = addFault(faults, sensors, faultCount,
                        SensorFault.RANGE_VIOLATION, SensorType.WHEEL_SPEED);
                break; // one fault per reading is sufficient
            }
        }
        return faultCount;
    }

    private int checkWheelAgreement(
            final SensorReading w0, final SensorReading w1,
            final SensorFault[] faults, final SensorType[] sensors, final int fc) {
        if (w0 == null || w1 == null) { return fc; }
        if (w0.getValueCount() < 1 || w1.getValueCount() < 1) { return fc; }
        final double avg0 = averageValues(w0);
        final double avg1 = averageValues(w1);
        final double avg = (avg0 + avg1) / 2.0;
        if (avg <= 0.0) { return fc; }
        if (Math.abs(avg0 - avg1) / avg > WHEEL_AGREE_PCT) {
            return addFault(faults, sensors, fc,
                    SensorFault.WHEEL_SPEED_DISAGREEMENT, SensorType.WHEEL_SPEED);
        }
        return fc;
    }

    private double averageValues(final SensorReading reading) {
        assert reading != null : "Pre: reading must not be null";
        assert reading.getValueCount() > 0 : "Pre: reading must have values";
        double sum = 0.0;
        // Power of Ten Rule 2: fixed bound
        for (int i = 0; i < reading.getValueCount(); i++) {
            sum += reading.getValue(i);
        }
        return sum / reading.getValueCount();
    }

    private boolean isDistanceSensorAvailable(
            final SensorReading r0, final SensorReading r1) {
        return r0 != null || r1 != null;
    }

    private int addFault(
            final SensorFault[] faults, final SensorType[] sensors,
            final int fc, final SensorFault fault, final SensorType sensor) {
        assert fc < ValidationReport.MAX_FAULTS : "Pre: fault array full";
        assert fault != null : "Pre: fault must not be null";
        assert sensor != null : "Pre: sensor must not be null";
        if (fc >= ValidationReport.MAX_FAULTS) { return fc; } // guard
        faults[fc] = fault;
        sensors[fc] = sensor;
        return fc + 1;
    }
}
