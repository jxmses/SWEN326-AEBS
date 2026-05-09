package nz.ac.vuw.aebs.core.sensor;

/**
 * A single timestamped reading from one sensor channel.
 * Immutable by design - Power of Ten Rule 6 (minimal scope, no shared mutable state).
 * REQ-001, REQ-003, REQ-005
 */
public final class SensorReading {

    /** Maximum number of data values a single reading can carry. Power of Ten Rule 3. */
    public static final int MAX_VALUES = 8;

    private final SensorType type;
    private final int channelIndex;
    private final long timestampMs;
    private final double[] values;
    private final int valueCount;

    /**
     * Constructs a sensor reading.
     *
     * @param type         the sensor type
     * @param channelIndex the redundant channel index (0 or 1)
     * @param timestampMs  monotonic timestamp in milliseconds
     * @param values       the data values (must not exceed MAX_VALUES)
     */
    public SensorReading(
            final SensorType type,
            final int channelIndex,
            final long timestampMs,
            final double[] values) {
        assert type != null : "SensorType must not be null";
        assert channelIndex >= 0 : "Channel index must be non-negative";
        assert timestampMs >= 0 : "Timestamp must be non-negative";
        assert values != null : "Values array must not be null";
        assert values.length <= MAX_VALUES : "Values exceed MAX_VALUES";

        this.type = type;
        this.channelIndex = channelIndex;
        this.timestampMs = timestampMs;
        // defensive copy - Power of Ten Rule 6
        this.valueCount = values.length;
        this.values = new double[MAX_VALUES];
        System.arraycopy(values, 0, this.values, 0, this.valueCount);

        assert this.valueCount >= 0 : "Post: valueCount invalid";
    }

    /** @return the sensor type */
    public SensorType getType() { return type; }

    /** @return the redundant channel index */
    public int getChannelIndex() { return channelIndex; }

    /** @return monotonic timestamp in milliseconds */
    public long getTimestampMs() { return timestampMs; }

    /** @return number of values in this reading */
    public int getValueCount() { return valueCount; }

    /**
     * Returns the value at the given index.
     *
     * @param index must be in range [0, valueCount)
     * @return the value
     */
    public double getValue(final int index) {
        assert index >= 0 && index < valueCount : "Index out of range";
        return values[index];
    }

    @Override
    public String toString() {
        return "SensorReading{type=" + type
                + ", ch=" + channelIndex
                + ", ts=" + timestampMs
                + ", values[0]=" + (valueCount > 0 ? values[0] : "n/a") + "}";
    }
}
