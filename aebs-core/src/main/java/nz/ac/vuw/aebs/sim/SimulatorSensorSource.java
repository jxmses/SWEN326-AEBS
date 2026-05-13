package nz.ac.vuw.aebs.sim;

import nz.ac.vuw.aebs.core.interfaces.ISensorSource;
import nz.ac.vuw.aebs.core.sensor.SensorReading;
import nz.ac.vuw.aebs.core.sensor.SensorType;

/**
 * Simulated sensor source for AEBS testing.
 * Cycles through scenarios automatically based on tick count.
 * Implements ISensorSource — called each tick by SensorInputManager.
 *
 * Scenario sequence (each runs for TICKS_PER_SCENARIO ticks at 20Hz):
 *   0 — Normal driving: clear road, cruising at 60 km/h
 *   1 — Slow approach: vehicle ahead closing gradually
 *   2 — Sudden obstacle: object appears at 8m, immediate hazard
 *   3 — Sensor fault: radar channel 0 dropped, lidar channel 1 dropped
 *   4 — Sensor disagreement: radar and lidar report conflicting distances
 *   5 — Pedestrian detected: camera sees pedestrian at 20m
 *   6 — High speed approach: closing fast at 120 km/h
 */
public final class SimulatorSensorSource implements ISensorSource {

    /** Number of ticks each scenario runs for (20 Hz * 5 seconds = 100 ticks). */
    private static final int TICKS_PER_SCENARIO = 100;

    /** Total number of scenarios. */
    private static final int SCENARIO_COUNT = 7;

    /** Wheel RPM for 60 km/h (radius 0.3m: kph = RPM * 1.885 * 60 / 1000). */
    private static final double RPM_60KPH = 530.0;

    /** Wheel RPM for 120 km/h. */
    private static final double RPM_120KPH = 1060.0;

    /** Wheel RPM for 0 km/h (stopped). */
    private static final double RPM_STOPPED = 0.0;

    /** Object class codes matching SensorSnapshot camera spec. */
    private static final double OBJ_NONE       = 0.0;
    private static final double OBJ_VEHICLE    = 1.0;
    private static final double OBJ_PEDESTRIAN = 2.0;

    private long tickCount;

    /** Constructs the simulator. Tick count starts at zero. */
    public SimulatorSensorSource() {
        this.tickCount = 0;
        assert this.tickCount == 0 : "Post: tickCount must start at zero";
    }

    /**
     * Returns the latest reading for the given sensor type and channel.
     * Returns null to simulate a dropped channel.
     * Called by SensorInputManager each tick.
     *
     * @param type         the sensor type requested
     * @param channelIndex 0 or 1 (redundant channel)
     * @return a SensorReading, or null if this channel is simulated as dropped
     */
    @Override
    public SensorReading getLatestReading(final SensorType type, final int channelIndex) {
        assert type != null : "Pre: SensorType must not be null";
        assert channelIndex == 0 || channelIndex == 1 : "Pre: channelIndex must be 0 or 1";

        final int scenario = (int) ((tickCount / TICKS_PER_SCENARIO) % SCENARIO_COUNT);

        // Advance tick only on channel 0 radar to avoid double-counting per tick
        if (type == SensorType.RADAR && channelIndex == 0) {
            tickCount++;
        }

        return buildReading(type, channelIndex, scenario);
    }

    /**
     * Builds a SensorReading for the given type, channel, and scenario.
     * Returns null where the scenario requires a dropped channel.
     *
     * @param type         the sensor type
     * @param channelIndex 0 or 1
     * @param scenario     the current scenario index
     * @return a reading, or null if dropped
     */
    private SensorReading buildReading(
            final SensorType type, final int channelIndex, final int scenario) {
        switch (scenario) {
            case 0: return normalDriving(type, channelIndex);
            case 1: return slowApproach(type, channelIndex);
            case 2: return suddenObstacle(type, channelIndex);
            case 3: return sensorFault(type, channelIndex);
            case 4: return sensorDisagreement(type, channelIndex);
            case 5: return pedestrianDetected(type, channelIndex);
            case 6: return highSpeedApproach(type, channelIndex);
            default: return normalDriving(type, channelIndex);
        }
    }

    /** Scenario 0: clear road, cruising at 60 km/h, no objects detected. */
    private SensorReading normalDriving(final SensorType type, final int channelIndex) {
        switch (type) {
            case RADAR:
            case LIDAR:
                return reading(type, channelIndex, new double[]{200.0, 0.0});
            case CAMERA:
                return reading(type, channelIndex, new double[]{OBJ_NONE});
            case WHEEL_SPEED:
                return reading(type, channelIndex,
                        new double[]{RPM_60KPH, RPM_60KPH, RPM_60KPH, RPM_60KPH});
            default:
                return null;
        }
    }

    /** Scenario 1: vehicle ahead at 80m, closing at 20 km/h relative speed. */
    private SensorReading slowApproach(final SensorType type, final int channelIndex) {
        switch (type) {
            case RADAR:
            case LIDAR:
                return reading(type, channelIndex, new double[]{80.0, 20.0});
            case CAMERA:
                return reading(type, channelIndex, new double[]{OBJ_VEHICLE});
            case WHEEL_SPEED:
                return reading(type, channelIndex,
                        new double[]{RPM_60KPH, RPM_60KPH, RPM_60KPH, RPM_60KPH});
            default:
                return null;
        }
    }

    /** Scenario 2: object appears suddenly at 8m — immediate hazard. */
    private SensorReading suddenObstacle(final SensorType type, final int channelIndex) {
        switch (type) {
            case RADAR:
            case LIDAR:
                return reading(type, channelIndex, new double[]{8.0, 60.0});
            case CAMERA:
                return reading(type, channelIndex, new double[]{OBJ_VEHICLE});
            case WHEEL_SPEED:
                return reading(type, channelIndex,
                        new double[]{RPM_60KPH, RPM_60KPH, RPM_60KPH, RPM_60KPH});
            default:
                return null;
        }
    }

    /**
     * Scenario 3: radar channel 0 dropped, lidar channel 1 dropped.
     * Tests single-sensor-failure tolerance (REQ-002, REQ-004).
     */
    private SensorReading sensorFault(final SensorType type, final int channelIndex) {
        if (type == SensorType.RADAR && channelIndex == 0) {
            return null; // radar channel 0 dropped
        }
        if (type == SensorType.LIDAR && channelIndex == 1) {
            return null; // lidar channel 1 dropped
        }
        return normalDriving(type, channelIndex);
    }

    /**
     * Scenario 4: radar and lidar disagree on distance.
     * Radar reports 15m, lidar reports 80m — tests validation conflict detection.
     */
    private SensorReading sensorDisagreement(final SensorType type, final int channelIndex) {
        switch (type) {
            case RADAR:
                return reading(type, channelIndex, new double[]{15.0, 30.0});
            case LIDAR:
                return reading(type, channelIndex, new double[]{80.0, 5.0});
            case CAMERA:
                return reading(type, channelIndex, new double[]{OBJ_VEHICLE});
            case WHEEL_SPEED:
                return reading(type, channelIndex,
                        new double[]{RPM_60KPH, RPM_60KPH, RPM_60KPH, RPM_60KPH});
            default:
                return null;
        }
    }

    /** Scenario 5: pedestrian detected at 20m, vehicle approaching at 60 km/h. */
    private SensorReading pedestrianDetected(final SensorType type, final int channelIndex) {
        switch (type) {
            case RADAR:
            case LIDAR:
                return reading(type, channelIndex, new double[]{20.0, 40.0});
            case CAMERA:
                return reading(type, channelIndex, new double[]{OBJ_PEDESTRIAN});
            case WHEEL_SPEED:
                return reading(type, channelIndex,
                        new double[]{RPM_60KPH, RPM_60KPH, RPM_60KPH, RPM_60KPH});
            default:
                return null;
        }
    }

    /** Scenario 6: high speed approach at 120 km/h, obstacle at 30m. */
    private SensorReading highSpeedApproach(final SensorType type, final int channelIndex) {
        switch (type) {
            case RADAR:
            case LIDAR:
                return reading(type, channelIndex, new double[]{30.0, 80.0});
            case CAMERA:
                return reading(type, channelIndex, new double[]{OBJ_VEHICLE});
            case WHEEL_SPEED:
                return reading(type, channelIndex,
                        new double[]{RPM_120KPH, RPM_120KPH, RPM_120KPH, RPM_120KPH});
            default:
                return null;
        }
    }

    /**
     * Convenience method to construct a SensorReading.
     *
     * @param type         sensor type
     * @param channelIndex channel index
     * @param values       data values
     * @return a new SensorReading with the current timestamp
     */
    private SensorReading reading(
            final SensorType type, final int channelIndex, final double[] values) {
        return new SensorReading(type, channelIndex, System.currentTimeMillis(), values);
    }

    /** @return current tick count, for test inspection */
    public long getTickCount() { return tickCount; }

    /** @return current scenario index, for test inspection */
    public int getCurrentScenario() {
        return (int) ((tickCount / TICKS_PER_SCENARIO) % SCENARIO_COUNT);
    }
}
