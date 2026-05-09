package nz.ac.vuw.aebs.core.sensor;

/**
 * A complete snapshot of all sensor readings collected in one control loop tick.
 * Passed immutably through the pipeline: validate -> assess -> brake.
 * Power of Ten Rule 3: all arrays pre-sized, no dynamic allocation.
 * REQ-001 through REQ-006
 */
public final class SensorSnapshot {

    /** Number of redundant channels per sensor type. REQ-002, REQ-004, REQ-006. */
    public static final int CHANNELS = 2;

    /** Number of wheels monitored. REQ-005. */
    public static final int WHEEL_COUNT = 4;

    private final long tickTimestampMs;

    // Radar: channel 0 and 1 — values[0]=distance(m), values[1]=relSpeed(km/h)
    private final SensorReading[] radarReadings;

    // Lidar: channel 0 and 1 — values[0]=distance(m), values[1]=relSpeed(km/h)
    private final SensorReading[] lidarReadings;

    // Camera: channel 0 and 1 — values[0]=objectClass (0=none,1=vehicle,2=pedestrian,3=cyclist)
    private final SensorReading[] cameraReadings;

    // Wheel speed: channel 0 and 1, each with 4 wheel RPM values
    private final SensorReading[] wheelSpeedReadings;

    /**
     * Constructs a snapshot. Null readings indicate a dropped sensor channel.
     *
     * @param tickTimestampMs    the tick timestamp
     * @param radarReadings      array of length CHANNELS (entries may be null)
     * @param lidarReadings      array of length CHANNELS (entries may be null)
     * @param cameraReadings     array of length CHANNELS (entries may be null)
     * @param wheelSpeedReadings array of length CHANNELS (entries may be null)
     */
    public SensorSnapshot(
            final long tickTimestampMs,
            final SensorReading[] radarReadings,
            final SensorReading[] lidarReadings,
            final SensorReading[] cameraReadings,
            final SensorReading[] wheelSpeedReadings) {
        assert tickTimestampMs >= 0 : "Tick timestamp must be non-negative";
        assert radarReadings != null && radarReadings.length == CHANNELS : "Radar array invalid";
        assert lidarReadings != null && lidarReadings.length == CHANNELS : "Lidar array invalid";
        assert cameraReadings != null && cameraReadings.length == CHANNELS : "Camera array invalid";
        assert wheelSpeedReadings != null && wheelSpeedReadings.length == CHANNELS : "Wheel array invalid";

        this.tickTimestampMs = tickTimestampMs;
        this.radarReadings = new SensorReading[CHANNELS];
        this.lidarReadings = new SensorReading[CHANNELS];
        this.cameraReadings = new SensorReading[CHANNELS];
        this.wheelSpeedReadings = new SensorReading[CHANNELS];

        System.arraycopy(radarReadings, 0, this.radarReadings, 0, CHANNELS);
        System.arraycopy(lidarReadings, 0, this.lidarReadings, 0, CHANNELS);
        System.arraycopy(cameraReadings, 0, this.cameraReadings, 0, CHANNELS);
        System.arraycopy(wheelSpeedReadings, 0, this.wheelSpeedReadings, 0, CHANNELS);

        assert this.radarReadings.length == CHANNELS : "Post: radar copy failed";
    }

    /** @return tick timestamp in milliseconds */
    public long getTickTimestampMs() { return tickTimestampMs; }

    /**
     * Returns radar reading for the given channel.
     * @param channel 0 or 1
     * @return reading, or null if channel dropped
     */
    public SensorReading getRadar(final int channel) {
        assert channel >= 0 && channel < CHANNELS : "Invalid channel";
        return radarReadings[channel];
    }

    /**
     * Returns lidar reading for the given channel.
     * @param channel 0 or 1
     * @return reading, or null if channel dropped
     */
    public SensorReading getLidar(final int channel) {
        assert channel >= 0 && channel < CHANNELS : "Invalid channel";
        return lidarReadings[channel];
    }

    /**
     * Returns camera reading for the given channel.
     * @param channel 0 or 1
     * @return reading, or null if channel dropped
     */
    public SensorReading getCamera(final int channel) {
        assert channel >= 0 && channel < CHANNELS : "Invalid channel";
        return cameraReadings[channel];
    }

    /**
     * Returns wheel speed reading for the given channel.
     * @param channel 0 or 1
     * @return reading, or null if channel dropped
     */
    public SensorReading getWheelSpeed(final int channel) {
        assert channel >= 0 && channel < CHANNELS : "Invalid channel";
        return wheelSpeedReadings[channel];
    }

    /**
     * Computes average vehicle speed in km/h from wheel speed channel 0.
     * Falls back to channel 1 if channel 0 is null. Returns 0 if both null.
     * REQ-005
     *
     * @return vehicle speed in km/h
     */
    public double getVehicleSpeedKph() {
        final SensorReading ws = wheelSpeedReadings[0] != null
                ? wheelSpeedReadings[0]
                : wheelSpeedReadings[1];
        if (ws == null) { return 0.0; }

        double sum = 0.0;
        final int count = Math.min(ws.getValueCount(), WHEEL_COUNT);
        assert count > 0 : "Pre: wheel speed reading must have values";

        // Power of Ten Rule 2: bounded loop
        for (int i = 0; i < count; i++) {
            sum += ws.getValue(i);
        }
        // Convert RPM to km/h: assuming 0.3m wheel radius
        // circumference = 2 * pi * 0.3 = 1.885m; km/h = RPM * 1.885 * 60 / 1000
        final double kph = (sum / count) * 1.885 * 60.0 / 1000.0;

        assert kph >= 0.0 : "Post: speed must be non-negative";
        return kph;
    }
}
