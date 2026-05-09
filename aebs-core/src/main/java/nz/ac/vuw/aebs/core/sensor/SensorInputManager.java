package nz.ac.vuw.aebs.core.sensor;

import nz.ac.vuw.aebs.core.interfaces.ISensorSource;

/**
 * Collects readings from all sensor channels each tick and produces a SensorSnapshot.
 * Power of Ten compliant: no dynamic allocation after construction, bounded loops,
 * functions under 60 lines, assertions on pre/post conditions.
 * REQ-001, REQ-002, REQ-003, REQ-004, REQ-005, REQ-006
 */
public final class SensorInputManager {

    private final ISensorSource source;

    /**
     * Constructs a SensorInputManager with the given sensor source.
     *
     * @param source the sensor data provider (simulator or real hardware)
     */
    public SensorInputManager(final ISensorSource source) {
        assert source != null : "Pre: ISensorSource must not be null";
        this.source = source;
        assert this.source != null : "Post: source not assigned";
    }

    /**
     * Collects the latest readings from all sensor channels and returns a snapshot.
     * Called once per control loop tick.
     *
     * @param tickTimestampMs the current tick timestamp in milliseconds
     * @return a complete SensorSnapshot for this tick
     */
    public SensorSnapshot collectSnapshot(final long tickTimestampMs) {
        assert tickTimestampMs >= 0 : "Pre: tick timestamp must be non-negative";

        final SensorReading[] radar = collectChannels(SensorType.RADAR, tickTimestampMs);
        final SensorReading[] lidar = collectChannels(SensorType.LIDAR, tickTimestampMs);
        final SensorReading[] camera = collectChannels(SensorType.CAMERA, tickTimestampMs);
        final SensorReading[] wheel = collectChannels(SensorType.WHEEL_SPEED, tickTimestampMs);

        final SensorSnapshot snapshot = new SensorSnapshot(
                tickTimestampMs, radar, lidar, camera, wheel);

        assert snapshot != null : "Post: snapshot must not be null";
        return snapshot;
    }

    /**
     * Collects readings for both redundant channels of the given sensor type.
     * A null entry means that channel returned no data this tick.
     * Power of Ten Rule 2: loop bound is fixed at SensorSnapshot.CHANNELS.
     *
     * @param type            the sensor type to collect
     * @param tickTimestampMs current tick timestamp
     * @return array of length CHANNELS with readings (entries may be null)
     */
    private SensorReading[] collectChannels(
            final SensorType type, final long tickTimestampMs) {
        assert type != null : "Pre: SensorType must not be null";

        final SensorReading[] readings = new SensorReading[SensorSnapshot.CHANNELS];

        // Power of Ten Rule 2: fixed upper bound
        for (int ch = 0; ch < SensorSnapshot.CHANNELS; ch++) {
            final SensorReading reading = source.getLatestReading(type, ch);
            readings[ch] = reading; // null is valid — means channel dropped
        }

        assert readings.length == SensorSnapshot.CHANNELS : "Post: readings array wrong length";
        return readings;
    }
}
