package hr.avrbanac.docsis.lib;

import hr.avrbanac.docsis.lib.analysis.ChannelWidth;
import hr.avrbanac.docsis.lib.analysis.CorrelationBond;
import hr.avrbanac.docsis.lib.analysis.MicroReflectionBound;
import hr.avrbanac.docsis.lib.analysis.PreEqResponseSummary;
import hr.avrbanac.docsis.lib.struct.DefaultCoefficient;
import org.apache.commons.math3.complex.Complex;
import org.apache.commons.math3.complex.ComplexUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Helper class to enable multiple datum testing for each test method.
 */
public class TestBook {

    private static final List<TestPreEqStructure> preEqTests = new ArrayList<>();
    private static final List<TestCoefficientStructure> coefficientStructures = new ArrayList<>();
    private static final List<TestParabolicInterpolation> parabolicInterpolations = new ArrayList<>();
    private static final List<TestPreEqDecoding> preEqDecodings = new ArrayList<>();
    private static final List<TestPreEqError> preEqErrors = new ArrayList<>();
    private static final List<TestEcho> echoes = new ArrayList<>();
    private static final List<TestEcho> longEchoes = new ArrayList<>();
    private static final List<TestEcho> subSymbolEchoes = new ArrayList<>();
    private static final List<TestRatioLimit> ratioLimits = new ArrayList<>();
    private static final List<String> fftLayoutStrings = new ArrayList<>();
    private static final List<TestMtna> mtnaTests = new ArrayList<>();
    private static final List<TestPhyBound> phyBounds = new ArrayList<>();
    private static final List<TestResponseSummary> responseSummaries = new ArrayList<>();
    private static final List<TestChannel> invarianceChannels = new ArrayList<>();
    private static final List<TestCorrelation> correlations = new ArrayList<>();
    private static final List<String> groupingCms = new ArrayList<>();
    private static final List<List<Integer>> expectedGroups = new ArrayList<>();

    static {
        //****************************
        // ALL PRE-EQUALIZATION TESTS:
        //****************************
        preEqTests.add(new TestPreEqStructure.Builder()
                .setPreEqData("080118000004fffdfffbfffafffdfffd00070004fff800000017ffffffd6ffe807f7fff9ff8aff94fff700280011ffecfff700190006fff5fffcffff000dfffb0001000100040004fff600070007fffb00000008fffffffe00000004fffcffff00080000", 8, 24, 1)
                .setLongMetrics(4157570L, 2047L, 4190209L, 3103L, 29455L, 4190128L)
                .setDBMetrics(0.034d, 21.062d, -21.096d, -31.304d, -21.531d, -9.774d, -10.388d)
                // v0.5.0 band-limited method: echo at 1.014 T * 25.47 m/T (6.4 MHz) = 25.82 m. Consistent with the CableLabs
                // CM-GL-PNMP-V03 6.6.4 reading (tap 9 dominant, ~1 T = 25.5 m). The method itself is validated by the ground-truth
                // echo tests; this real-string value is a regression check. History: 21.96 (pre-v0.3.4 algorithm), 12.2 (v0.3.4 -
                // v0.4.1 V2 interpolation, ~2x too short for echoes next to the main tap).
                .setdTDR(25.82d)
                .setDaICFR(new double[]{
                        0.5492d, 0.9645d, 1.1571d, 1.0260d, 0.8909d, 0.5997d, 0.5409d, 0.4252d,
                        0.2880d, -0.0535d, -0.1058d, -0.2230d, -0.3263d, -0.5362d, -0.5669d, -0.6914d,
                        -0.5617d, -0.5845d, -0.7247d, -0.7140d, -0.6001d, -0.6557d, -0.6870d, -0.6488d,
                        -0.2410d, -0.2443d, -0.1699d, -0.0415d, 0.0545d, -0.0124d, 0.4373d, 0.2381d})
                // delay 198.0 ns = 1.014 T (v0.5.0 echo estimate); before v0.5.0 the coarse ICFR peak method reported 0
                // MR -19.205 since v0.5.1 (256-point zero-padded FFT); -19.339 with the undersampled 32-point ripple before
                .setSignature(-19.205d, "highMonitoringFrequency", 198.0d)
                .build());

        // Default string of the test app (preeq-view.fxml): MTNA 511 CM, strong echo between taps 10 and 11 (~2.6 T after the main
        // tap). REGRESSION VALUES (v0.5.0 output). Hand-checked: MTE = 494^2, MTC = 10log(262111/244036) = 0.31 dB, PPTSR from
        // taps 7 / 9 energies 740 / 689 = 0.31 dB; TDR 2.617 T * 25.47 m/T (CableLabs 6.6.4 method gives 2.72 T / 69.2 m).
        preEqTests.add(new TestPreEqStructure.Builder()
                .setPreEqData("08011800FFFF000000000001FFFEFFFD00030004FFFAFFFB00080009FFF0FFEA01EE0000FFEFFFEC0038FFD80055FFD7FFE20003001FFFE5FFFCFFFA0001FFFE0001FFF7FFFE0002FFFFFFFDFFFF000000000000FFFF0000000000000000000000000000", 8, 24, 1)
                .setLongMetrics(244036L, 511L, 261121L, 986L, 17089L, 262111L)
                .setDBMetrics(0.31d, 11.304d, -11.614d, -24.246d, -11.858d, -12.388d, 0.31d)
                .setdTDR(66.67d)
                .setDaICFR(new double[]{
                        -0.867d, -0.0421d, 1.2504d, 1.7045d, 1.151d, 0.0781d, -1.0563d, -1.8742d,
                        -2.3057d, -2.3728d, -2.044d, -1.4109d, -0.5198d, 0.627d, 1.8216d, 2.2687d,
                        1.6623d, 0.4953d, -0.7458d, -1.8261d, -2.5356d, -2.8753d, -2.7852d, -2.2839d,
                        -1.328d, -0.1983d, 1.045d, 2.0591d, 2.2617d, 1.6123d, 0.4746d, -0.544d})
                // MR -10.745 since v0.5.1 (256-point zero-padded FFT); -10.82 before
                .setSignature(-10.745d, "immediateActionRequired", 511.2d)
                .build());


        //***********************
        // ALL COEFFICIENT TESTS:
        //***********************
        coefficientStructures.add(new TestCoefficientStructure(
                new DefaultCoefficient(new byte[]{(byte) 0xff, (byte) 0xf0, (byte) 0x00, (byte) 0x11}, 0, true),
                -16, 17
        ));
        coefficientStructures.add(new TestCoefficientStructure(
                new DefaultCoefficient(new byte[]{(byte) 0x00, (byte) 0x04, (byte) 0xff, (byte) 0xfd}, 0, false),
                4, -3
        ));

        //***********************************
        // ALL PARABOLIC INTERPOLATION TESTS:
        //***********************************
        parabolicInterpolations.add(new TestParabolicInterpolation(
                new Complex(9, 35),
                new Complex(10, 40),
                new Complex(11, 29),
                9.8125d
        ));

        //*****************************************************************************************
        // ALL PRE-EQ DECODING TESTS (synthetic strings: main tap 8, only taps 7, 8 and 9 non-zero):
        //*****************************************************************************************
        // 4-nibble, MTNA 32767: all upper bytes < 0x80, but leading nibble of 0x7fff is set -> must NOT use 3-nibble decoding
        String mtna32767 = "0801180000000000000000000000000000000000000000000000000000100000"
                + "7fff000000200010000000000000000000000000000000000000000000000000"
                + "000000000000000000000000000000000000000000000000000000000000000000000000";
        preEqDecodings.add(new TestPreEqDecoding(mtna32767, 8, 32767, 0));
        preEqDecodings.add(new TestPreEqDecoding(mtna32767, 9, 32, 16));
        // 3-nibble, MTNA 2047: every leading nibble is zero -> 0x0ffe decodes as -2
        String threeNibble = "0801180000000000000000000000000000000000000000000000000000100000"
                + "07ff00000ffe0010000000000000000000000000000000000000000000000000"
                + "000000000000000000000000000000000000000000000000000000000000000000000000";
        preEqDecodings.add(new TestPreEqDecoding(threeNibble, 8, 2047, 0));
        preEqDecodings.add(new TestPreEqDecoding(threeNibble, 9, -2, 16));
        // 4-nibble, MTNA 2047: 0xfffe has the leading nibble set -> 4-nibble decoding, also -2
        String fourNibble = "0801180000000000000000000000000000000000000000000000000000100000"
                + "07ff0000fffe0010000000000000000000000000000000000000000000000000"
                + "000000000000000000000000000000000000000000000000000000000000000000000000";
        preEqDecodings.add(new TestPreEqDecoding(fourNibble, 8, 2047, 0));
        preEqDecodings.add(new TestPreEqDecoding(fourNibble, 9, -2, 16));

        //************************************************************************************************
        // ALL INVALID PRE-EQ STRING TESTS (valid synthetic string with exactly one header byte / char broken):
        //************************************************************************************************
        // header: main tap index | taps per symbol | forward taps (n) | reverse taps (m) -> RFC 4546 DocsEqualizerData
        String body = fourNibble.substring(8);
        preEqErrors.add(new TestPreEqError("reverse taps m=1", "08011801" + body,
                PreEqException.ErrorClass.REVERSE_TAP_COUNT_NOT_SUPPORTED));
        preEqErrors.add(new TestPreEqError("main tap 0", "00011800" + body,
                PreEqException.ErrorClass.MAIN_TAP_INDEX_OUT_OF_RANGE));
        preEqErrors.add(new TestPreEqError("main tap 1 (no pre-main tap)", "01011800" + body,
                PreEqException.ErrorClass.MAIN_TAP_INDEX_OUT_OF_RANGE));
        preEqErrors.add(new TestPreEqError("main tap 24 (no post-main tap)", "18011800" + body,
                PreEqException.ErrorClass.MAIN_TAP_INDEX_OUT_OF_RANGE));
        preEqErrors.add(new TestPreEqError("main tap 25", "19011800" + body,
                PreEqException.ErrorClass.MAIN_TAP_INDEX_OUT_OF_RANGE));
        preEqErrors.add(new TestPreEqError("main tap 0x80 (negative as signed byte)", "80011800" + body,
                PreEqException.ErrorClass.MAIN_TAP_INDEX_OUT_OF_RANGE));
        preEqErrors.add(new TestPreEqError("2 taps per symbol", "08021800" + body,
                PreEqException.ErrorClass.COEFFICIENT_PER_SYMBOL_MISMATCH));
        preEqErrors.add(new TestPreEqError("16 forward taps", "08011000" + body,
                PreEqException.ErrorClass.WRONG_TAP_COUNT));
        preEqErrors.add(new TestPreEqError("one byte short", fourNibble.substring(2),
                PreEqException.ErrorClass.STRING_MISMATCH_BYTE_SIZE));
        preEqErrors.add(new TestPreEqError("non-hex character", "080118zz" + body,
                PreEqException.ErrorClass.STRING_NOT_BYTE_REPRESENTATION));

        //******************************************************************************************************************
        // ALL GROUND-TRUTH ECHO TESTS (EchoChannelGenerator: single echo, main tap 8, amplitude 2047). Levels avoid the
        // CableLabs severity thresholds (-18 / -25 dBc, CM-GL-PNMP-V03 6.7.2). Long delays (>= 7.5 T) have no expected severity; their
        // MR level is checked since v0.5.1 (before, the 32-point ICFR undersampled their ripple and the level read up to ~1.9 dB low).
        //******************************************************************************************************************
        double[] delays = {0.9d, 1d, 1.1d, 1.25d, 1.5d, 1.75d, 2d, 2.4d, 3d, 3.3d, 4.6d, 5d, 5.7d};
        double[] phases = {0d, 2.1d, -1.2d};
        for (double delay : delays) {
            for (double phase : phases) {
                echoes.add(new TestEcho(delay, -15d, phase, "immediateActionRequired"));
                echoes.add(new TestEcho(delay, -21.5d, phase, "highMonitoringFrequency"));
                echoes.add(new TestEcho(delay, -30d, phase, "noActionRequired"));
            }
        }
        double[] longDelays = {7.5d, 9.2d, 12.3d, 15d};
        for (double delay : longDelays) {
            for (double phase : phases) {
                longEchoes.add(new TestEcho(delay, -15d, phase, null));
                longEchoes.add(new TestEcho(delay, -30d, phase, null));
            }
        }
        //*********************************************************************************************************************
        // ALL dB RATIO EDGE CASES (zero energy on one or both sides; values limited to +-100 dB, 0 dB if both sides are zero):
        // synthetic strings, main tap 8 = 0x07ff, other taps as listed (0x0010 = 16, 0x0020 = 32 real part)
        //*********************************************************************************************************************
        ratioLimits.add(new TestRatioLimit("no pre-main energy",
                synthetic(new int[]{8, 9, 11}, new String[]{"07ff0000", "00200000", "00100000"}), -100d, -100d, -100d));
        ratioLimits.add(new TestRatioLimit("tap 9 empty, pre and post energy equal",
                synthetic(new int[]{7, 8, 11}, new String[]{"00100000", "07ff0000", "00100000"}), 0d, null, 100d));
        ratioLimits.add(new TestRatioLimit("clean string (main tap only)",
                synthetic(new int[]{8}, new String[]{"07ff0000"}), 0d, -100d, 0d));
        ratioLimits.add(new TestRatioLimit("taps 7 and 9 empty",
                synthetic(new int[]{5, 8, 11}, new String[]{"00100000", "07ff0000", "00100000"}), 0d, null, 0d));

        //*****************************************************************************************************************
        // ALL FFT LAYOUT TESTS: both FFT input layouts must give the same ICFR magnitude (a shift of the taps in the FFT input
        // only adds a linear phase). Main taps 6 and 13 matter: MAIN_TAP_MIDDLE used to be correct only for main tap 8.
        //*****************************************************************************************************************
        preEqTests.forEach(test -> fftLayoutStrings.add(test.getPreEqString()));
        fftLayoutStrings.add(EchoChannelGenerator.singleEcho(2.4d, -18d, 1.1d, 6, 2047));
        fftLayoutStrings.add(EchoChannelGenerator.singleEcho(3.3d, -22d, -0.7d, 13, 2047));
        fftLayoutStrings.add(EchoChannelGenerator.singleEcho(1.6d, -15d, 0.4d, 8, 511));

        //*****************************************************************************************************************
        // ALL MTNA TESTS: strings generated with a known CM amplitude (2^n - 1, 511 ... 32767; CM-GL-PNMP-V03 Table 3 lists
        // 511 / 1023 / 2047, 32767 is seen in the field). Both normalizations: main tap at full amplitude (total energy above
        // amplitude^2) and total energy = amplitude^2 (main tap below amplitude, as in the real-world strings).
        //*****************************************************************************************************************
        int[] amplitudes = {511, 1023, 2047, 4095, 8191, 16383, 32767};
        double[] mtnaEchoLevels = {-30d, -20d, -15d, -10d};
        for (int amplitude : amplitudes) {
            for (EchoChannelGenerator.Normalization normalization : EchoChannelGenerator.Normalization.values()) {
                for (double level : mtnaEchoLevels) {
                    mtnaTests.add(new TestMtna(
                            "amplitude " + amplitude + ", " + normalization + ", echo " + level + " dB",
                            EchoChannelGenerator.singleEcho(2.4d, level, 0.7d, 8, amplitude, normalization),
                            amplitude));
                }
            }
        }

        //*****************************************************************************************************************
        // ALL PHY MICRO-REFLECTION BOUND TESTS (CM-SP-PHYv3.0 Table 5-2: -10 dBc <= 0.5 us, -20 dBc <= 1.0 us, -30 dBc beyond).
        // T = 195.3 ns at 6.4 MHz, 390.6 ns at 3.2 MHz. Delays >= 10 % away from 0.5 / 1.0 us, levels 3 dB from the bound.
        //*****************************************************************************************************************
        Object[][] phyCases = {
            // delay T, channel width, expected bound
            {1.5d, ChannelWidth.CW_US_6_4, MicroReflectionBound.UP_TO_0_5_US},     // 293 ns
            {2.0d, ChannelWidth.CW_US_6_4, MicroReflectionBound.UP_TO_0_5_US},     // 391 ns
            {4.0d, ChannelWidth.CW_US_6_4, MicroReflectionBound.UP_TO_1_0_US},     // 781 ns
            {7.5d, ChannelWidth.CW_US_6_4, MicroReflectionBound.ABOVE_1_0_US},     // 1465 ns
            {1.0d, ChannelWidth.CW_US_3_2, MicroReflectionBound.UP_TO_0_5_US},     // 391 ns
            {2.0d, ChannelWidth.CW_US_3_2, MicroReflectionBound.UP_TO_1_0_US},     // 781 ns
            {4.0d, ChannelWidth.CW_US_3_2, MicroReflectionBound.ABOVE_1_0_US}};    // 1563 ns
        for (Object[] phyCase : phyCases) {
            MicroReflectionBound bound = (MicroReflectionBound) phyCase[2];
            for (double phase : new double[]{0d, 2.1d}) {
                phyBounds.add(new TestPhyBound(new TestEcho((double) phyCase[0], bound.getLevelDbc() + 3d, phase, null),
                        (ChannelWidth) phyCase[1], bound, false));
                phyBounds.add(new TestPhyBound(new TestEcho((double) phyCase[0], bound.getLevelDbc() - 3d, phase, null),
                        (ChannelWidth) phyCase[1], bound, true));
            }
        }

        //*****************************************************************************************************************
        // ALL EQUALIZER RESPONSE SUMMARY TESTS (DOCSIS 3.1 summary values: amplitude / group delay mean, slope, ripple).
        // Ground truth in closed form; the equalizer is the inverse of the channel, so slopes have the opposite sign.
        //*****************************************************************************************************************
        for (ChannelWidth cw : ChannelWidth.values()) {
            double symRate = cw.getSymRate();
            double symbolNs = 1000d / symRate;
            // single echo r at tau: group delay ripple p-p = 2 tau r / (1 - r^2), amplitude ripple p-p = 20 log((1 + r) / (1 - r)).
            // 10 % tolerance: the ripple is measured after removing the fitted slope, which also takes some ripple over a partial
            // period (measured: up to ~7 %)
            for (double delay : new double[]{2d, 3.3d, 5.7d}) {
                for (double level : new double[]{-15d, -20d, -30d}) {
                    double r = Math.pow(10d, level / 20d);
                    String echo = EchoChannelGenerator.singleEcho(delay, level, 0.7d);
                    String name = "echo " + delay + " T " + level + " dB";
                    double gdRipple = 2d * delay * r / (1d - r * r) * symbolNs;
                    double ampRipple = 20d * Math.log10((1d + r) / (1d - r));
                    responseSummaries.add(new TestResponseSummary(name, echo, cw, "group delay ripple p-p",
                            PreEqResponseSummary::getGroupDelayRipplePeakToPeak, gdRipple, 0.1d * gdRipple));
                    responseSummaries.add(new TestResponseSummary(name, echo, cw, "amplitude ripple p-p",
                            PreEqResponseSummary::getAmplitudeRipplePeakToPeak, ampRipple, 0.1d * ampRipple));
                }
            }
            // amplitude tilt of the channel: s dB per symbol rate -> equalizer slope -s / Rs dB/MHz (2 %), ripple ~0
            for (double tilt : new double[]{2d, 5d}) {
                String tilted = EchoChannelGenerator.fromChannelResponse(f -> new Complex(Math.pow(10d, tilt * f / 20d)));
                String name = "amplitude tilt " + tilt + " dB per Rs";
                double slope = -tilt / symRate;
                responseSummaries.add(new TestResponseSummary(name, tilted, cw, "amplitude slope",
                        PreEqResponseSummary::getAmplitudeSlope, slope, 0.02d * Math.abs(slope)));
                responseSummaries.add(new TestResponseSummary(name, tilted, cw, "amplitude ripple p-p",
                        PreEqResponseSummary::getAmplitudeRipplePeakToPeak, 0d, 0.1d));
            }
            // linear group delay of the channel (quadratic phase): tau(f) = D f, D in T per symbol rate -> equalizer slope
            // -D * T / Rs ns/MHz (2 %), mean 0 (main tap reference, within 1 ns)
            for (double dispersion : new double[]{1d, 2d}) {
                String dispersive = EchoChannelGenerator.fromChannelResponse(
                        f -> new Complex(Math.cos(-Math.PI * dispersion * f * f), Math.sin(-Math.PI * dispersion * f * f)));
                String name = "group delay slope " + dispersion + " T per Rs";
                double slope = -dispersion * symbolNs / symRate;
                responseSummaries.add(new TestResponseSummary(name, dispersive, cw, "group delay slope",
                        PreEqResponseSummary::getGroupDelaySlope, slope, 0.02d * Math.abs(slope)));
                responseSummaries.add(new TestResponseSummary(name, dispersive, cw, "group delay mean",
                        PreEqResponseSummary::getGroupDelayMean, 0d, 1d));
            }
            // clean channel: flat response, 0 dB (main tap = MTNA), no group delay
            String clean = EchoChannelGenerator.fromChannelResponse(f -> Complex.ONE);
            responseSummaries.add(new TestResponseSummary("clean channel", clean, cw, "amplitude mean",
                    PreEqResponseSummary::getAmplitudeMean, 0d, 0.05d));
            responseSummaries.add(new TestResponseSummary("clean channel", clean, cw, "amplitude ripple p-p",
                    PreEqResponseSummary::getAmplitudeRipplePeakToPeak, 0d, 0.05d));
            responseSummaries.add(new TestResponseSummary("clean channel", clean, cw, "group delay mean",
                    PreEqResponseSummary::getGroupDelayMean, 0d, 1d));
            responseSummaries.add(new TestResponseSummary("clean channel", clean, cw, "group delay ripple p-p",
                    PreEqResponseSummary::getGroupDelayRipplePeakToPeak, 0d, 1d));
        }

        //*****************************************************************************************************************
        // ALL AMPLITUDE / ENCODING INVARIANCE CHANNELS: each is generated at amplitudes 511 / 1023 / 2047 / 32767, with main-tap
        // and total-energy normalization, 4- and 3-nibble encoding (3-nibble up to 2047). Ratio metrics must not depend on that.
        //*****************************************************************************************************************
        invarianceChannels.add(new TestChannel("echo 1.5 T -15 dB", echoResponse(1.5d, -15d, 0.7d)));
        invarianceChannels.add(new TestChannel("echo 3.3 T -25 dB", echoResponse(3.3d, -25d, 2.1d)));
        invarianceChannels.add(new TestChannel("echo 5.7 T -20 dB", echoResponse(5.7d, -20d, -1.2d)));
        invarianceChannels.add(new TestChannel("tilt 3 dB per Rs + echo 2.4 T -20 dB",
                f -> new Complex(Math.pow(10d, 3d * f / 20d)).multiply(echoResponse(2.4d, -20d, 0.3d).apply(f))));
        invarianceChannels.add(new TestChannel("group delay slope 1.5 T per Rs",
                f -> new Complex(Math.cos(-Math.PI * 1.5d * f * f), Math.sin(-Math.PI * 1.5d * f * f))));

        //*****************************************************************************************************************
        // ALL CM RESPONSE MATCHING TESTS (CM-GL-PNMP-V03 6.7.6.2 frequency domain division, 32 points, main tap at index 0).
        // Same echo delay tau, echo a in CM A and b in CM B: the quotient of the equalizers is (1 + b e) / (1 + a e) =
        // 1 + (b - a) e (1 - a e + ...), so the match is exactly 10 log((1 - |a|^2) / |b - a|^2) for an integer tau.
        //*****************************************************************************************************************
        String cmX = EchoChannelGenerator.fromChannelResponse(echoResponse(3d, -20d, 0.5d), 2047,
                EchoChannelGenerator.Normalization.TOTAL_ENERGY, EchoChannelGenerator.Encoding.FOUR_NIBBLE);
        correlations.add(new TestCorrelation("identical CMs", cmX, cmX, 0, CorrelationBond.STRONG, 100d, 1e-9));
        correlations.add(new TestCorrelation("same channel, 511 main-tap 3-nibble vs 32767 total-energy 4-nibble",
                EchoChannelGenerator.fromChannelResponse(echoResponse(3d, -20d, 0.5d), 511,
                        EchoChannelGenerator.Normalization.MAIN_TAP, EchoChannelGenerator.Encoding.THREE_NIBBLE),
                EchoChannelGenerator.fromChannelResponse(echoResponse(3d, -20d, 0.5d), 32767,
                        EchoChannelGenerator.Normalization.TOTAL_ENERGY, EchoChannelGenerator.Encoding.FOUR_NIBBLE),
                0, CorrelationBond.STRONG, null, 0d));
        correlations.add(new TestCorrelation("same channel, main tap 6 vs main tap 8",
                EchoChannelGenerator.singleEcho(3d, -20d, 0.5d, 6, 2047), EchoChannelGenerator.singleEcho(3d, -20d, 0.5d),
                0, CorrelationBond.STRONG, null, 0d));
        double[][] echoPairs = {{-20d, 0.5d, -22d, 0.5d}, {-20d, 0.5d, -20d, 1.0d}, {-20d, 0.5d, -26d, 0.5d}, {-15d, 0d, -20d, 0d},
                {-20d, 0.5d, -20d, 0.6d}};
        for (double[] pair : echoPairs) {
            Complex ea = ComplexUtils.polar2Complex(Math.pow(10d, pair[0] / 20d), pair[1]);
            Complex eb = ComplexUtils.polar2Complex(Math.pow(10d, pair[2] / 20d), pair[3]);
            double match = 10d * Math.log10((1d - ea.abs() * ea.abs()) / Math.pow(eb.subtract(ea).abs(), 2));
            CorrelationBond bond = match >= 25d ? CorrelationBond.STRONG : match >= 18d ? CorrelationBond.WEAK : CorrelationBond.NONE;
            correlations.add(new TestCorrelation(String.format("same 3 T echo, %.0f dB / %.1f rad vs %.0f dB / %.1f rad", pair[0],
                    pair[1], pair[2], pair[3]), generateEnergy(echoResponse(3d, pair[0], pair[1])),
                    generateEnergy(echoResponse(3d, pair[2], pair[3])), 0, bond, match, 0.2d));
        }
        correlations.add(new TestCorrelation("different echo delays 2 T vs 5 T", generateEnergy(echoResponse(2d, -15d, 0.5d)),
                generateEnergy(echoResponse(5d, -15d, 0.5d)), 0, CorrelationBond.NONE, null, 0d));
        // a CM with the shared plant echo plus its own in-home echo at 1 T matches only with the close-in taps zeroed
        String plantX = generateEnergy(echoResponse(4d, -15d, 0.5d));
        String plantXInHome = generateEnergy(f -> echoResponse(4d, -15d, 0.5d).apply(f).multiply(echoResponse(1d, -15d, 1.3d).apply(f)));
        String plantZInHome = generateEnergy(f -> echoResponse(6d, -15d, 0.5d).apply(f).multiply(echoResponse(1d, -15d, 1.3d).apply(f)));
        correlations.add(new TestCorrelation("plant echo vs plant echo + in-home echo, nothing zeroed", plantX, plantXInHome, 0,
                CorrelationBond.NONE, null, 0d));
        correlations.add(new TestCorrelation("plant echo vs plant echo + in-home echo, close-in taps +-1 zeroed", plantX, plantXInHome,
                1, CorrelationBond.STRONG, null, 0d));
        correlations.add(new TestCorrelation("control: plant echo vs other plant echo + in-home echo, close-in taps +-1 zeroed", plantX,
                plantZInHome, 1, CorrelationBond.NONE, null, 0d));

        // grouping (close-in taps +-1 zeroed): plant echo X shared by CMs 0, 1 (511, 3-nibble), 2 (plus in-home echo); plant echo Y
        // shared by CMs 3, 4 (1023); CM 5 is clean (not grouped); CM 6 has its own echo (a group of one)
        groupingCms.add(plantX);
        groupingCms.add(EchoChannelGenerator.fromChannelResponse(echoResponse(4d, -15d, 0.5d), 511,
                EchoChannelGenerator.Normalization.MAIN_TAP, EchoChannelGenerator.Encoding.THREE_NIBBLE));
        groupingCms.add(plantXInHome);
        groupingCms.add(generateEnergy(echoResponse(6d, -18d, -1d)));
        groupingCms.add(EchoChannelGenerator.fromChannelResponse(echoResponse(6d, -18d, -1d), 1023,
                EchoChannelGenerator.Normalization.TOTAL_ENERGY, EchoChannelGenerator.Encoding.FOUR_NIBBLE));
        groupingCms.add(generateEnergy(f -> Complex.ONE));
        groupingCms.add(generateEnergy(echoResponse(2d, -15d, 2d)));
        expectedGroups.add(java.util.Arrays.asList(0, 1, 2));
        expectedGroups.add(java.util.Arrays.asList(3, 4));
        expectedGroups.add(java.util.Collections.singletonList(6));

        // echoes too close to the main tap to be located from T-spaced taps (must be reported as not resolved)
        double[] subSymbolDelays = {0.3d, 0.5d};
        for (double delay : subSymbolDelays) {
            for (double phase : phases) {
                subSymbolEchoes.add(new TestEcho(delay, -15d, phase, null));
                subSymbolEchoes.add(new TestEcho(delay, -30d, phase, null));
            }
        }
    }

    /**
     * Returns statically defined data for pre-eq structure test.
     * @return {@link List} of {@link TestPreEqStructure} data
     */
    public static List<TestPreEqStructure> getPreEqTests() {
        return preEqTests;
    }

    /**
     * Returns statically defined data for pre-eq coefficient structure test.
     * @return {@link List} of {@link TestCoefficientStructure} data
     */
    public static List<TestCoefficientStructure> getCoefficientStructures() {
        return coefficientStructures;
    }

    /**
     * Returns statically defined data for pre-eq parabolic interpolation algorithm test.
     * @return {@link List} of {@link TestParabolicInterpolation} data
     */
    public static List<TestParabolicInterpolation> getParabolicInterpolations() {
        return parabolicInterpolations;
    }

    /**
     * Returns statically defined data for pre-eq string decoding (3-nibble vs 4-nibble) test.
     * @return {@link List} of {@link TestPreEqDecoding} data
     */
    public static List<TestPreEqDecoding> getPreEqDecodings() {
        return preEqDecodings;
    }

    /**
     * Returns statically defined data for invalid pre-eq string test.
     * @return {@link List} of {@link TestPreEqError} data
     */
    public static List<TestPreEqError> getPreEqErrors() {
        return preEqErrors;
    }

    /**
     * Returns statically defined ground-truth echo test data.
     * @return {@link List} of {@link TestEcho} data
     */
    public static List<TestEcho> getEchoes() {
        return echoes;
    }

    /**
     * Returns statically defined CM response matching test data.
     * @return {@link List} of {@link TestCorrelation} data
     */
    public static List<TestCorrelation> getCorrelations() {
        return correlations;
    }

    /**
     * Returns the pre-eq strings of the CMs used for the grouping test.
     * @return {@link List} of pre-eq strings
     */
    public static List<String> getGroupingCms() {
        return groupingCms;
    }

    /**
     * Returns the expected groups (indices into {@link #getGroupingCms()}) for the grouping test.
     * @return {@link List} of groups
     */
    public static List<List<Integer>> getExpectedGroups() {
        return expectedGroups;
    }

    /**
     * Generates a pre-eq string for the channel response with amplitude 2047, total-energy normalization and 4-nibble encoding.
     * @param response {@link java.util.function.DoubleFunction} H(f)
     * @return {@link String} pre-eq string
     */
    private static String generateEnergy(final java.util.function.DoubleFunction<Complex> response) {
        return EchoChannelGenerator.fromChannelResponse(response, 2047, EchoChannelGenerator.Normalization.TOTAL_ENERGY,
                EchoChannelGenerator.Encoding.FOUR_NIBBLE);
    }

    /**
     * Returns statically defined channels for the amplitude / encoding invariance test.
     * @return {@link List} of {@link TestChannel} data
     */
    public static List<TestChannel> getInvarianceChannels() {
        return invarianceChannels;
    }

    /**
     * Frequency response of a channel with a single echo: H(f) = 1 + r e^(j (phase - 2 pi f delay)).
     * @param delay double echo delay in symbol periods (T)
     * @param levelDb double echo level in dB
     * @param phase double echo phase in radians
     * @return {@link java.util.function.DoubleFunction} H(f), f in units of the symbol rate
     */
    private static java.util.function.DoubleFunction<Complex> echoResponse(
            final double delay,
            final double levelDb,
            final double phase) {

        double r = Math.pow(10d, levelDb / 20d);
        return f -> new Complex(1d + r * Math.cos(phase - 2 * Math.PI * f * delay), r * Math.sin(phase - 2 * Math.PI * f * delay));
    }

    /**
     * Returns statically defined equalizer response summary test data.
     * @return {@link List} of {@link TestResponseSummary} data
     */
    public static List<TestResponseSummary> getResponseSummaries() {
        return responseSummaries;
    }

    /**
     * Returns statically defined PHY micro-reflection bound test data.
     * @return {@link List} of {@link TestPhyBound} data
     */
    public static List<TestPhyBound> getPhyBounds() {
        return phyBounds;
    }

    /**
     * Returns statically defined MTNA test data.
     * @return {@link List} of {@link TestMtna} data
     */
    public static List<TestMtna> getMtnaTests() {
        return mtnaTests;
    }

    /**
     * Returns pre-eq strings used to compare the two FFT input layouts.
     * @return {@link List} of pre-eq strings
     */
    public static List<String> getFftLayoutStrings() {
        return fftLayoutStrings;
    }

    /**
     * Returns statically defined dB ratio metric edge cases.
     * @return {@link List} of {@link TestRatioLimit} data
     */
    public static List<TestRatioLimit> getRatioLimits() {
        return ratioLimits;
    }

    /**
     * Builds a synthetic 24-tap pre-eq string (main tap 8) with the given taps set and all other taps zero.
     * @param tapIndices int array of tap indices (not array indices)
     * @param tapValues {@link String} array of 8 hex chars per tap (real, imaginary)
     * @return {@link String} 200 hex chars pre-eq string
     */
    private static String synthetic(
            final int[] tapIndices,
            final String[] tapValues) {

        StringBuilder sb = new StringBuilder("08011800");
        for (int tap = 1; tap <= 24; tap++) {
            String value = "00000000";
            for (int i = 0; i < tapIndices.length; i++) {
                if (tapIndices[i] == tap) value = tapValues[i];
            }
            sb.append(value);
        }

        return sb.toString();
    }

    /**
     * Returns statically defined ground-truth echo test data with long delays (used for the delay test only).
     * @return {@link List} of {@link TestEcho} data
     */
    public static List<TestEcho> getLongEchoes() {
        return longEchoes;
    }

    /**
     * Returns statically defined ground-truth echoes that are too close to the main tap to be resolved.
     * @return {@link List} of {@link TestEcho} data
     */
    public static List<TestEcho> getSubSymbolEchoes() {
        return subSymbolEchoes;
    }
}
