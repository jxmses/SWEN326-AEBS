package nz.ac.vuw.aebs.core.interfaces;

import nz.ac.vuw.aebs.core.sensor.SensorReading;
import nz.ac.vuw.aebs.core.sensor.SensorType;

/**
 * Interface implemented by the simulator (and real hardware drivers in deployment).
 * SensorInputManager calls this each tick to collect readings.
 * REQ-001, REQ-003, REQ-005
 */
public interface ISensorSource {

    /**
     * Returns the latest reading for the given sensor type and channel.
     *
     * @param type         the sensor type
     * @param channelIndex 0 or 1 (redundant channel)
     * @return the latest reading, or null if the channel is unavailable
     */
    SensorReading getLatestReading(SensorType type, int channelIndex);
}
