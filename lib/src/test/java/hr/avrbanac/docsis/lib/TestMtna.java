package hr.avrbanac.docsis.lib;

/**
 * Helper pojo wrapper class for the main tap nominal amplitude (MTNA) test: a pre-eq string generated with a known CM amplitude.
 */
public class TestMtna {
    private final String description;
    private final String preEqString;
    private final long expectedMtna;

    public TestMtna(
            final String description,
            final String preEqString,
            final long expectedMtna) {

        this.description = description;
        this.preEqString = preEqString;
        this.expectedMtna = expectedMtna;
    }

    /**
     * Returns stored description (used as assertion message).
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
     * Returns stored expected MTNA (the amplitude the string was generated with).
     * @return long expected MTNA
     */
    public long getExpectedMtna() {
        return expectedMtna;
    }
}
