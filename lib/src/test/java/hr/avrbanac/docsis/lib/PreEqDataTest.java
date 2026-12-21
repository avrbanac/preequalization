package hr.avrbanac.docsis.lib;

import hr.avrbanac.docsis.lib.analysis.ChannelWidth;
import hr.avrbanac.docsis.lib.analysis.CorrelationResult;
import hr.avrbanac.docsis.lib.analysis.EchoEstimate;
import hr.avrbanac.docsis.lib.analysis.MicroReflectionBound;
import hr.avrbanac.docsis.lib.analysis.PreEqAnalysis;
import hr.avrbanac.docsis.lib.analysis.PreEqCorrelation;
import hr.avrbanac.docsis.lib.analysis.PreEqFFTInputFormat;
import hr.avrbanac.docsis.lib.analysis.PreEqResponseSummary;
import hr.avrbanac.docsis.lib.analysis.Signature;
import hr.avrbanac.docsis.lib.analysis.TdrMethod;
import hr.avrbanac.docsis.lib.struct.Coefficient;
import hr.avrbanac.docsis.lib.struct.PreEqData;
import hr.avrbanac.docsis.lib.struct.DefaultPreEqData;
import hr.avrbanac.docsis.lib.util.MathUtility;
import hr.avrbanac.docsis.lib.util.ParsingUtility;
import org.apache.commons.math3.complex.Complex;
import org.apache.commons.math3.util.Precision;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Main test class for pre-eq lib. This classes method will use {@link TestBook} with wrapped data to iterate it and run tests with all
 * available data.
 */
class PreEqDataTest {
    private static final Logger LOG = LoggerFactory.getLogger(PreEqDataTest.class);
    private static final String TAP_FORMAT = "%3d  |   %s  %s  |%6d%5d  |%11d  |%13.4f";
    private static final String RATIO_FORMAT =
            "RATIO: [MTC: %.3f dB, MTR: %.3f dB, NMTER: %.3f dB, preMTTER: %.3f dB, postMTTER: %.3f dB, PPESR: %.3f dB, PPTSR: %.3f dB]";

    @Test
    void testDefaultCoefficient() {
        TestBook.getCoefficientStructures().forEach(testCoefficientStructure -> {
            Assertions.assertEquals(testCoefficientStructure.getExpectedReal(), testCoefficientStructure.getCoefficient().getReal());
            Assertions.assertEquals(testCoefficientStructure.getExpectedImag(), testCoefficientStructure.getCoefficient().getImag());
        });
    }

    /**
     * Method for testing the per-string choice of 3-nibble or 4-nibble coefficient decoding.
     */
    @Test
    void testPreEqDecoding() {
        TestBook.getPreEqDecodings().forEach(testDecoding -> {
            PreEqData ped = new DefaultPreEqData(testDecoding.getPreEqString());
            Coefficient tap = ped.getCoefficients().get(testDecoding.getTapIndex() - 1);
            Assertions.assertEquals(testDecoding.getExpectedReal(), tap.getReal());
            Assertions.assertEquals(testDecoding.getExpectedImag(), tap.getImag());
        });
    }

    /**
     * Ground-truth test: micro-reflection level and severity calculated from a synthetic single-echo pre-eq string must match the echo
     * level the string was generated from (within 0.35 dB, 0.9 - 15 T). Severity is checked where the test book defines one.
     */
    @Test
    void testEchoMicroReflection() {
        List<TestEcho> allEchoes = new ArrayList<>(TestBook.getEchoes());
        allEchoes.addAll(TestBook.getLongEchoes());
        allEchoes.forEach(testEcho -> {
            PreEqData ped = new DefaultPreEqData(testEcho.toPreEqString());
            Signature signature = new PreEqAnalysis(ped).getSignature(ChannelWidth.CW_US_6_4);
            Assertions.assertEquals(testEcho.getLevelDb(), signature.getMicroReflection(), 0.35d, testEcho.toString());
            if (testEcho.getExpectedSeverity() != null) {
                Assertions.assertEquals(testEcho.getExpectedSeverity(), signature.getMicroReflectionSeverity().getName(),
                        testEcho.toString());
            }
        });
    }

    /**
     * Ground-truth test for the ICFR frequency axis: the taps are T-spaced, so the ICFR spans one symbol rate Rs, centered at 0, and an
     * echo of delay tau (in T) must give ripple peaks exactly Rs / tau MHz apart (within 1 %). Only peaks inside the flat part of the band
     * (|f| &lt;= (1 - roll-off) / 2 * Rs) are used: for fractional delays the sampled roll-off aliases and distorts the ripple near the
     * band edges by ~2 %. Peaks are refined with {@link MathUtility#parabolicPeak} (evenly spaced points). Checked for both channel
     * widths on the 256-point ICFR of every -15 dB ground-truth echo of at least 3 T.
     */
    @Test
    void testIcfrFrequencies() {
        List<TestEcho> allEchoes = new ArrayList<>(TestBook.getEchoes());
        allEchoes.addAll(TestBook.getLongEchoes());
        allEchoes.stream().filter(e -> e.getDelay() >= 3d && e.getLevelDb() == -15d).forEach(testEcho -> {
            PreEqAnalysis pea = new PreEqAnalysis(new DefaultPreEqData(testEcho.toPreEqString()));
            double[] magnitude = pea.getInChannelFrequencyResponseMagnitude(256);
            for (ChannelWidth channelWidth : ChannelWidth.values()) {
                double symRate = channelWidth.getSymRate();
                double[] frequencies = pea.getInChannelFrequencyResponseFrequencies(channelWidth, 256);
                Assertions.assertEquals(-symRate / 2, frequencies[0], 1e-9, "first point");
                Assertions.assertEquals(0d, frequencies[128], 1e-9, "channel center");
                Assertions.assertEquals(symRate / 256, frequencies[1] - frequencies[0], 1e-9, "spacing");

                double flatBandEdge = (1d - 0.25d) / 2d * symRate;
                double spacing = frequencies[1] - frequencies[0];
                List<Double> peaks = new ArrayList<>();
                for (int k = 1; k < magnitude.length - 1; k++) {
                    if (magnitude[k] > magnitude[k - 1] && magnitude[k] >= magnitude[k + 1] && Math.abs(frequencies[k]) <= flatBandEdge) {
                        double refined = MathUtility.parabolicPeak(k, magnitude[k - 1], magnitude[k], magnitude[k + 1]);
                        peaks.add(frequencies[0] + refined * spacing);
                    }
                }
                Assertions.assertTrue(peaks.size() >= 2, testEcho + " needs at least two ripple peaks: " + peaks);
                double period = (peaks.get(peaks.size() - 1) - peaks.get(0)) / (peaks.size() - 1);
                double expected = symRate / testEcho.getDelay();
                Assertions.assertEquals(expected, period, 0.01d * expected, testEcho + " " + channelWidth + " peaks " + peaks);
            }
        });
    }

    /**
     * Ground-truth test of CM response matching (CM-GL-PNMP-V03 6.7.6.2): identical channels match strongly regardless of amplitude,
     * encoding and main tap position; for the same echo delay the match equals the closed form 10 log((1 - |a|^2) / |b - a|^2);
     * different echoes do not match; an in-home echo prevents a match unless the close-in taps are zeroed.
     */
    @Test
    void testCorrelation() {
        TestBook.getCorrelations().forEach(test -> {
            CorrelationResult result = PreEqCorrelation.compare(new DefaultPreEqData(test.getPreEqStringA()),
                    new DefaultPreEqData(test.getPreEqStringB()), test.getCloseInTaps());
            Assertions.assertEquals(test.getExpectedBond(), result.getBond(), test + " " + result);
            if (test.getExpectedMatch() != null) {
                Assertions.assertEquals(test.getExpectedMatch(), result.getMatch(), test.getTolerance(), test + " " + result);
            }
        });
    }

    /**
     * Grouping test (CM-GL-PNMP-V03 6.7.6.1): CMs sharing a plant echo end up in one group (also with a different amplitude, encoding or
     * an additional in-home echo when the close-in taps are zeroed), a clean CM is left out, a CM with its own echo is a group of one;
     * the match matrix is symmetric.
     */
    @Test
    void testCorrelationGroups() {
        List<PreEqData> cms = new ArrayList<>();
        TestBook.getGroupingCms().forEach(preEqString -> cms.add(new DefaultPreEqData(preEqString)));
        double[][] matrix = PreEqCorrelation.matchMatrix(cms, 1);
        for (int i = 0; i < cms.size(); i++) {
            for (int j = 0; j < cms.size(); j++) {
                Assertions.assertEquals(matrix[i][j], matrix[j][i], 1e-12, "matrix symmetric at " + i + "," + j);
            }
        }
        Assertions.assertEquals(TestBook.getExpectedGroups(), PreEqCorrelation.groups(cms, 1), "groups");
    }

    /**
     * Physics invariance test: every ratio metric must be independent of the CM's amplitude class (511 / 1023 / 2047 / 32767), of the
     * normalization (main tap at full amplitude / total energy = amplitude^2) and of the 3- / 4-nibble encoding; only coefficient
     * rounding differs. Reference: the same channel at amplitude 32767, 4-nibble (finest quantization). Tolerances: worst deviation
     * measured at amplitude 511 plus margin. Metrics based on energies below the quantization floor are not comparable and are skipped:
     * a 511 CM rounds to ~-48 dB of total noise, so pre-main metrics (PreMTTER, PPESR, PPTSR) are compared only when the reference
     * PreMTTER is at least -40 dB, and the micro-reflection level only when it is at least -30 dBc. Energies: with total-energy
     * normalization TTE must equal amplitude^2 within the exact rounding bound (sum of |v| + 0.25 over all coefficient values).
     */
    @Test
    void testAmplitudeInvariance() {
        for (TestChannel channel : TestBook.getInvarianceChannels()) {
            double[] ref = invarianceMetrics(EchoChannelGenerator.fromChannelResponse(channel.getResponse(), 32767,
                    EchoChannelGenerator.Normalization.TOTAL_ENERGY, EchoChannelGenerator.Encoding.FOUR_NIBBLE));
            boolean preMainMeasurable = ref[3] >= -40d;
            boolean echoMeasurable = ref[7] >= -30d;

            for (int amplitude : new int[]{511, 1023, 2047, 32767}) {
                for (EchoChannelGenerator.Normalization normalization : EchoChannelGenerator.Normalization.values()) {
                    for (EchoChannelGenerator.Encoding encoding : EchoChannelGenerator.Encoding.values()) {
                        if (encoding == EchoChannelGenerator.Encoding.THREE_NIBBLE && amplitude > 2047) continue;
                        String preEqString = EchoChannelGenerator.fromChannelResponse(channel.getResponse(), amplitude, normalization,
                                encoding);
                        double[] v = invarianceMetrics(preEqString);
                        String msg = channel + ", amplitude " + amplitude + ", " + normalization + ", " + encoding + ": ";

                        Assertions.assertEquals(ref[0], v[0], 0.01d, msg + "MTC");
                        Assertions.assertEquals(ref[1], v[1], 0.2d, msg + "MTR");
                        Assertions.assertEquals(ref[2], v[2], 0.2d, msg + "NMTER");
                        Assertions.assertEquals(ref[4], v[4], 0.2d, msg + "PostMTTER");
                        if (preMainMeasurable) {
                            Assertions.assertEquals(ref[3], v[3], 0.3d, msg + "PreMTTER");
                            Assertions.assertEquals(ref[5], v[5], 0.3d, msg + "PPESR");
                            Assertions.assertEquals(ref[6], v[6], 0.3d, msg + "PPTSR");
                        }
                        if (echoMeasurable) {
                            Assertions.assertEquals(ref[7], v[7], 0.4d, msg + "micro-reflection level");
                        }
                        Assertions.assertEquals(ref[8], v[8], 0.02d, msg + "echo delay");
                        Assertions.assertEquals(ref[9], v[9], 0.02d, msg + "amplitude slope");
                        Assertions.assertEquals(ref[10], v[10], 0.1d, msg + "amplitude ripple");
                        Assertions.assertEquals(ref[11], v[11], 0.5d, msg + "group delay mean");
                        Assertions.assertEquals(ref[12], v[12], 0.5d, msg + "group delay slope");
                        Assertions.assertEquals(ref[13], v[13], 6d, msg + "group delay ripple");

                        PreEqData ped = new DefaultPreEqData(preEqString);
                        Assertions.assertEquals(amplitude, ped.getMTNA(), msg + "MTNA");
                        if (normalization == EchoChannelGenerator.Normalization.TOTAL_ENERGY) {
                            // rounding each value v by delta (|delta| <= 0.5) changes the energy by 2 v delta + delta^2, so the exact
                            // worst case is the sum of (|v| + 0.25) over all real and imaginary parts
                            double roundingBound = 0d;
                            for (Coefficient c : ped.getCoefficients()) {
                                roundingBound += Math.abs(c.getReal()) + Math.abs(c.getImag()) + 0.5d;
                            }
                            Assertions.assertEquals((double) amplitude * amplitude, ped.getTTE(), roundingBound, msg + "TTE = amplitude^2");
                        }
                    }
                }
            }
        }
    }

    /**
     * Ratio metrics of a pre-eq string (6.4 MHz): MTC, MTR, NMTER, PreMTTER, PostMTTER, PPESR, PPTSR, micro-reflection level, echo delay
     * (T), amplitude slope, amplitude ripple, group delay mean, group delay slope, group delay ripple.
     */
    private static double[] invarianceMetrics(final String preEqString) {
        PreEqData ped = new DefaultPreEqData(preEqString);
        PreEqAnalysis pea = new PreEqAnalysis(ped);
        Signature signature = pea.getSignature(ChannelWidth.CW_US_6_4);
        EchoEstimate echo = pea.getEchoEstimate(0, false);
        PreEqResponseSummary summary = pea.getResponseSummary(ChannelWidth.CW_US_6_4);
        return new double[]{ped.getMTC(), ped.getMTR(), ped.getNMTER(), ped.getPreMTTER(), ped.getPostMTTER(), ped.getPPESR(),
                ped.getPPTSR(), signature.getMicroReflection(), echo.isPresent() ? echo.getDelay() : 0d, summary.getAmplitudeSlope(),
                summary.getAmplitudeRipplePeakToPeak(), summary.getGroupDelayMean(), summary.getGroupDelaySlope(),
                summary.getGroupDelayRipplePeakToPeak()};
    }

    /**
     * A clean pre-eq string (main tap only, as from a short reference plant, CM-GL-PNMP-V03 6.5.1) is valid: no "division by zero"
     * rejection, ratios at their limits, no echo (both TDR methods), signature at -100 dBc, good and within the PHY bound.
     */
    @Test
    void testCleanString() {
        String clean = EchoChannelGenerator.fromChannelResponse(f -> Complex.ONE);
        PreEqData ped = new DefaultPreEqData(clean);
        Assertions.assertEquals(0L, ped.getPreMTE() + ped.getPostMTE(), "main tap only");
        Assertions.assertEquals(DefaultPreEqData.RATIO_DB_LIMIT, ped.getMTR(), 1e-9, "MTR");
        Assertions.assertEquals(-DefaultPreEqData.RATIO_DB_LIMIT, ped.getNMTER(), 1e-9, "NMTER");
        Assertions.assertEquals(-DefaultPreEqData.RATIO_DB_LIMIT, ped.getPostMTTER(), 1e-9, "PostMTTER");
        Assertions.assertEquals(0d, ped.getMTC(), 1e-9, "MTC");

        PreEqAnalysis pea = new PreEqAnalysis(ped);
        for (TdrMethod method : TdrMethod.values()) {
            EchoEstimate echo = pea.getEchoEstimate(0, false, method);
            Assertions.assertFalse(echo.isPresent(), method + " echo present");
            Assertions.assertEquals(0d, pea.getTDR(ChannelWidth.CW_US_6_4, 0, false, method), 1e-9, method + " TDR");
        }

        Signature signature = pea.getSignature(ChannelWidth.CW_US_6_4);
        Assertions.assertFalse(signature.hasEcho(), "signature echo");
        Assertions.assertEquals(-DefaultPreEqData.RATIO_DB_LIMIT, signature.getMicroReflection(), 1e-9, "MR level");
        Assertions.assertEquals("noActionRequired", signature.getMicroReflectionSeverity().getName(), "severity");
        Assertions.assertTrue(signature.isWithinPhyBound(), "PHY bound");
    }

    /**
     * Ground-truth test of the equalizer response summary (amplitude and group delay mean / slope / ripple): generated channels with a
     * single echo, an amplitude tilt, a linear group delay, or no impairment, in both channel widths; expected values in closed form.
     */
    @Test
    void testResponseSummary() {
        TestBook.getResponseSummaries().forEach(test -> {
            PreEqResponseSummary summary = new PreEqAnalysis(new DefaultPreEqData(test.getPreEqString()))
                    .getResponseSummary(test.getChannelWidth());
            Assertions.assertEquals(test.getExpected(), test.valueOf(summary), test.getTolerance(), test + " " + summary);
        });
    }

    /**
     * DOCSIS PHY micro-reflection bound lookup (CM-SP-PHYv3.0 Table 5-2): limits by delay, inclusive upper edges; the same tap count is a
     * different delay (and possibly a different bound) per channel width.
     */
    @Test
    void testMicroReflectionBoundLookup() {
        Assertions.assertEquals(MicroReflectionBound.UP_TO_0_5_US, MicroReflectionBound.forDelayNs(0d));
        Assertions.assertEquals(MicroReflectionBound.UP_TO_0_5_US, MicroReflectionBound.forDelayNs(500d));
        Assertions.assertEquals(MicroReflectionBound.UP_TO_1_0_US, MicroReflectionBound.forDelayNs(500.001d));
        Assertions.assertEquals(MicroReflectionBound.UP_TO_1_0_US, MicroReflectionBound.forDelayNs(1000d));
        Assertions.assertEquals(MicroReflectionBound.ABOVE_1_0_US, MicroReflectionBound.forDelayNs(1000.001d));
        Assertions.assertEquals(MicroReflectionBound.UP_TO_0_5_US, MicroReflectionBound.forDelay(2d, ChannelWidth.CW_US_6_4));
        Assertions.assertEquals(MicroReflectionBound.UP_TO_1_0_US, MicroReflectionBound.forDelay(2d, ChannelWidth.CW_US_3_2));
        Assertions.assertEquals(-10d, MicroReflectionBound.UP_TO_0_5_US.getLevelDbc());
        Assertions.assertEquals(-20d, MicroReflectionBound.UP_TO_1_0_US.getLevelDbc());
        Assertions.assertEquals(-30d, MicroReflectionBound.ABOVE_1_0_US.getLevelDbc());
        Assertions.assertTrue(MicroReflectionBound.UP_TO_1_0_US.isWithin(-20d));
        Assertions.assertFalse(MicroReflectionBound.UP_TO_1_0_US.isWithin(-19.9d));
    }

    /**
     * Ground-truth test: a generated echo is assigned the PHY bound of its delay (for the selected channel width) and is correctly
     * classified as within / above the bound by {@link Signature}.
     */
    @Test
    void testPhyBound() {
        TestBook.getPhyBounds().forEach(testBound -> {
            PreEqAnalysis pea = new PreEqAnalysis(new DefaultPreEqData(testBound.getEcho().toPreEqString()));
            Signature signature = pea.getSignature(testBound.getChannelWidth());
            String msg = testBound + " -> MR " + signature.getMicroReflection() + " dBc, delay " + signature.getDelay() + " ns";
            Assertions.assertEquals(testBound.getExpectedBound(), signature.getPhyBound(), msg);
            Assertions.assertEquals(testBound.isExpectedWithin(), signature.isWithinPhyBound(), msg);
        });
    }

    /**
     * Ground-truth test: MTNA (main tap nominal amplitude) must equal the CM amplitude the string was generated with, for main-tap and
     * total-energy normalization and echoes up to -10 dB; MTNE must be its square.
     */
    @Test
    void testMtna() {
        TestBook.getMtnaTests().forEach(testMtna -> {
            PreEqData ped = new DefaultPreEqData(testMtna.getPreEqString());
            Assertions.assertEquals(testMtna.getExpectedMtna(), ped.getMTNA(), testMtna.getDescription());
            Assertions.assertEquals(testMtna.getExpectedMtna() * testMtna.getExpectedMtna(), ped.getMTNE(), testMtna.getDescription());
        });
    }

    /**
     * Both FFT input layouts must give the same ICFR magnitude, in the same point order, for the default and a zero-padded size: the
     * position of the taps in the FFT input only adds a linear phase (CM-GL-PNMP-V03 6.5.2 places the main tap at input 16 of 32).
     */
    @Test
    void testFftLayoutsEquivalent() {
        TestBook.getFftLayoutStrings().forEach(preEqString -> {
            PreEqData ped = new DefaultPreEqData(preEqString);
            PreEqAnalysis firstTap = new PreEqAnalysis(ped, PreEqFFTInputFormat.FIRST_TAP_FIRST_POINT);
            PreEqAnalysis mainMiddle = new PreEqAnalysis(ped, PreEqFFTInputFormat.MAIN_TAP_MIDDLE);
            String msg = "main tap " + ped.getMainTapIndex() + ": " + preEqString;
            int size = Math.max(firstTap.getFFTSize(), mainMiddle.getFFTSize());
            for (int points : new int[]{size, 256}) {
                Assertions.assertArrayEquals(
                        firstTap.getInChannelFrequencyResponseMagnitude(points),
                        mainMiddle.getInChannelFrequencyResponseMagnitude(points),
                        1e-9,
                        msg + " (" + points + " points)");
            }
        });
    }

    /**
     * dB ratio metrics must never be infinite or NaN: zero energy on one side is limited to +-100 dB, on both sides it is 0 dB.
     */
    @Test
    void testRatioLimits() {
        TestBook.getRatioLimits().forEach(testLimit -> {
            PreEqData ped = new DefaultPreEqData(testLimit.getPreEqString());
            String msg = testLimit.getDescription();
            for (double value : new double[]{ped.getMTC(), ped.getMTR(), ped.getNMTER(), ped.getPreMTTER(), ped.getPostMTTER(),
                    ped.getPPESR(), ped.getPPTSR()}) {
                Assertions.assertTrue(Double.isFinite(value), msg + ": " + value);
            }
            if (testLimit.getExpectedPPESR() != null) {
                Assertions.assertEquals(testLimit.getExpectedPPESR(), ped.getPPESR(), 1e-9, msg + " PPESR");
            }
            if (testLimit.getExpectedPreMTTER() != null) {
                Assertions.assertEquals(testLimit.getExpectedPreMTTER(), ped.getPreMTTER(), 1e-9, msg + " PreMTTER");
            }
            if (testLimit.getExpectedPPTSR() != null) {
                Assertions.assertEquals(testLimit.getExpectedPPTSR(), ped.getPPTSR(), 1e-9, msg + " PPTSR");
            }
        });
    }

    /**
     * Every {@link PreEqException.ErrorClass} must have its own error code, so callers can tell errors apart by code.
     */
    @Test
    void testErrorCodesUnique() {
        Set<Integer> codes = new HashSet<>();
        for (PreEqException.ErrorClass errorClass : PreEqException.ErrorClass.values()) {
            Assertions.assertTrue(codes.add(errorClass.getErrorCode()),
                    "duplicate error code " + errorClass.getErrorCode() + " (" + errorClass + ")");
        }
    }

    /**
     * Method for testing that invalid pre-eq strings are rejected with the expected error class.
     */
    @Test
    void testPreEqErrors() {
        TestBook.getPreEqErrors().forEach(testError -> {
            PreEqException e = Assertions.assertThrows(
                    PreEqException.class,
                    () -> new DefaultPreEqData(testError.getPreEqString()),
                    testError.getDescription());
            Assertions.assertEquals(testError.getExpectedErrorClass(), e.getErrorClass(), testError.getDescription());
        });
    }

    /**
     * Method for testing pre-eq data structure. Some logging was added to enable this test to also be useful for data presentation.
     */
    @Test
    void testDefaultPreEqData() {

        TestBook.getPreEqTests().forEach(testStructure -> {
            PreEqData ped = new DefaultPreEqData(testStructure.getPreEqString());
            LOG.info("It took {} nanoseconds for data to be parsed and calculated", ped.getElapsedTime());
            LOG.info("INPUT: {}", ped.getPreEqString());
            Assertions.assertEquals(
                    testStructure.getPreEqString().toLowerCase()
                            .replace(":", "")
                            .replace(" ", ""),
                    ped.getPreEqString());

            LOG.info("HEADER: [main_tap_index: {}, tap_count: {}, coefficient_per_symbol: {}]",
                    ped.getMainTapIndex(), ped.getTapCount(), ped.getCoefficientPerSymbol());
            Assertions.assertEquals(testStructure.getMainTapIndex(), ped.getMainTapIndex());
            Assertions.assertEquals(testStructure.getTapCount(), ped.getTapCount());
            Assertions.assertEquals(testStructure.getCoefficientPerSymbol(), ped.getCoefficientPerSymbol());

            LOG.info("INDEX  |  xREAL xIMAG  |  real imag  |    ENERGY   |  ENERGY RATIO");
            LOG.info("-------+---------------+-------------+-------------+--------------");
            ped.getCoefficients().forEach(tap -> {
                byte[] b = tap.getBytes();
                LOG.info("{}{}",
                        tap.getIndex() == ped.getMainTapIndex() ? "m>" : "  ",
                        String.format(TAP_FORMAT,
                                tap.getIndex(),
                                ParsingUtility.byteArrayToHexString(b, 0, 2),
                                ParsingUtility.byteArrayToHexString(b, 2, 4),
                                tap.getReal(), tap.getImag(),
                                tap.getEnergy(), tap.getNominalEnergyRatio(ped.getMTNE())));
            });

            LOG.info("ENERGY: [MTE: {}, MTNA: {}, MTNE: {}, preMTE: {}, postMTE: {} TTE: {}]",
                    ped.getMTE(), ped.getMTNA(), ped.getMTNE(), ped.getPreMTE(), ped.getPostMTE(), ped.getTTE());

            Assertions.assertEquals(testStructure.getlMTE(), ped.getMTE());
            Assertions.assertEquals(testStructure.getlMTNA(), ped.getMTNA());
            Assertions.assertEquals(testStructure.getlMTNE(), ped.getMTNE());
            Assertions.assertEquals(testStructure.getlPreMTE(), ped.getPreMTE());
            Assertions.assertEquals(testStructure.getlPostMTE(), ped.getPostMTE());
            Assertions.assertEquals(testStructure.getlTTE(), ped.getTTE());

            LOG.info(String.format(RATIO_FORMAT,
                    ped.getMTC(), ped.getMTR(), ped.getNMTER(), ped.getPreMTTER(), ped.getPostMTTER(), ped.getPPESR(), ped.getPPTSR()));

            Assertions.assertEquals(testStructure.getdMTC(), Precision.round(ped.getMTC(), 3));
            Assertions.assertEquals(testStructure.getdMTR(), Precision.round(ped.getMTR(), 3));
            Assertions.assertEquals(testStructure.getdNMTER(), Precision.round(ped.getNMTER(), 3));
            Assertions.assertEquals(testStructure.getdPreMTTER(), Precision.round(ped.getPreMTTER(), 3));
            Assertions.assertEquals(testStructure.getdPostMTTER(), Precision.round(ped.getPostMTTER(), 3));
            Assertions.assertEquals(testStructure.getdPPESR(), Precision.round(ped.getPPESR(), 3));
            Assertions.assertEquals(testStructure.getdPPTSR(), Precision.round(ped.getPPTSR(), 3));
        });
    }

    /**
     * Method for testing pre-eq analysis. Minimal information set is provided for each test datum.
     */
    @Test
    void testPreEqAnalysis() {
        TestBook.getPreEqTests().forEach(testStructure -> {
            double[] expectedICFR = testStructure.getDaICFR();
            PreEqData ped = new DefaultPreEqData(testStructure.getPreEqString());
            PreEqAnalysis pea = new PreEqAnalysis(ped);
            double[] icfr = pea.getInChannelFrequencyResponseMagnitude();
            LOG.info("It took {} ns for FFT preparation and calculation.", pea.getElapsedTime());
            LOG.info("ICFR: {}", icfr);
            for (int i = 0; i < icfr.length; i++) {
                Assertions.assertEquals(expectedICFR[i], Precision.round(icfr[i], 4));
            }
            Signature signature = pea.getSignature(ChannelWidth.CW_US_6_4);
            LOG.info("Signature: {}", signature);
            Assertions.assertEquals(testStructure.getMicroReflection(), Precision.round(signature.getMicroReflection(), 3));
            Assertions.assertEquals(testStructure.getSeverity(), signature.getMicroReflectionSeverity().getName());
            Assertions.assertEquals(testStructure.getDelay(), Precision.round(signature.getDelay(), 1));
        });
    }

    /**
     * Method for testing the CableLabs three-point parabolic interpolation ({@link MathUtility#parabolicPeak}). Points in the test book
     * are evenly spaced; only the middle x value is used.
     */
    @Test
    void testMathParabolicInterpolation() {
        TestBook.getParabolicInterpolations().forEach(testParabolicInterpolation -> {
            double calculated = MathUtility.parabolicPeak(
                    testParabolicInterpolation.getMiddlePoint().getReal(),
                    testParabolicInterpolation.getLeftPoint().getImaginary(),
                    testParabolicInterpolation.getMiddlePoint().getImaginary(),
                    testParabolicInterpolation.getRightPoint().getImaginary());
            Assertions.assertEquals(testParabolicInterpolation.getExpectedInterpolation(), calculated);
        });
    }

    /**
     * Ground-truth test: echo delay estimated from a synthetic single-echo pre-eq string must match the delay the string was generated
     * from. Band-limited (default) method: within 0.15 T below 1.5 T and within 0.08 T from 1.5 T on; TDR distance and signature delay
     * must be consistent with it. CableLabs method: within 0.25 T when resolved, never resolved for echoes up to 1.25 T.
     */
    @Test
    void testEchoDelay() {
        List<TestEcho> allEchoes = new ArrayList<>(TestBook.getEchoes());
        allEchoes.addAll(TestBook.getLongEchoes());
        allEchoes.forEach(testEcho -> {
            PreEqAnalysis pea = new PreEqAnalysis(new DefaultPreEqData(testEcho.toPreEqString()));
            double expected = testEcho.getDelay();
            double tolerance = expected < 1.5d ? 0.15d : 0.08d;

            EchoEstimate echo = pea.getEchoEstimate(0, false);
            Assertions.assertTrue(echo.isResolved(), testEcho.toString());
            Assertions.assertEquals(expected, echo.getDelay(), tolerance, testEcho.toString());

            double metersPerT = MathUtility.getTDRSpeedFactor(ChannelWidth.CW_US_6_4.getSymRate());
            Assertions.assertEquals(expected * metersPerT, pea.getTDR(ChannelWidth.CW_US_6_4, 0, false), tolerance * metersPerT,
                    testEcho.toString());

            double nsPerT = 1000d / ChannelWidth.CW_US_6_4.getSymRate();
            Signature signature = pea.getSignature(ChannelWidth.CW_US_6_4);
            Assertions.assertTrue(signature.isDelayResolved(), testEcho.toString());
            Assertions.assertEquals(expected * nsPerT, signature.getDelay(), tolerance * nsPerT, testEcho.toString());

            EchoEstimate cableLabs = pea.getEchoEstimate(0, false, TdrMethod.CABLELABS_PARABOLIC);
            if (expected <= 1.25d) {
                Assertions.assertFalse(cableLabs.isResolved(), testEcho.toString());
            } else if (cableLabs.isResolved()) {
                Assertions.assertEquals(expected, cableLabs.getDelay(), 0.25d, testEcho.toString());
            }
        });
    }

    /**
     * Ground-truth test: echoes too close to the main tap cannot be located from T-spaced taps and must be reported as not resolved,
     * with the nominal one-symbol delay.
     */
    @Test
    void testSubSymbolEcho() {
        TestBook.getSubSymbolEchoes().forEach(testEcho -> {
            PreEqAnalysis pea = new PreEqAnalysis(new DefaultPreEqData(testEcho.toPreEqString()));
            EchoEstimate echo = pea.getEchoEstimate(0, false);
            Assertions.assertFalse(echo.isResolved(), testEcho.toString());
            Assertions.assertEquals(EchoEstimate.UNRESOLVED_DELAY, echo.getDelay(), testEcho.toString());
            Assertions.assertFalse(pea.getSignature(ChannelWidth.CW_US_6_4).isDelayResolved(), testEcho.toString());
        });
    }

    /**
     * Method for testing TDR calculation (default band-limited method) on real pre-eq strings.
     */
    @Test
    void testTDR() {
        TestBook.getPreEqTests().forEach(testStructure -> {
            PreEqData ped = new DefaultPreEqData(testStructure.getPreEqString());
            LOG.info("{}", ped.getPreEqString());

            PreEqAnalysis pea = new PreEqAnalysis(ped);
            double tdr = pea.getTDR(ChannelWidth.CW_US_6_4, 1, false);

            LOG.info("TDR: {}", tdr);
            Assertions.assertEquals(testStructure.getdTDR(), Precision.round(tdr, 2));
        });
    }
}
