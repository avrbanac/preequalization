package hr.avrbanac.docsis.lib.analysis;

import hr.avrbanac.docsis.lib.PreEqException;
import hr.avrbanac.docsis.lib.struct.Coefficient;
import hr.avrbanac.docsis.lib.struct.PreEqData;
import hr.avrbanac.docsis.lib.util.MathUtility;
import org.apache.commons.math3.complex.Complex;
import org.apache.commons.math3.transform.DftNormalization;
import org.apache.commons.math3.transform.FastFourierTransformer;
import org.apache.commons.math3.transform.TransformType;

import java.util.ArrayList;
import java.util.List;

/**
 * Main analysis class for parsed pre-equalization data.
 */
public class PreEqAnalysis {
    // Constants defined for FFT analysis (forward direction: from time domain to frequency domain)
    private static final TransformType TRANSFORM_TYPE = TransformType.FORWARD;
    private static final DftNormalization DFT_NORMALIZATION = DftNormalization.STANDARD;
    private static final PreEqFFTInputFormat DEFAULT_FFT_INPUT_FORMAT = PreEqFFTInputFormat.FIRST_TAP_FIRST_POINT;
    private static final int MIN_FFT_INPUT_SIZE = 8;
    private static final int MAX_FFT_INPUT_SIZE = 128;
    /**
     * Zero-padded FFT size used for the micro-reflection level of the {@link Signature}. The level comes from the peak-to-peak ripple of
     * the ICFR; with the default 32 points the ripple of longer echoes is undersampled and the level reads up to ~1.9 dB low (ground-truth
     * echoes, 4-11 T). 256 points keep the error within ~0.1 dB; CM-GL-PNMP-V03 6.5.2 suggests zero-padding to 64, 128 or 256 points for
     * additional granularity.
     */
    private static final int SIGNATURE_FFT_SIZE = 256;
    // Echo delay (TDR) estimation
    private static final TdrMethod DEFAULT_TDR_METHOD = TdrMethod.BAND_LIMITED;
    /**
     * Fine grid density for the band-limited search (1/64 T is ~0.4 m at 6.4 MHz).
     */
    private static final int GRID_STEPS_PER_T = 64;
    /**
     * Band-limited search starts half a symbol after the main tap (main tap itself is removed).
     */
    private static final double BAND_LIMITED_SEARCH_START = 0.5d;
    /**
     * Echoes estimated closer than this (in T) are not resolved: simulation with synthetic single-echo strings shows that below ~0.9 T
     * the echo merges with the main tap (e.g. a 0.6 T echo is estimated at ~0.88 T).
     */
    private static final double SUB_T_RESOLUTION_LIMIT = 0.9d;
    private static final long ZERO_TAP_ENERGY_FLOOR = 1L;
    /**
     * Number of points of the equalizer response used for {@link #getResponseSummary(ChannelWidth)} (across one symbol rate).
     */
    private static final int RESPONSE_POINTS = 256;
    /**
     * Pulse-shaping roll-off of the DOCSIS upstream (square-root raised cosine, CM-SP-PHYv3.0 6.2.17).
     */
    private static final double ROLL_OFF = 0.25d;

    /**
     * Parsed pre-eq data with calculated key metrics.
     */
    private final PreEqData preEqData;
    /**
     * Layout of the taps in the FFT input array.
     */
    private final PreEqFFTInputFormat fftInputFormat;
    /**
     * Size of the FFT input / output (number of points).
     */
    private final int fftSize;

    /**
     * Elapsed time in nanoseconds spent in calculation.
     */
    private long elapsedTime;
    /**
     * Complex array represents In Channel Frequency Response calculated only once, first time required.
     */
    private Complex[] fftICFR = null;
    /**
     * Double array represents In Channel Frequency Response Magnitude calculated only once, first time required.
     */
    private double[] fftICFRMag = null;

    /**
     * Creates analysis for the parsed pre-eq data. Only the FFT size is determined here; all results are calculated on demand.
     * @param preEqData {@link PreEqData} parsed pre-eq data with key metrics
     * @throws hr.avrbanac.docsis.lib.PreEqException {@link hr.avrbanac.docsis.lib.PreEqException#FFT_TAP_COUNT_ERROR} if no valid FFT
     * size exists for the tap structure
     */
    public PreEqAnalysis(final PreEqData preEqData) {
        this(preEqData, DEFAULT_FFT_INPUT_FORMAT);
    }

    /**
     * Creates analysis for the parsed pre-eq data with the given FFT input layout. Both layouts give the same ICFR magnitude; they differ
     * only in the linear phase of the complex response (see {@link PreEqFFTInputFormat}).
     * @param preEqData {@link PreEqData} parsed pre-eq data with key metrics
     * @param fftInputFormat {@link PreEqFFTInputFormat} layout of the taps in the FFT input array
     * @throws hr.avrbanac.docsis.lib.PreEqException {@link hr.avrbanac.docsis.lib.PreEqException#FFT_TAP_COUNT_ERROR} if no valid FFT
     * size exists for the tap structure
     */
    public PreEqAnalysis(
            final PreEqData preEqData,
            final PreEqFFTInputFormat fftInputFormat) {

        this.preEqData = preEqData;
        this.fftInputFormat = fftInputFormat;
        long start = System.nanoTime();
        this.fftSize = MathUtility.getMinFFTSize(
                preEqData.getTapCount(),
                preEqData.getMainTapIndex(),
                fftInputFormat,
                MIN_FFT_INPUT_SIZE,
                MAX_FFT_INPUT_SIZE);

        if (fftSize < 0) {
            throw PreEqException.FFT_TAP_COUNT_ERROR;
        }

        elapsedTime = System.nanoTime() - start;
    }

    /**
     * Returns the number of input / output points for FFT.
     * @return int FFT size
     * @see MathUtility#getMinFFTSize(int, int, PreEqFFTInputFormat, int, int)
     */
    public int getFFTSize() {
        return fftSize;
    }

    /**
     * Returns elapsed time in nanoseconds (time needed for FFT preparation and calculation).
     * @return long elapsed time in ns
     */
    public long getElapsedTime() {
        return elapsedTime;
    }

    /**
     * Returns ICFR(In Channel Frequency Response) data as a result of forward FFT (Fast Fourier Transform).
     * As describe for {@link #prepareComplexFFTInput(int)}, after forward FFT, rotation needs to be done for the FFT output.
     * Returned array is an array of complex points. For plotting of the ICFR use {@link #getInChannelFrequencyResponseMagnitude()} method
     * instead.
     * @return {@link Complex} array in frequency domain
     */
    public Complex[] getInChannelFrequencyResponse() {
        if (fftICFR != null) return fftICFR;

        long start = System.nanoTime();
        FastFourierTransformer transformer = new FastFourierTransformer(DFT_NORMALIZATION);
        fftICFR = createRotatedFFTArray(transformer.transform(prepareComplexFFTInput(fftSize), TRANSFORM_TYPE), fftSize);
        elapsedTime += System.nanoTime() - start;

        return fftICFR;
    }

    /**
     * Returns ICFR (In Channel Frequency Response) data as a result of forward FFT (Fast Fourier Transform).
     * Implicitly, this method will call {@link #getInChannelFrequencyResponse()} and convert values to magnitude values for plotting.
     * @return array of double values representing magnitudes of FFT output complex points
     */
    public double[] getInChannelFrequencyResponseMagnitude() {
        if (fftICFRMag != null) return fftICFRMag;

        Complex[] fftResult = getInChannelFrequencyResponse();
        fftICFRMag = new double[fftSize];

        long start = System.nanoTime();
        for (int i = 0; i < fftSize; i++) {
            fftICFRMag[i] = 20 * Math.log10(Math.hypot(fftResult[i].getReal(), fftResult[i].getImaginary()));
        }

        elapsedTime += System.nanoTime() - start;
        return fftICFRMag;
    }

    /**
     * Returns ICFR magnitude (dB) calculated with a zero-padded FFT of the given size. Zero-padding does not add information, it samples
     * the same response on a finer frequency grid (useful when the ripple of an echo must not be undersampled). The point order is the
     * same as in {@link #getInChannelFrequencyResponseMagnitude()}. The result is not cached.
     * @param points int FFT size: a power of 2, not smaller than {@link #getFFTSize()}
     * @return array of double values representing magnitudes (dB) of the FFT output points
     * @throws IllegalArgumentException if points is not a power of 2 or is smaller than the default FFT size
     */
    public double[] getInChannelFrequencyResponseMagnitude(final int points) {
        if (points < fftSize || Integer.bitCount(points) != 1) {
            throw new IllegalArgumentException("FFT size must be a power of 2 and at least " + fftSize + ", got " + points);
        }

        long start = System.nanoTime();
        FastFourierTransformer transformer = new FastFourierTransformer(DFT_NORMALIZATION);
        Complex[] response = createRotatedFFTArray(transformer.transform(prepareComplexFFTInput(points), TRANSFORM_TYPE), points);
        double[] magnitude = new double[points];
        for (int i = 0; i < points; i++) {
            magnitude[i] = 20 * Math.log10(response[i].abs());
        }

        elapsedTime += System.nanoTime() - start;
        return magnitude;
    }

    /**
     * Returns the frequency (MHz, offset from the channel center) of every point of {@link #getInChannelFrequencyResponseMagnitude()},
     * in the same order.
     * @param channelWidth {@link ChannelWidth} providing the symbol rate
     * @return array of frequencies in MHz
     * @see #getInChannelFrequencyResponseFrequencies(ChannelWidth, int)
     */
    public double[] getInChannelFrequencyResponseFrequencies(final ChannelWidth channelWidth) {
        return getInChannelFrequencyResponseFrequencies(channelWidth, fftSize);
    }

    /**
     * Returns the frequency (MHz, offset from the channel center) of every point of an ICFR of the given size, in the same order as
     * {@link #getInChannelFrequencyResponseMagnitude(int)}.
     * <p>
     * The taps are spaced one symbol period T apart, so their spectrum repeats every 1/T: the FFT covers exactly one <strong>symbol
     * rate</strong> Rs (e.g. 5.12 MHz in a 6.4 MHz channel; the rest of the channel width is the roll-off, which T-spaced taps cannot
     * represent separately). After the output rotation the channel center is at index points / 2, so point k is at (k - points / 2) *
     * Rs / points, from -Rs / 2 up to Rs / 2 - Rs / points. An echo of delay tau (in T) therefore shows a ripple with a period of
     * Rs / tau MHz. Near the band edges (|f| &gt; (1 - roll-off) / 2 * Rs, roll-off 0.25) the ripple of an echo with a fractional delay is
     * slightly distorted (~2 % in period), because sampling once per symbol aliases the roll-off of the pulse.
     * </p>
     * @param channelWidth {@link ChannelWidth} providing the symbol rate
     * @param points int number of ICFR points (FFT size)
     * @return array of frequencies in MHz
     */
    public double[] getInChannelFrequencyResponseFrequencies(
            final ChannelWidth channelWidth,
            final int points) {

        double symRate = channelWidth.getSymRate();
        double[] frequencies = new double[points];
        for (int k = 0; k < points; k++) {
            frequencies[k] = (k - points / 2) * symRate / points;
        }

        return frequencies;
    }

    /**
     * Returns the amplitude and group delay summary of the equalizer response (DOCSIS 3.1 pre-equalization summary values, see
     * {@link PreEqResponseSummary}). The response is evaluated with the main tap at time 0 on {@value #RESPONSE_POINTS} points across one
     * symbol rate; only the flat part of the band (|f| &lt;= (1 - roll-off) / 2 * symbol rate) is used. Group delay is the central
     * difference of the unwrapped phase.
     * @param channelWidth {@link ChannelWidth} providing the symbol rate (frequency in MHz, delay in ns)
     * @return {@link PreEqResponseSummary} of the equalizer response
     */
    public PreEqResponseSummary getResponseSummary(final ChannelWidth channelWidth) {
        long start = System.nanoTime();
        List<Coefficient> coefficients = preEqData.getCoefficients();
        int mainPtr = preEqData.getMainTapIndex() - 1;
        double mtna = preEqData.getMTNA();
        double symRate = channelWidth.getSymRate();
        double symbolNs = 1000d / symRate;

        // response with the main tap at t = 0, f in units of the symbol rate, -0.5 .. 0.5
        double[] f = new double[RESPONSE_POINTS];
        double[] amplitude = new double[RESPONSE_POINTS];
        double[] phase = new double[RESPONSE_POINTS];
        for (int i = 0; i < RESPONSE_POINTS; i++) {
            f[i] = -0.5d + (double) i / RESPONSE_POINTS;
            double re = 0d;
            double im = 0d;
            for (int k = 0; k < coefficients.size(); k++) {
                double w = -2 * Math.PI * f[i] * (k - mainPtr);
                double cr = coefficients.get(k).getReal() / mtna;
                double ci = coefficients.get(k).getImag() / mtna;
                re += cr * Math.cos(w) - ci * Math.sin(w);
                im += cr * Math.sin(w) + ci * Math.cos(w);
            }
            amplitude[i] = 10 * Math.log10(re * re + im * im);
            double p = Math.atan2(im, re);
            if (i > 0) {
                // unwrap: keep each step within +-pi of the previous point
                p += 2 * Math.PI * Math.round((phase[i - 1] - p) / (2 * Math.PI));
            }
            phase[i] = p;
        }

        double flatBand = (1d - ROLL_OFF) / 2d;
        List<double[]> points = new ArrayList<>();
        for (int i = 1; i < RESPONSE_POINTS - 1; i++) {
            if (Math.abs(f[i]) <= flatBand) {
                double groupDelayT = -(phase[i + 1] - phase[i - 1]) / (2 * Math.PI * (f[i + 1] - f[i - 1]));
                points.add(new double[]{f[i] * symRate, amplitude[i], groupDelayT * symbolNs});
            }
        }

        double[] mhz = new double[points.size()];
        double[] db = new double[points.size()];
        double[] ns = new double[points.size()];
        for (int i = 0; i < points.size(); i++) {
            mhz[i] = points.get(i)[0];
            db[i] = points.get(i)[1];
            ns[i] = points.get(i)[2];
        }

        PreEqResponseSummary summary = new PreEqResponseSummary(mhz, db, ns);
        elapsedTime += System.nanoTime() - start;
        return summary;
    }

    /**
     * Returns the distance in meters between the two reflection points of the dominant echo, using the default {@link TdrMethod}.
     * @param channelWidth {@link ChannelWidth} carrying the symbol rate
     * @param nearPostMainTapCount int count of the post-main taps considered near reflections
     * @param onlyFarReflections boolean value - true if near reflections should be left out of the calculation
     * @return double distance in meters; for an echo that is not resolved this is the nominal 1 T distance (see
     * {@link #getEchoEstimate(int, boolean)})
     */
    public double getTDR(
            final ChannelWidth channelWidth,
            final int nearPostMainTapCount,
            final boolean onlyFarReflections) {

        return getEchoEstimate(nearPostMainTapCount, onlyFarReflections).getDistance(channelWidth);
    }

    /**
     * Returns the distance in meters between the two reflection points of the dominant echo, using the given {@link TdrMethod}.
     * @param channelWidth {@link ChannelWidth} carrying the symbol rate
     * @param nearPostMainTapCount int count of the post-main taps considered near reflections
     * @param onlyFarReflections boolean value - true if near reflections should be left out of the calculation
     * @param method {@link TdrMethod} used for the echo delay estimation
     * @return double distance in meters; for an echo that is not resolved this is the nominal 1 T distance
     */
    public double getTDR(
            final ChannelWidth channelWidth,
            final int nearPostMainTapCount,
            final boolean onlyFarReflections,
            final TdrMethod method) {

        return getEchoEstimate(nearPostMainTapCount, onlyFarReflections, method).getDistance(channelWidth);
    }

    /**
     * Estimates the delay of the dominant echo using the default {@link TdrMethod#BAND_LIMITED} method.
     * @param nearPostMainTapCount int count of the post-main taps considered near reflections
     * @param onlyFarReflections boolean value - true if near reflections should be left out of the calculation
     * @return {@link EchoEstimate} with the delay in symbol periods
     * @see #getEchoEstimate(int, boolean, TdrMethod)
     */
    public EchoEstimate getEchoEstimate(
            final int nearPostMainTapCount,
            final boolean onlyFarReflections) {

        return getEchoEstimate(nearPostMainTapCount, onlyFarReflections, DEFAULT_TDR_METHOD);
    }

    /**
     * Estimates the delay of the dominant echo (micro-reflection) from the post-main taps.
     * <p>
     * A signal that hits an impedance mismatch is partly reflected back, hits a second mismatch and is reflected again in the original
     * direction. The CMTS receives the main signal plus a delayed, attenuated copy (echo). The pre-equalizer compensates for it with
     * energy in the post-main taps at (about) the echo delay. The delay is a round trip between the two reflection points, so the
     * distance between them is half of the traveled path (CableLabs CM-GL-PNMP-V03, sections 5.2.1 and 6.6.2).
     * </p>
     * <p>
     * The first {@code nearPostMainTapCount} post-main taps are considered near reflections; with {@code onlyFarReflections} set, echoes
     * within that region (up to nearPostMainTapCount + 0.5 T) are ignored.
     * </p>
     * @param nearPostMainTapCount int count of the post-main taps considered near reflections
     * @param onlyFarReflections boolean value - true if near reflections should be left out of the calculation
     * @param method {@link TdrMethod} used for the estimation
     * @return {@link EchoEstimate} with the delay in symbol periods; {@link EchoEstimate#noEcho(TdrMethod)} (not present) if there is no
     * post-main tap energy in the searched region
     * @throws PreEqException {@link PreEqException#TDR_CALCULATION_ERROR} if the searched region is empty (invalid near-tap count)
     */
    public EchoEstimate getEchoEstimate(
            final int nearPostMainTapCount,
            final boolean onlyFarReflections,
            final TdrMethod method) {

        long start = System.nanoTime();
        EchoEstimate estimate = TdrMethod.CABLELABS_PARABOLIC.equals(method)
                ? estimateEchoCableLabs(nearPostMainTapCount, onlyFarReflections)
                : estimateEchoBandLimited(nearPostMainTapCount, onlyFarReflections);
        elapsedTime += System.nanoTime() - start;

        return estimate;
    }

    /**
     * Returns {@link Signature} calculated using current pre-eq analysis.
     *
     * @param channelWidth {@link ChannelWidth} provided so that symbol rate can be fetched
     * @return {@link Signature} with wrapped calculated micro-reflection, severity and delay
     */
    public Signature getSignature(final ChannelWidth channelWidth) {
        return getSignature(channelWidth, MicroReflectionSeverityThreshold.CABLE_LABS);
    }

    /**
     * Returns {@link Signature} calculated using current pre-eq analysis. The micro-reflection level comes from the ICFR ripple (zero-padded
     * 256-point FFT, see {@link #getInChannelFrequencyResponseMagnitude(int)}), the delay from {@link #getEchoEstimate(int, boolean)} over
     * all post-main taps (default method).
     *
     * @param channelWidth {@link ChannelWidth} provided so that symbol rate can be fetched
     * @param thresholdLevel {@link MicroReflectionSeverityThreshold} provided thresholdLevel for MR
     * @return {@link Signature} with wrapped calculated micro-reflection, severity and delay
     */
    public Signature getSignature(
            final ChannelWidth channelWidth,
            final MicroReflectionSeverityThreshold thresholdLevel) {

        double[] icfrMag = getInChannelFrequencyResponseMagnitude(Math.max(SIGNATURE_FFT_SIZE, fftSize));
        EchoEstimate echo = getEchoEstimate(0, false);
        long start = System.nanoTime();
        Signature signature = new Signature(icfrMag, echo, channelWidth, thresholdLevel);
        elapsedTime += System.nanoTime() - start;

        return signature;
    }

    /**
     * Band-limited echo delay estimation, see {@link TdrMethod#BAND_LIMITED}.
     */
    private EchoEstimate estimateEchoBandLimited(
            final int nearPostMainTapCount,
            final boolean onlyFarReflections) {

        List<Coefficient> coefficients = preEqData.getCoefficients();
        int mainPtr = preEqData.getMainTapIndex() - 1;
        Complex[] taps = new Complex[coefficients.size()];
        for (int k = 0; k < taps.length; k++) {
            // main tap removed: only the compensation of the echo remains
            taps[k] = k == mainPtr ? Complex.ZERO : new Complex(coefficients.get(k).getReal(), coefficients.get(k).getImag());
        }

        double from = onlyFarReflections ? nearPostMainTapCount + 0.5d : BAND_LIMITED_SEARCH_START;
        double to = preEqData.getTapCount() - preEqData.getMainTapIndex();
        int steps = (int) Math.round((to - from) * GRID_STEPS_PER_T);
        if (steps < 2) throw PreEqException.TDR_CALCULATION_ERROR;

        double[] mag = new double[steps + 1];
        int maxPtr = 0;
        for (int i = 0; i <= steps; i++) {
            mag[i] = MathUtility.bandLimitedValue(taps, mainPtr, from + i * (to - from) / steps).abs();
            if (mag[i] > mag[maxPtr]) maxPtr = i;
        }

        if (mag[maxPtr] == 0d) return EchoEstimate.noEcho(TdrMethod.BAND_LIMITED);

        double step = (to - from) / steps;
        double delay = from + maxPtr * step;
        if (maxPtr > 0 && maxPtr < steps) {
            double refined = MathUtility.parabolicPeak(maxPtr, mag[maxPtr - 1], mag[maxPtr], mag[maxPtr + 1]);
            if (!Double.isNaN(refined)) delay = from + refined * step;
        }

        return new EchoEstimate(delay, delay >= SUB_T_RESOLUTION_LIMIT, TdrMethod.BAND_LIMITED);
    }

    /**
     * CableLabs three-point parabolic echo delay estimation, see {@link TdrMethod#CABLELABS_PARABOLIC}.
     */
    private EchoEstimate estimateEchoCableLabs(
            final int nearPostMainTapCount,
            final boolean onlyFarReflections) {

        List<Coefficient> coefficients = preEqData.getCoefficients();
        int mainPtr = preEqData.getMainTapIndex() - 1;
        int lastPtr = preEqData.getTapCount() - 1;
        int startPtr = mainPtr + 1 + (onlyFarReflections ? nearPostMainTapCount : 0);
        if (startPtr > lastPtr) throw PreEqException.TDR_CALCULATION_ERROR;

        int peakPtr = startPtr;
        for (int k = startPtr; k <= lastPtr; k++) {
            if (tapMagnitudeDb(coefficients, k) > tapMagnitudeDb(coefficients, peakPtr)) peakPtr = k;
        }

        if (coefficients.get(peakPtr).getEnergy() == 0L) return EchoEstimate.noEcho(TdrMethod.CABLELABS_PARABOLIC);

        double tapDelay = peakPtr - mainPtr;
        // left neighbour of the first post-main tap is the main tap: not a local peak, no interpolation possible (6.6.4)
        if (peakPtr == mainPtr + 1) return new EchoEstimate(tapDelay, false, TdrMethod.CABLELABS_PARABOLIC);
        // last tap has no right neighbour: tap resolution only
        if (peakPtr == lastPtr) return new EchoEstimate(tapDelay, true, TdrMethod.CABLELABS_PARABOLIC);

        double interpolated = MathUtility.parabolicPeak(
                tapDelay,
                tapMagnitudeDb(coefficients, peakPtr - 1),
                tapMagnitudeDb(coefficients, peakPtr),
                tapMagnitudeDb(coefficients, peakPtr + 1));

        return new EchoEstimate(Double.isNaN(interpolated) ? tapDelay : interpolated, true, TdrMethod.CABLELABS_PARABOLIC);
    }

    /**
     * Returns tap magnitude in dB (20 * log10 |tap|), with a floor for zero taps so that the value stays finite.
     */
    private static double tapMagnitudeDb(
            final List<Coefficient> coefficients,
            final int ptr) {

        return 10 * Math.log10(Math.max(coefficients.get(ptr).getEnergy(), ZERO_TAP_ENERGY_FLOOR));
    }

    /**
     * Helper method that prepares FFT input of {@link Complex} array structure. Depending on the defined {@link PreEqFFTInputFormat},
     * different methods are used. Either main tap is mapped to the middle input point, or taps are mapped sequentially in the input array
     * from the start to the last tap point and rest of the input array is zeroed.
     * @param size int FFT size (power of 2, at least the default FFT size); points beyond the taps are zero (zero-padding)
     * @return {@link Complex} array structure for FFT input (calculated from pre-eq coefficients)
     * @see PreEqFFTInputFormat
     */
    private Complex[] prepareComplexFFTInput(final int size) {
        List<Coefficient> coefficients = preEqData.getCoefficients();
        Complex[] complexPoints = new Complex[size];
        int tapCount = preEqData.getTapCount();
        long lMTNA = preEqData.getMTNA();

        if (PreEqFFTInputFormat.MAIN_TAP_MIDDLE.equals(fftInputFormat)) {
            // tap 1 goes to input (size / 2 - mainTapIndex), so the main tap lands at input size / 2 - 1 (1-based input size / 2:
            // CM-GL-PNMP-V03 6.5.2, main tap 8 at input 16 of 32)
            int firstTapInput = size / 2 - preEqData.getMainTapIndex();
            for (int i = 0; i < size; i++) {
                if (i >= firstTapInput && i < firstTapInput + tapCount) {
                    Coefficient coefficient = coefficients.get(i - firstTapInput);
                    complexPoints[i] = new Complex(
                            coefficient.getRelativePowerReal(lMTNA),
                            coefficient.getRelativePowerImag(lMTNA));
                } else {
                    complexPoints[i] = Complex.ZERO;
                }
            }
        } else {
            for (int i = 0; i < size; i++) {
                if (i < tapCount) {
                    Coefficient coefficient = coefficients.get(i);
                    complexPoints[i] = new Complex(coefficient.getRelativePowerReal(lMTNA), coefficient.getRelativePowerImag(lMTNA));
                } else {
                    complexPoints[i] = Complex.ZERO;
                }
            }
        }

        return complexPoints;
    }

    /**
     * Helper method returns new array (deep copy) of rotated FFT Complex array by rotation factor defined via {@link PreEqFFTInputFormat}.
     * @param rawFFTOutput {@link Complex} array as raw FFT result
     * @param size int FFT size
     * @return new {@link Complex} array of rotated FFT output
     */
    private Complex[] createRotatedFFTArray(
            final Complex[] rawFFTOutput,
            final int size) {

        int rotationFactor = fftInputFormat.getRotationFactor();
        Complex[] result = new Complex[size];

        if (rotationFactor > size || rotationFactor <= 0) {
            System.arraycopy(rawFFTOutput, 0, result, 0, size);
        } else {
            int rotationIndex = size / rotationFactor;
            System.arraycopy(rawFFTOutput, rotationIndex, result, 0, size - rotationIndex);
            System.arraycopy(rawFFTOutput, 0, result, size - rotationIndex, rotationIndex);
        }

        return result;
    }
}
