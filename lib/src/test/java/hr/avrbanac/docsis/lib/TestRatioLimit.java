package hr.avrbanac.docsis.lib;

/**
 * Helper pojo wrapper class for dB ratio metric edge cases (zero energy on one or both sides of a ratio). Expected values that are
 * {@code null} are only checked for being finite.
 */
public class TestRatioLimit {
    private final String description;
    private final String preEqString;
    private final Double expectedPPESR;
    private final Double expectedPreMTTER;
    private final Double expectedPPTSR;

    public TestRatioLimit(
            final String description,
            final String preEqString,
            final Double expectedPPESR,
            final Double expectedPreMTTER,
            final Double expectedPPTSR) {

        this.description = description;
        this.preEqString = preEqString;
        this.expectedPPESR = expectedPPESR;
        this.expectedPreMTTER = expectedPreMTTER;
        this.expectedPPTSR = expectedPPTSR;
    }

    /**
     * Returns stored description of the edge case (used as assertion message).
     * @return {@link String} description
     */
    public String getDescription() {
        return description;
    }

    /**
     * Returns stored pre-eq string.
     * @return {@link String} pre-eq string
     */
    public String getPreEqString() {
        return preEqString;
    }

    /**
     * Returns stored expected PPESR in dB, or null if only finiteness is checked.
     * @return {@link Double} expected PPESR
     */
    public Double getExpectedPPESR() {
        return expectedPPESR;
    }

    /**
     * Returns stored expected PreMTTER in dB, or null if only finiteness is checked.
     * @return {@link Double} expected PreMTTER
     */
    public Double getExpectedPreMTTER() {
        return expectedPreMTTER;
    }

    /**
     * Returns stored expected PPTSR in dB, or null if only finiteness is checked.
     * @return {@link Double} expected PPTSR
     */
    public Double getExpectedPPTSR() {
        return expectedPPTSR;
    }
}
