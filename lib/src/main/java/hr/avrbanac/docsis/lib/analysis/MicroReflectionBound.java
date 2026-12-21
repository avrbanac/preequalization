package hr.avrbanac.docsis.lib.analysis;

/**
 * Upstream micro-reflection (single echo) limits the DOCSIS cable plant is designed for, from CM-SP-PHYv3.0 Table 5-2 "Assumed Upstream
 * RF Channel Transmission Characteristics":
 * <ul>
 *     <li>-10 dBc for echo delays up to 0.5 &micro;s</li>
 *     <li>-20 dBc for echo delays up to 1.0 &micro;s</li>
 *     <li>-30 dBc for longer echo delays</li>
 * </ul>
 * <p>
 * The limit depends on the echo delay in time, not on the tap number: one tap (symbol period T) is 195 ns in a 6.4 MHz channel and
 * 391 ns in a 3.2 MHz channel, so the same tap is a different delay (and distance) per channel width. An echo stronger than the bound
 * for its delay exceeds what the plant is assumed to deliver. This is a plant design assumption, independent of the CableLabs PNM
 * severity thresholds ({@link MicroReflectionSeverity}).
 * </p>
 */
public enum MicroReflectionBound {

    /**
     * Echo delay up to and including 0.5 &micro;s: -10 dBc.
     */
    UP_TO_0_5_US(500d, -10d),

    /**
     * Echo delay above 0.5 &micro;s, up to and including 1.0 &micro;s: -20 dBc.
     */
    UP_TO_1_0_US(1000d, -20d),

    /**
     * Echo delay above 1.0 &micro;s: -30 dBc.
     */
    ABOVE_1_0_US(Double.POSITIVE_INFINITY, -30d);

    private final double maxDelayNs;
    private final double levelDbc;

    MicroReflectionBound(
            final double maxDelayNs,
            final double levelDbc) {

        this.maxDelayNs = maxDelayNs;
        this.levelDbc = levelDbc;
    }

    /**
     * Returns the bound that applies to an echo of the given delay.
     * @param delayNs double echo delay in nanoseconds (not negative)
     * @return {@link MicroReflectionBound} for that delay
     */
    public static MicroReflectionBound forDelayNs(final double delayNs) {
        for (MicroReflectionBound bound : values()) {
            if (delayNs <= bound.maxDelayNs) {
                return bound;
            }
        }

        return ABOVE_1_0_US;
    }

    /**
     * Returns the bound that applies to an echo delayed by the given number of symbol periods in the given channel.
     * @param delayT double echo delay in symbol periods (T)
     * @param channelWidth {@link ChannelWidth} providing the symbol rate
     * @return {@link MicroReflectionBound} for that delay
     */
    public static MicroReflectionBound forDelay(
            final double delayT,
            final ChannelWidth channelWidth) {

        return forDelayNs(delayT * 1000d / channelWidth.getSymRate());
    }

    /**
     * Returns the largest echo delay (ns) this bound applies to.
     * @return double maximum delay in ns ({@link Double#POSITIVE_INFINITY} for the last bound)
     */
    public double getMaxDelayNs() {
        return maxDelayNs;
    }

    /**
     * Returns the maximum single-echo level (dBc) the plant is assumed to deliver for delays covered by this bound.
     * @return double level in dBc
     */
    public double getLevelDbc() {
        return levelDbc;
    }

    /**
     * Returns whether an echo of the given level stays within this bound (level &lt;= bound).
     * @param echoLevelDbc double echo level relative to the main signal in dBc
     * @return boolean true if the echo is not stronger than the bound
     */
    public boolean isWithin(final double echoLevelDbc) {
        return echoLevelDbc <= levelDbc;
    }
}
