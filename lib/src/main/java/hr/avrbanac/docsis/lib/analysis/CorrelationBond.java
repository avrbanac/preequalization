package hr.avrbanac.docsis.lib.analysis;

/**
 * Strength of the match between the pre-equalizer responses of two CMs ({@link PreEqCorrelation#compare}), from the match value in dB
 * and two thresholds (defaults {@link PreEqCorrelation#DEFAULT_WEAK_THRESHOLD_DB} and {@link PreEqCorrelation#DEFAULT_STRONG_THRESHOLD_DB}).
 */
public enum CorrelationBond {
    /**
     * No match: the match value is below the weak threshold (default 18 dB).
     */
    NONE    (-1),

    /**
     * Weak match: at least the weak threshold (default 18 dB, "good match" in CM-GL-PNMP-V03 Table 21), below the strong one.
     */
    WEAK    (0),

    /**
     * Strong match: at least the strong threshold (default 25 dB, CM-GL-PNMP-V03 6.7.6.2); likely the same impairment.
     */
    STRONG  (1);

    private final int numValue;

    CorrelationBond(final int numValue) {
        this.numValue = numValue;
    }

    /**
     * Returns numeric value of the correlation bond strength.
     * @return int value of the correlation bond
     */
    public int getNumValue() {
        return numValue;
    }
}
