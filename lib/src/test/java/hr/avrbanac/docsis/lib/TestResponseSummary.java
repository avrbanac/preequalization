package hr.avrbanac.docsis.lib;

import hr.avrbanac.docsis.lib.analysis.ChannelWidth;
import hr.avrbanac.docsis.lib.analysis.PreEqResponseSummary;

import java.util.function.ToDoubleFunction;

/**
 * Helper pojo wrapper class for the equalizer response summary test: one value of the summary of a generated channel, with its expected
 * (closed-form) value and an absolute tolerance.
 */
public class TestResponseSummary {
    private final String description;
    private final String preEqString;
    private final ChannelWidth channelWidth;
    private final String valueName;
    private final ToDoubleFunction<PreEqResponseSummary> value;
    private final double expected;
    private final double tolerance;

    public TestResponseSummary(
            final String description,
            final String preEqString,
            final ChannelWidth channelWidth,
            final String valueName,
            final ToDoubleFunction<PreEqResponseSummary> value,
            final double expected,
            final double tolerance) {

        this.description = description;
        this.preEqString = preEqString;
        this.channelWidth = channelWidth;
        this.valueName = valueName;
        this.value = value;
        this.expected = expected;
        this.tolerance = tolerance;
    }

    /**
     * Returns stored pre-eq string.
     * @return {@link String} pre-eq string
     */
    public String getPreEqString() {
        return preEqString;
    }

    /**
     * Returns stored channel width.
     * @return {@link ChannelWidth} channel width
     */
    public ChannelWidth getChannelWidth() {
        return channelWidth;
    }

    /**
     * Returns the checked value of the given summary.
     * @param summary {@link PreEqResponseSummary} calculated summary
     * @return double checked value
     */
    public double valueOf(final PreEqResponseSummary summary) {
        return value.applyAsDouble(summary);
    }

    /**
     * Returns stored expected value.
     * @return double expected value
     */
    public double getExpected() {
        return expected;
    }

    /**
     * Returns stored absolute tolerance.
     * @return double tolerance
     */
    public double getTolerance() {
        return tolerance;
    }

    @Override
    public String toString() {
        return description + " in " + channelWidth + ": " + valueName;
    }
}
