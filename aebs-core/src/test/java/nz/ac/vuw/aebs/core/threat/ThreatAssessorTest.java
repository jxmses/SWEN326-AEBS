package nz.ac.vuw.aebs.core.threat;

import nz.ac.vuw.aebs.core.iface.SensitivityConfig;
import nz.ac.vuw.aebs.core.sensor.SensorReading;
import nz.ac.vuw.aebs.core.sensor.SensorSnapshot;
import nz.ac.vuw.aebs.core.sensor.SensorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** UT-014, UT-015, UT-016, UT-022, UT-023 — REQ-008, REQ-012 */
class ThreatAssessorTest {

    private ThreatAssessor assessor;
    private SensitivityConfig defaultConfig;

    @BeforeEach
    void setUp() {
        assessor = new ThreatAssessor();
        defaultConfig = new SensitivityConfig();
    }

    private SensorSnapshot snapshotWithRadar(final double distM, final double speedKph) {
        final SensorReading r = new SensorReading(SensorType.RADAR, 0, 1000L,
                new double[]{distM, speedKph});
        return new SensorSnapshot(1000L,
                new SensorReading[]{r, r},
                new SensorReading[]{null, null},
                new SensorReading[]{null, null},
                new SensorReading[]{null, null});
    }

    @Test
    void ttcOf5SecondsMeansNoThreat() {
        // UT-014 — REQ-008: TTC=5s → NONE
        // dist=100m, speed=72km/h → TTC = 100/(72/3.6) = 5s
        final double ttc = assessor.computeTTC(100.0, 72.0);
        assertEquals(5.0, ttc, 0.01);
        final ThreatResult result = assessor.assess(snapshotWithRadar(100.0, 72.0), defaultConfig);
        assertEquals(ThreatLevel.NONE, result.getThreatLevel());
    }

    @Test
    void ttcOf2SecondsMeansWarning() {
        // UT-015 — REQ-008: TTC=2s → WARNING
        // dist=40m, speed=72km/h → TTC = 40/20 = 2s
        final ThreatResult result = assessor.assess(snapshotWithRadar(40.0, 72.0), defaultConfig);
        assertEquals(ThreatLevel.WARNING, result.getThreatLevel());
    }

    @Test
    void ttcOf1SecondMeansEmergency() {
        // UT-016 — REQ-008: TTC=1s → EMERGENCY
        // dist=20m, speed=72km/h → TTC = 20/20 = 1s
        final ThreatResult result = assessor.assess(snapshotWithRadar(20.0, 72.0), defaultConfig);
        assertEquals(ThreatLevel.EMERGENCY, result.getThreatLevel());
    }

    @Test
    void warningThreatMapsToMediumBrakingLevel() {
        // UT-022 — REQ-012
        final ThreatResult result = assessor.assess(snapshotWithRadar(40.0, 72.0), defaultConfig);
        assertEquals(ThreatLevel.WARNING, result.getThreatLevel());
        assertEquals(BrakingLevel.MEDIUM, result.getBrakingLevel());
    }

    @Test
    void emergencyThreatMapsToHighBrakingLevel() {
        // UT-023 — REQ-012
        final ThreatResult result = assessor.assess(snapshotWithRadar(20.0, 72.0), defaultConfig);
        assertEquals(ThreatLevel.EMERGENCY, result.getThreatLevel());
        assertEquals(BrakingLevel.HIGH, result.getBrakingLevel());
    }

    @Test
    void nonClosingObjectProducesInfiniteTtc() {
        // REQ-008: object not closing → no threat
        final double ttc = assessor.computeTTC(50.0, 0.0);
        assertEquals(ThreatAssessor.TTC_INFINITE, ttc);
    }

    @Test
    void customSensitivityShiftsWarningThreshold() {
        // UT-029 related — REQ-017: sensitivity set to 4s
        final SensitivityConfig highSensitivity = new SensitivityConfig(4.0);
        // TTC=3.5s — would be NONE at default(3s), WARNING at 4s threshold
        // dist=70m, speed=72km/h → TTC = 70/20 = 3.5s
        final ThreatResult result = assessor.assess(snapshotWithRadar(70.0, 72.0), highSensitivity);
        assertEquals(ThreatLevel.WARNING, result.getThreatLevel());
    }
}
