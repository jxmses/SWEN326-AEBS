package nz.ac.vuw.aebs.core.validation;

import nz.ac.vuw.aebs.core.sensor.SensorType;

/**
 * The result of validating a SensorSnapshot.
 * Immutable. FaultManager reads this to determine system mode transitions.
 * Power of Ten Rule 3: fixed-size fault arrays, no dynamic allocation.
 * REQ-007
 */
public final class ValidationReport {

    /** Maximum number of faults recordable in one validation pass. */
    public static final int MAX_FAULTS = 16;

    private final SensorFault[] faults;
    private final SensorType[] faultSensors;
    private final int faultCount;
    private final boolean radarAvailable;
    private final boolean lidarAvailable;
    private final boolean cameraAvailable;
    private final boolean wheelSpeedAvailable;

    /**
     * Constructs a validation report.
     *
     * @param faults              faults detected (up to MAX_FAULTS)
     * @param faultSensors        corresponding sensor type for each fault
     * @param faultCount          number of faults recorded
     * @param radarAvailable      true if at least one radar channel is valid
     * @param lidarAvailable      true if at least one lidar channel is valid
     * @param cameraAvailable     true if at least one camera channel is valid
     * @param wheelSpeedAvailable true if at least one wheel speed channel is valid
     */
    public ValidationReport(
            final SensorFault[] faults,
            final SensorType[] faultSensors,
            final int faultCount,
            final boolean radarAvailable,
            final boolean lidarAvailable,
            final boolean cameraAvailable,
            final boolean wheelSpeedAvailable) {
        assert faults != null && faults.length == MAX_FAULTS : "Pre: faults array invalid";
        assert faultSensors != null && faultSensors.length == MAX_FAULTS : "Pre: faultSensors array invalid";
        assert faultCount >= 0 && faultCount <= MAX_FAULTS : "Pre: faultCount out of range";

        this.faults = new SensorFault[MAX_FAULTS];
        this.faultSensors = new SensorType[MAX_FAULTS];
        System.arraycopy(faults, 0, this.faults, 0, MAX_FAULTS);
        System.arraycopy(faultSensors, 0, this.faultSensors, 0, MAX_FAULTS);
        this.faultCount = faultCount;
        this.radarAvailable = radarAvailable;
        this.lidarAvailable = lidarAvailable;
        this.cameraAvailable = cameraAvailable;
        this.wheelSpeedAvailable = wheelSpeedAvailable;

        assert this.faultCount == faultCount : "Post: faultCount mismatch";
    }

    /** @return number of faults detected */
    public int getFaultCount() { return faultCount; }

    /** @return true if any faults were detected */
    public boolean hasFaults() { return faultCount > 0; }

    /** @return true if at least one radar channel is valid */
    public boolean isRadarAvailable() { return radarAvailable; }

    /** @return true if at least one lidar channel is valid */
    public boolean isLidarAvailable() { return lidarAvailable; }

    /** @return true if at least one camera channel is valid */
    public boolean isCameraAvailable() { return cameraAvailable; }

    /** @return true if at least one wheel speed channel is valid */
    public boolean isWheelSpeedAvailable() { return wheelSpeedAvailable; }

    /**
     * Returns the fault at the given index.
     *
     * @param index must be in [0, faultCount)
     * @return the fault
     */
    public SensorFault getFault(final int index) {
        assert index >= 0 && index < faultCount : "Pre: index out of range";
        return faults[index];
    }

    /**
     * Returns the sensor type associated with the fault at the given index.
     *
     * @param index must be in [0, faultCount)
     * @return the sensor type
     */
    public SensorType getFaultSensor(final int index) {
        assert index >= 0 && index < faultCount : "Pre: index out of range";
        return faultSensors[index];
    }

    /**
     * Returns true if a specific fault type exists for a specific sensor type.
     *
     * @param fault  the fault type to search for
     * @param sensor the sensor type to match
     * @return true if found
     */
    public boolean hasFaultFor(final SensorFault fault, final SensorType sensor) {
        assert fault != null : "Pre: fault must not be null";
        assert sensor != null : "Pre: sensor must not be null";

        // Power of Ten Rule 2: bounded loop
        for (int i = 0; i < faultCount; i++) {
            if (faults[i] == fault && faultSensors[i] == sensor) {
                return true;
            }
        }
        return false;
    }
}
