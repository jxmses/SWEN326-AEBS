package nz.ac.vuw.aebs.core.validation;

import nz.ac.vuw.aebs.core.sensor.SensorReading;
import nz.ac.vuw.aebs.core.sensor.SensorSnapshot;
import nz.ac.vuw.aebs.core.sensor.SensorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** UT-011, UT-012, UT-013, UT-009, UT-010 — REQ-006, REQ-007 */
class SensorValidatorTest {

    private SensorValidator validator;
    private static final long TICK = 1000L;

    @BeforeEach
    void setUp() { validator = new SensorValidator(); }

    private SensorReading radar(final long ts, final double dist, final double speed) {
        return new SensorReading(SensorType.RADAR, 0, ts, new double[]{dist, speed});
    }

    private SensorReading wheel(final long ts, final double rpm) {
        return new SensorReading(SensorType.WHEEL_SPEED, 0, ts,
                new double[]{rpm, rpm, rpm, rpm});
    }

    private SensorSnapshot allValid(final long ts) {
        final SensorReading r = radar(ts, 50.0, 30.0);
        final SensorReading l = new SensorReading(SensorType.LIDAR, 0, ts, new double[]{50.0, 30.0});
        final SensorReading c = new SensorReading(SensorType.CAMERA, 0, ts, new double[]{1.0});
        final SensorReading w = wheel(ts, 500.0);
        return new SensorSnapshot(ts, new SensorReading[]{r, r}, new SensorReading[]{l, l},
                new SensorReading[]{c, c}, new SensorReading[]{w, w});
    }

    @Test
    void validSnapshotProducesNoFaults() {
        // UT-001 — REQ-001
        final ValidationReport report = validator.validate(allValid(TICK), TICK);
        assertFalse(report.hasFaults());
        assertTrue(report.isRadarAvailable());
    }

    @Test
    void staleRadarFlagsStaleData() {
        // UT-011 — REQ-007
        final SensorReading stale = radar(0L, 50.0, 30.0); // timestamp far in past
        final SensorSnapshot snap = new SensorSnapshot(TICK,
                new SensorReading[]{stale, stale},
                new SensorReading[]{radar(TICK, 50.0, 30.0), radar(TICK, 50.0, 30.0)},
                new SensorReading[]{null, null},
                new SensorReading[]{null, null});
        final ValidationReport report = validator.validate(snap, TICK);
        assertTrue(report.hasFaultFor(SensorFault.STALE_DATA, SensorType.RADAR));
    }

    @Test
    void outOfRangeDistanceFlagsRangeViolation() {
        // UT-012 — REQ-007
        final SensorReading bad = radar(TICK, -1.0, 30.0);
        final SensorSnapshot snap = new SensorSnapshot(TICK,
                new SensorReading[]{bad, bad},
                new SensorReading[]{null, null},
                new SensorReading[]{null, null},
                new SensorReading[]{null, null});
        final ValidationReport report = validator.validate(snap, TICK);
        assertTrue(report.hasFaultFor(SensorFault.RANGE_VIOLATION, SensorType.RADAR));
    }

    @Test
    void sensorDisagreementBeyond10PctFlagged() {
        // UT-013 — REQ-007
        final SensorReading r0 = radar(TICK, 50.0, 30.0);
        final SensorReading r1 = radar(TICK, 20.0, 30.0); // >10% disagreement
        final SensorSnapshot snap = new SensorSnapshot(TICK,
                new SensorReading[]{r0, r1},
                new SensorReading[]{null, null},
                new SensorReading[]{null, null},
                new SensorReading[]{null, null});
        final ValidationReport report = validator.validate(snap, TICK);
        assertTrue(report.hasFaultFor(SensorFault.SENSOR_DISAGREEMENT, SensorType.RADAR));
    }

    @Test
    void wheelSpeedAgreementWithin5PctPassesValidation() {
        // UT-009 — REQ-006
        final SensorReading w0 = wheel(TICK, 500.0);
        final SensorReading w1 = wheel(TICK, 502.0); // 0.4% difference
        final SensorSnapshot snap = new SensorSnapshot(TICK,
                new SensorReading[]{null, null}, new SensorReading[]{null, null},
                new SensorReading[]{null, null},
                new SensorReading[]{w0, w1});
        final ValidationReport report = validator.validate(snap, TICK);
        assertFalse(report.hasFaultFor(SensorFault.WHEEL_SPEED_DISAGREEMENT, SensorType.WHEEL_SPEED));
    }

    @Test
    void wheelSpeedDisagreementBeyond5PctFlagged() {
        // UT-010 — REQ-006
        final SensorReading w0 = wheel(TICK, 500.0);
        final SensorReading w1 = wheel(TICK, 350.0); // 30% difference
        final SensorSnapshot snap = new SensorSnapshot(TICK,
                new SensorReading[]{null, null}, new SensorReading[]{null, null},
                new SensorReading[]{null, null},
                new SensorReading[]{w0, w1});
        final ValidationReport report = validator.validate(snap, TICK);
        assertTrue(report.hasFaultFor(SensorFault.WHEEL_SPEED_DISAGREEMENT, SensorType.WHEEL_SPEED));
    }

    @Test
    void bothRadarChannelsNullFlagsDropout() {
        // UT-004 related — REQ-002
        final SensorSnapshot snap = new SensorSnapshot(TICK,
                new SensorReading[]{null, null},
                new SensorReading[]{null, null},
                new SensorReading[]{null, null},
                new SensorReading[]{null, null});
        final ValidationReport report = validator.validate(snap, TICK);
        assertTrue(report.hasFaultFor(SensorFault.CHANNEL_DROPOUT, SensorType.RADAR));
        assertFalse(report.isRadarAvailable());
    }
}
