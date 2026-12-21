package hr.avrbanac.docsis.lib;

import hr.avrbanac.docsis.lib.analysis.ChannelWidth;
import hr.avrbanac.docsis.lib.analysis.MicroReflectionBound;

/**
 * Helper pojo wrapper class for the DOCSIS PHY micro-reflection bound test: a generated echo (delay, level) in a channel, with the
 * bound that must apply to it and whether the echo must be within that bound.
 */
public class TestPhyBound {
    private final TestEcho echo;
    private final ChannelWidth channelWidth;
    private final MicroReflectionBound expectedBound;
    private final boolean expectedWithin;

    public TestPhyBound(
            final TestEcho echo,
            final ChannelWidth channelWidth,
            final MicroReflectionBound expectedBound,
            final boolean expectedWithin) {

        this.echo = echo;
        this.channelWidth = channelWidth;
        this.expectedBound = expectedBound;
        this.expectedWithin = expectedWithin;
    }

    /**
     * Returns stored generated echo.
     * @return {@link TestEcho} echo
     */
    public TestEcho getEcho() {
        return echo;
    }

    /**
     * Returns stored channel width.
     * @return {@link ChannelWidth} channel width
     */
    public ChannelWidth getChannelWidth() {
        return channelWidth;
    }

    /**
     * Returns stored expected PHY bound for the echo delay.
     * @return {@link MicroReflectionBound} expected bound
     */
    public MicroReflectionBound getExpectedBound() {
        return expectedBound;
    }

    /**
     * Returns whether the echo is expected to be within the bound.
     * @return boolean true if within
     */
    public boolean isExpectedWithin() {
        return expectedWithin;
    }

    @Override
    public String toString() {
        return echo + " in " + channelWidth;
    }
}
