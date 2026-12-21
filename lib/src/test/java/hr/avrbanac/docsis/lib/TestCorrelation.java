package hr.avrbanac.docsis.lib;

import hr.avrbanac.docsis.lib.analysis.CorrelationBond;

/**
 * Helper pojo wrapper class for the CM response matching test: two pre-eq strings, the number of zeroed close-in taps, the expected
 * correlation bond and (optionally) the expected match value with its tolerance.
 */
public class TestCorrelation {
    private final String description;
    private final String preEqStringA;
    private final String preEqStringB;
    private final int closeInTaps;
    private final CorrelationBond expectedBond;
    private final Double expectedMatch;
    private final double tolerance;

    public TestCorrelation(
            final String description,
            final String preEqStringA,
            final String preEqStringB,
            final int closeInTaps,
            final CorrelationBond expectedBond,
            final Double expectedMatch,
            final double tolerance) {

        this.description = description;
        this.preEqStringA = preEqStringA;
        this.preEqStringB = preEqStringB;
        this.closeInTaps = closeInTaps;
        this.expectedBond = expectedBond;
        this.expectedMatch = expectedMatch;
        this.tolerance = tolerance;
    }

    /**
     * Returns stored pre-eq string of CM A.
     * @return {@link String} pre-eq string
     */
    public String getPreEqStringA() {
        return preEqStringA;
    }

    /**
     * Returns stored pre-eq string of CM B.
     * @return {@link String} pre-eq string
     */
    public String getPreEqStringB() {
        return preEqStringB;
    }

    /**
     * Returns stored number of close-in taps zeroed on each side of the main tap.
     * @return int close-in taps
     */
    public int getCloseInTaps() {
        return closeInTaps;
    }

    /**
     * Returns stored expected correlation bond.
     * @return {@link CorrelationBond} expected bond
     */
    public CorrelationBond getExpectedBond() {
        return expectedBond;
    }

    /**
     * Returns stored expected match value in dB, or null if only the bond is checked.
     * @return {@link Double} expected match
     */
    public Double getExpectedMatch() {
        return expectedMatch;
    }

    /**
     * Returns stored tolerance of the match value in dB.
     * @return double tolerance
     */
    public double getTolerance() {
        return tolerance;
    }

    @Override
    public String toString() {
        return description;
    }
}
