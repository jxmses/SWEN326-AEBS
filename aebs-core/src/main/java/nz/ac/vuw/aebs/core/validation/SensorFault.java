package nz.ac.vuw.aebs.core.validation;

/**
 * Enumerates the fault types that SensorValidator can detect.
 * REQ-007
 */
public enum SensorFault {
    /** No update received within the expected staleness window. */
    STALE_DATA,
    /** Sensor value is outside the valid physical range. */
    RANGE_VIOLATION,
    /** Two redundant channels disagree beyond the tolerance threshold. */
    SENSOR_DISAGREEMENT,
    /** Wheel speed channels disagree beyond 5% tolerance. */
    WHEEL_SPEED_DISAGREEMENT,
    /** Both channels for a sensor type are null (complete dropout). */
    CHANNEL_DROPOUT
}
