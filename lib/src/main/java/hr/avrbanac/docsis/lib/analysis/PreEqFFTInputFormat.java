package hr.avrbanac.docsis.lib.analysis;

/**
 * Layout of the 24 complex taps in the (zero-padded) FFT input array used to calculate the ICFR (In Channel Frequency Response).
 * <p>
 * Moving the taps within the FFT input only shifts them in time, which multiplies the response by a linear phase term. Both layouts
 * therefore give <strong>the same ICFR magnitude</strong>; the complex response differs only in that linear phase (it is referenced to
 * a different time origin). This is verified by a test for main taps 6, 8 and 13, for the default and a zero-padded FFT size.
 * </p>
 * <p>
 * The FFT output is always rotated by half its size (the two halves are swapped, like an "fftshift") so that the channel center
 * frequency is in the middle of the output and the points run from the lower to the upper channel edge.
 * </p>
 * <p>
 * History: before v0.5.1 {@link #MAIN_TAP_MIDDLE} mapped the taps correctly only for main tap 8 with 32 points, and its output was not
 * rotated. That is why its output looked "mixed up" and the default became {@link #FIRST_TAP_FIRST_POINT}.
 * </p>
 */
public enum PreEqFFTInputFormat {
    /**
     * Layout from CableLabs CM-GL-PNMP-V03 section 6.5.2: tap 1 at input (size / 2 - main tap index), so the main tap is at input size / 2
     * (1-based); for 32 points and main tap 8: inputs 1-8 zero, taps 1-24 at inputs 9-32, main tap at input 16. Other inputs are zero.
     */
    MAIN_TAP_MIDDLE (2),

    /**
     * Default layout: tap 1 at input 1 (array index 0), followed by the other taps; the remaining inputs are zero.
     */
    FIRST_TAP_FIRST_POINT (2);

    private final int rotationFactor;

    PreEqFFTInputFormat(final int rotationFactor) {
        this.rotationFactor = rotationFactor;
    }

    /**
     * Returns the FFT output rotation factor: the output is rotated by (size / rotation factor) points. Both layouts use 2 (swap of the
     * two halves, channel center in the middle of the output).
     * @return int rotation factor
     */
    public int getRotationFactor() {
        return rotationFactor;
    }
}
