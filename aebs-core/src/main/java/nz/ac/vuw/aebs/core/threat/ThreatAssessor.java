package nz.ac.vuw.aebs.core.threat;

import nz.ac.vuw.aebs.core.iface.SensitivityConfig;
import nz.ac.vuw.aebs.core.sensor.SensorReading;
import nz.ac.vuw.aebs.core.sensor.SensorSnapshot;

/**
 * ThreatAssessor is the core decision-making component for collision detection.
 *
 * Every 50ms, the control loop calls assess() with the latest sensor data.
 * ThreatAssessor then:
 *   1. Reads the best available distance and closing speed from radar/lidar
 *   2. Computes the Time-to-Collision (TTC) using: TTC = distance / speed
 *   3. Classifies the threat level (NONE / WARNING / EMERGENCY)
 *   4. Selects the appropriate braking level (NONE / MEDIUM / HIGH)
 *   5. Returns all of this as a ThreatResult to the BrakingController
 *
 * WHY TTC? Time-to-Collision is a standard automotive safety metric.
 * Instead of just looking at distance, TTC tells you exactly how many
 * seconds until impact at the current closing speed.
 *
 * This class is STATELESS — it has no fields that change over time.
 * This makes it safe, predictable, and easy to test.
 *
 * REQ-008: TTC-based threat classification.
 * REQ-012: Graduated braking level selection.
 * Power of Ten Rule 1: no recursion, simple control flow.
 * Power of Ten Rule 4: all methods <= 60 lines.
 * Power of Ten Rule 5: >= 2 assertions per method.
 * Power of Ten Rule 6: stateless — no mutable fields.
 */
public final class ThreatAssessor {

    /** Emergency braking TTC threshold in seconds. Fixed per spec. REQ-008 */
    private static final double EMERGENCY_TTC_THRESHOLD_S = 1.5;

    /**
     * Alias for ThreatResult.TTC_UNDEFINED — used by tests to check
     * that TTC is returned as infinite/undefined when speed is too low.
     */
    public static final double TTC_INFINITE = ThreatResult.TTC_UNDEFINED;

    /**
     * Minimum closing speed before TTC is meaningful.
     * Below this the object is barely moving — no real threat.
     */
    private static final double MIN_CLOSING_SPEED_KPH = 0.5;

    /** Converts km/h to m/s. TTC formula needs metres and seconds. */
    private static final double KPH_TO_MPS = 1.0 / 3.6;

    /** Index in SensorReading values array for distance measurement. */
    private static final int IDX_DISTANCE = 0;

    /** Index in SensorReading values array for relative speed measurement. */
    private static final int IDX_REL_SPEED = 1;

    /**
     * Constructs a ThreatAssessor.
     * Stateless — safe to create once and reuse across all ticks.
     */
    public ThreatAssessor() {
        // Stateless — nothing to initialise.
    }

    /**
     * Assesses the threat level for the current tick.
     * Called by ControlLoop every 50ms.
     *
     * REQ-008, REQ-012.
     *
     * @param snap  the latest sensor snapshot — must not be null
     * @param cfg   the driver's sensitivity configuration — must not be null
     * @return      a ThreatResult with TTC, ThreatLevel, and BrakingLevel
     */
    public ThreatResult assess(final SensorSnapshot snap, final SensitivityConfig cfg) {
        assert snap != null : "Pre: SensorSnapshot must not be null";
        assert cfg != null  : "Pre: SensitivityConfig must not be null";

        final double distanceM   = getBestDistanceMetres(snap);
        final double relSpeedKph = getBestRelativeSpeedKph(snap);
        final double ttcSeconds  = computeTTC(distanceM, relSpeedKph);
        final ThreatLevel level  = classifyThreat(
                ttcSeconds, cfg.getTtcWarningThresholdSeconds());
        final BrakingLevel brake = selectBrakingLevel(level);

        final ThreatResult result = new ThreatResult(ttcSeconds, level, brake);
        assert result != null : "Post: ThreatResult must not be null";
        return result;
    }

    /**
     * Computes TTC in seconds from distance and closing speed.
     * Formula: TTC = distance (metres) / speed (m/s)
     * Returns TTC_UNDEFINED if speed is too low to be meaningful.
     *
     * REQ-008.
     *
     * @param distanceM   distance to object in metres (>= 0)
     * @param relSpeedKph closing speed in km/h (>= 0)
     * @return TTC in seconds, or ThreatResult.TTC_UNDEFINED
     */
    public double computeTTC(final double distanceM, final double relSpeedKph) {
        assert distanceM >= 0.0   : "Pre: distance must be non-negative";
        assert relSpeedKph >= 0.0 : "Pre: relative speed must be non-negative";

        if (relSpeedKph < MIN_CLOSING_SPEED_KPH) {
            return ThreatResult.TTC_UNDEFINED;
        }

        final double relSpeedMps = relSpeedKph * KPH_TO_MPS;
        final double ttc = distanceM / relSpeedMps;

        assert ttc >= 0.0 : "Post: TTC must be non-negative";
        return ttc;
    }

    /**
     * Classifies threat level based on TTC vs configured thresholds.
     *
     * - Below 1.5s => EMERGENCY (fixed threshold, cannot be changed)
     * - Below warning threshold => WARNING (driver configurable, default 3s)
     * - Otherwise => NONE
     *
     * REQ-008.
     *
     * @param ttcSeconds       computed TTC (or TTC_UNDEFINED)
     * @param warningThreshold driver-configured warning threshold in seconds
     * @return ThreatLevel — never null
     */
    public ThreatLevel classifyThreat(
            final double ttcSeconds, final double warningThreshold) {
        assert warningThreshold > EMERGENCY_TTC_THRESHOLD_S
                : "Pre: warning threshold must be above 1.5s emergency threshold";

        if (ttcSeconds == ThreatResult.TTC_UNDEFINED) {
            return ThreatLevel.NONE;
        }
        if (ttcSeconds < EMERGENCY_TTC_THRESHOLD_S) {
            return ThreatLevel.EMERGENCY;
        }
        if (ttcSeconds < warningThreshold) {
            return ThreatLevel.WARNING;
        }

        assert ttcSeconds >= warningThreshold : "Post: NONE implies TTC >= threshold";
        return ThreatLevel.NONE;
    }

    /**
     * Selects braking level from threat level.
     * EMERGENCY => HIGH, WARNING => MEDIUM, NONE => NONE.
     * REQ-012.
     *
     * @param level the classified threat level
     * @return BrakingLevel — never null
     */
    public BrakingLevel selectBrakingLevel(final ThreatLevel level) {
        assert level != null : "Pre: ThreatLevel must not be null";

        final BrakingLevel selected;
        switch (level) {
            case EMERGENCY: selected = BrakingLevel.HIGH;   break;
            case WARNING:   selected = BrakingLevel.MEDIUM; break;
            default:        selected = BrakingLevel.NONE;   break;
        }

        assert selected != null : "Post: BrakingLevel must not be null";
        return selected;
    }

    // ── Private helpers ───────────────────────────────────────────────

    /**
     * Gets best distance reading from radar (preferred) or lidar (backup).
     * Tries channel 0 first, falls back to channel 1.
     * Returns 0.0 if all sensors unavailable (safe default — assume close obstacle).
     */
    private double getBestDistanceMetres(final SensorSnapshot snap) {
        assert snap != null : "Pre: snap must not be null";

        SensorReading reading = snap.getRadar(0);
        if (reading == null) { reading = snap.getRadar(1); }
        if (reading == null) { reading = snap.getLidar(0); }
        if (reading == null) { reading = snap.getLidar(1); }
        if (reading == null || reading.getValueCount() <= IDX_DISTANCE) { return 0.0; }

        final double distance = reading.getValue(IDX_DISTANCE);
        assert distance >= 0.0 : "Post: distance must be non-negative";
        return distance;
    }

    /**
     * Gets best closing speed from radar (preferred) or lidar (backup).
     * Only positive values returned — negative means object moving away.
     * Returns 0.0 if all sensors unavailable.
     */
    private double getBestRelativeSpeedKph(final SensorSnapshot snap) {
        assert snap != null : "Pre: snap must not be null";

        SensorReading reading = snap.getRadar(0);
        if (reading == null) { reading = snap.getRadar(1); }
        if (reading == null) { reading = snap.getLidar(0); }
        if (reading == null) { reading = snap.getLidar(1); }
        if (reading == null || reading.getValueCount() <= IDX_REL_SPEED) { return 0.0; }

        final double speed = reading.getValue(IDX_REL_SPEED);
        final double result = Math.max(0.0, speed);
        assert result >= 0.0 : "Post: closing speed must be non-negative";
        return result;
    }
}