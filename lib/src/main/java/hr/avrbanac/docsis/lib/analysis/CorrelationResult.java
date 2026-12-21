package hr.avrbanac.docsis.lib.analysis;

/**
 * Result of comparing the pre-equalizer responses of two CMs ({@link PreEqCorrelation#compare}): the match value in dB and the
 * resulting {@link CorrelationBond}.
 */
public class CorrelationResult {

    private final double match;
    private final CorrelationBond bond;

    /**
     * Creates correlation result.
     * @param match double match value in dB (main tap to other tap energy ratio of the quotient response)
     * @param weakThresholdDb double lowest match (dB) for a {@link CorrelationBond#WEAK} bond
     * @param strongThresholdDb double lowest match (dB) for a {@link CorrelationBond#STRONG} bond
     */
    public CorrelationResult(
            final double match,
            final double weakThresholdDb,
            final double strongThresholdDb) {

        this.match = match;
        if (match >= strongThresholdDb) {
            this.bond = CorrelationBond.STRONG;
        } else if (match >= weakThresholdDb) {
            this.bond = CorrelationBond.WEAK;
        } else {
            this.bond = CorrelationBond.NONE;
        }
    }

    /**
     * Returns the match value: the ratio (dB) of the main tap energy to the energy of all other taps of the impulse response of
     * H_A(f) / H_B(f). Identical responses give a single main tap (the value is then at the +100 dB limit); a difference of an echo
     * by Δ (relative to the main signal) gives about -20 log10 |Δ|.
     * @return double match in dB, limited to +-100 dB
     */
    public double getMatch() {
        return match;
    }

    /**
     * Returns the correlation bond derived from the match value and the thresholds.
     * @return {@link CorrelationBond} of the two CMs
     */
    public CorrelationBond getBond() {
        return bond;
    }

    @Override
    public String toString() {
        return "CorrelationResult{" +
                "match=" + match +
                ", bond=" + bond +
                '}';
    }
}
