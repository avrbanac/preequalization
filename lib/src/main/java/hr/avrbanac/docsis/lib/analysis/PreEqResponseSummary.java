package hr.avrbanac.docsis.lib.analysis;

/**
 * Summary of the pre-equalizer frequency response: amplitude and group delay, each as mean, slope and ripple (peak-to-peak and RMS).
 * These are the pre-equalization summary values DOCSIS 3.1 defines for the PNM MIB (CM-GL-PNM-3.1-V02 section 6.2.2: amplitude
 * ripple peak-to-peak / RMS, amplitude slope, amplitude mean, group delay ripple peak-to-peak / RMS, group delay slope, group delay
 * mean), applied here to the DOCSIS 3.0 24-tap equalizer.
 * <ul>
 *     <li>The response is computed with the main tap at time 0, so the group delay is the delay the equalizer adds relative to the main
 *     path (a pure main tap gives 0 ns).</li>
 *     <li>Group delay = -d(phase) / (2 pi df).</li>
 *     <li>Slope = linear least-squares fit over frequency; ripple = deviation from that fit ("tilt removed"), as peak-to-peak and RMS.</li>
 *     <li>Only the flat part of the band is used, |f| &lt;= (1 - roll-off) / 2 * symbol rate: closer to the band edges the sampled
 *     roll-off aliases and the response is not representative.</li>
 * </ul>
 * <p>
 * These values describe the <strong>equalizer</strong> (the CM's pre-distortion). The channel it compensates is approximately the
 * inverse: amplitude and group delay of the channel have the opposite sign (ripples are the same size). For example, group delay rising
 * toward the band edge in the plant (CM-GL-PNMP-V03 6.3.12, Figure 15) shows as a negative equalizer group delay slope.
 * </p>
 */
public class PreEqResponseSummary {

    private final double amplitudeMean;
    private final double amplitudeSlope;
    private final double amplitudeRipplePeakToPeak;
    private final double amplitudeRippleRms;
    private final double groupDelayMean;
    private final double groupDelaySlope;
    private final double groupDelayRipplePeakToPeak;
    private final double groupDelayRippleRms;

    /**
     * Creates the summary from evenly or unevenly spaced response points of the analysed band.
     * @param frequencies double array of frequencies in MHz (offset from the channel center)
     * @param amplitudes double array of response magnitudes in dB
     * @param groupDelays double array of group delays in ns
     */
    public PreEqResponseSummary(
            final double[] frequencies,
            final double[] amplitudes,
            final double[] groupDelays) {

        double[] amplitudeFit = summarize(frequencies, amplitudes);
        double[] groupDelayFit = summarize(frequencies, groupDelays);
        this.amplitudeMean = amplitudeFit[0];
        this.amplitudeSlope = amplitudeFit[1];
        this.amplitudeRipplePeakToPeak = amplitudeFit[2];
        this.amplitudeRippleRms = amplitudeFit[3];
        this.groupDelayMean = groupDelayFit[0];
        this.groupDelaySlope = groupDelayFit[1];
        this.groupDelayRipplePeakToPeak = groupDelayFit[2];
        this.groupDelayRippleRms = groupDelayFit[3];
    }

    /**
     * Mean, least-squares slope, and peak-to-peak / RMS of the residual after removing the fitted line.
     */
    private static double[] summarize(
            final double[] x,
            final double[] y) {

        int n = x.length;
        double sx = 0d;
        double sy = 0d;
        double sxx = 0d;
        double sxy = 0d;
        for (int i = 0; i < n; i++) {
            sx += x[i];
            sy += y[i];
            sxx += x[i] * x[i];
            sxy += x[i] * y[i];
        }
        double slope = (n * sxy - sx * sy) / (n * sxx - sx * sx);
        double intercept = (sy - slope * sx) / n;

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        double sumSquares = 0d;
        for (int i = 0; i < n; i++) {
            double residual = y[i] - (intercept + slope * x[i]);
            min = Math.min(min, residual);
            max = Math.max(max, residual);
            sumSquares += residual * residual;
        }

        return new double[]{sy / n, slope, max - min, Math.sqrt(sumSquares / n)};
    }

    /**
     * Returns the mean of the response magnitude.
     * @return double amplitude mean in dB
     */
    public double getAmplitudeMean() {
        return amplitudeMean;
    }

    /**
     * Returns the amplitude slope (least-squares fit, in-channel tilt).
     * @return double amplitude slope in dB/MHz
     */
    public double getAmplitudeSlope() {
        return amplitudeSlope;
    }

    /**
     * Returns the peak-to-peak amplitude ripple (slope removed).
     * @return double amplitude ripple peak-to-peak in dB
     */
    public double getAmplitudeRipplePeakToPeak() {
        return amplitudeRipplePeakToPeak;
    }

    /**
     * Returns the RMS amplitude ripple (slope removed).
     * @return double amplitude ripple RMS in dB
     */
    public double getAmplitudeRippleRms() {
        return amplitudeRippleRms;
    }

    /**
     * Returns the mean group delay (relative to the main tap).
     * @return double group delay mean in ns
     */
    public double getGroupDelayMean() {
        return groupDelayMean;
    }

    /**
     * Returns the group delay slope (least-squares fit).
     * @return double group delay slope in ns/MHz
     */
    public double getGroupDelaySlope() {
        return groupDelaySlope;
    }

    /**
     * Returns the peak-to-peak group delay ripple (slope removed).
     * @return double group delay ripple peak-to-peak in ns
     */
    public double getGroupDelayRipplePeakToPeak() {
        return groupDelayRipplePeakToPeak;
    }

    /**
     * Returns the RMS group delay ripple (slope removed).
     * @return double group delay ripple RMS in ns
     */
    public double getGroupDelayRippleRms() {
        return groupDelayRippleRms;
    }

    @Override
    public String toString() {
        return "PreEqResponseSummary{" +
                "amplitudeMean=" + amplitudeMean +
                ", amplitudeSlope=" + amplitudeSlope +
                ", amplitudeRipplePeakToPeak=" + amplitudeRipplePeakToPeak +
                ", amplitudeRippleRms=" + amplitudeRippleRms +
                ", groupDelayMean=" + groupDelayMean +
                ", groupDelaySlope=" + groupDelaySlope +
                ", groupDelayRipplePeakToPeak=" + groupDelayRipplePeakToPeak +
                ", groupDelayRippleRms=" + groupDelayRippleRms +
                '}';
    }
}
