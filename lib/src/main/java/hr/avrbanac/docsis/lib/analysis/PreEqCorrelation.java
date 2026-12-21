package hr.avrbanac.docsis.lib.analysis;

import hr.avrbanac.docsis.lib.struct.Coefficient;
import hr.avrbanac.docsis.lib.struct.DefaultPreEqData;
import hr.avrbanac.docsis.lib.struct.PreEqData;
import org.apache.commons.math3.complex.Complex;
import org.apache.commons.math3.transform.DftNormalization;
import org.apache.commons.math3.transform.FastFourierTransformer;
import org.apache.commons.math3.transform.TransformType;

import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 * Signature matching ("correlation") of pre-equalizer responses, CableLabs CM-GL-PNMP-V03 sections 6.7.5 and 6.7.6. A plant impairment
 * in hardline plant usually affects several CMs, which then show the same or a similar equalizer response; grouping CMs with matching
 * responses locates the shared impairment (CMs with an echo inside one home do not match their neighbours).
 * </p>
 * <p>
 * Frequency domain division method (6.7.6.2): the 24 taps of each CM are zero-padded to a 32-point FFT with the main tap rotated to
 * index 0, the response of CM A is divided by the response of CM B point by point, and a 32-point inverse FFT gives the impulse
 * response of the quotient. Identical responses give a single main tap; the match value is the ratio (dB) of the main tap energy to
 * the energy of all other taps. Close-in taps on either side of the main tap can be zeroed first, so that a CM with an additional
 * in-home echo still matches the CMs that share its hardline echo.
 * </p>
 * <p>
 * The CMs must be on the same logical upstream channel (same center frequency and channel width, step 3 of 6.7.6.1); this is the
 * caller's responsibility, the pre-eq data does not carry the channel. The CM amplitude, coefficient normalization and encoding do not
 * matter (the match is a ratio).
 * </p>
 */
public final class PreEqCorrelation {

    /**
     * Lowest match (dB) for a {@link CorrelationBond#WEAK} bond: the "good match" threshold of the 20-CM example (CM-GL-PNMP-V03 6.7.6.1,
     * Table 21: 18 dB or greater).
     */
    public static final double DEFAULT_WEAK_THRESHOLD_DB = 18d;

    /**
     * Lowest match (dB) for a {@link CorrelationBond#STRONG} bond: the threshold suggested for the frequency domain division method
     * (CM-GL-PNMP-V03 6.7.6.2: "such as 25 dB"; the guide recommends keeping it adjustable).
     */
    public static final double DEFAULT_STRONG_THRESHOLD_DB = 25d;

    /**
     * CMs whose own MTR is at least this value (dB) have no serious echo and are left out of the grouping (CM-GL-PNMP-V03 6.7.6.1
     * step 3: "such as 25 dB"); otherwise all clean CMs would match each other.
     */
    public static final double DEFAULT_UNIMPAIRED_MTR_DB = 25d;

    /**
     * FFT size of the matching (CM-GL-PNMP-V03 6.7.6.2: 24 taps zero-padded to 32).
     */
    private static final int MATCH_FFT_SIZE = 32;

    private PreEqCorrelation() { }

    /**
     * Compares two CMs with the default thresholds and no close-in taps zeroed.
     * @param a {@link PreEqData} of CM A
     * @param b {@link PreEqData} of CM B
     * @return {@link CorrelationResult} match value and bond
     */
    public static CorrelationResult compare(
            final PreEqData a,
            final PreEqData b) {

        return compare(a, b, 0);
    }

    /**
     * Compares two CMs with the default thresholds.
     * @param a {@link PreEqData} of CM A
     * @param b {@link PreEqData} of CM B
     * @param closeInTaps int number of taps on each side of the main tap that are zeroed before the comparison (0 = none), to ignore
     * short in-home echoes
     * @return {@link CorrelationResult} match value and bond
     */
    public static CorrelationResult compare(
            final PreEqData a,
            final PreEqData b,
            final int closeInTaps) {

        return compare(a, b, closeInTaps, DEFAULT_WEAK_THRESHOLD_DB, DEFAULT_STRONG_THRESHOLD_DB);
    }

    /**
     * Compares two CMs with the frequency domain division method (CM-GL-PNMP-V03 6.7.6.2).
     * @param a {@link PreEqData} of CM A
     * @param b {@link PreEqData} of CM B
     * @param closeInTaps int number of taps on each side of the main tap that are zeroed before the comparison (0 = none)
     * @param weakThresholdDb double lowest match (dB) for a {@link CorrelationBond#WEAK} bond
     * @param strongThresholdDb double lowest match (dB) for a {@link CorrelationBond#STRONG} bond
     * @return {@link CorrelationResult} match value and bond
     */
    public static CorrelationResult compare(
            final PreEqData a,
            final PreEqData b,
            final int closeInTaps,
            final double weakThresholdDb,
            final double strongThresholdDb) {

        FastFourierTransformer transformer = new FastFourierTransformer(DftNormalization.STANDARD);
        Complex[] responseA = transformer.transform(mainTapFirst(a, closeInTaps), TransformType.FORWARD);
        Complex[] responseB = transformer.transform(mainTapFirst(b, closeInTaps), TransformType.FORWARD);

        Complex[] quotient = new Complex[MATCH_FFT_SIZE];
        for (int f = 0; f < MATCH_FFT_SIZE; f++) {
            if (responseB[f].abs() == 0d) {
                // B has a spectral null where A has not: no meaningful quotient, no match
                return new CorrelationResult(-DefaultPreEqData.RATIO_DB_LIMIT, weakThresholdDb, strongThresholdDb);
            }
            quotient[f] = responseA[f].divide(responseB[f]);
        }

        Complex[] impulse = transformer.transform(quotient, TransformType.INVERSE);
        double mainEnergy = impulse[0].abs() * impulse[0].abs();
        double otherEnergy = 0d;
        for (int n = 1; n < MATCH_FFT_SIZE; n++) {
            otherEnergy += impulse[n].abs() * impulse[n].abs();
        }

        double match = otherEnergy == 0d
                ? DefaultPreEqData.RATIO_DB_LIMIT
                : Math.max(-DefaultPreEqData.RATIO_DB_LIMIT, Math.min(DefaultPreEqData.RATIO_DB_LIMIT,
                10 * Math.log10(mainEnergy / otherEnergy)));

        return new CorrelationResult(match, weakThresholdDb, strongThresholdDb);
    }

    /**
     * Builds the symmetric match matrix of a group of CMs (CM-GL-PNMP-V03 6.7.6.1 steps 4 and 5): element [i][j] is the match of CM i
     * against CM j; pairs are forced to agree by taking the better of the two directions. The diagonal is the +100 dB limit.
     * @param cms {@link List} of {@link PreEqData} of CMs on the same logical channel
     * @param closeInTaps int number of taps on each side of the main tap zeroed before each comparison
     * @return double[][] symmetric match matrix in dB
     */
    public static double[][] matchMatrix(
            final List<PreEqData> cms,
            final int closeInTaps) {

        int n = cms.size();
        double[][] matrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            matrix[i][i] = DefaultPreEqData.RATIO_DB_LIMIT;
            for (int j = i + 1; j < n; j++) {
                double forward = compare(cms.get(i), cms.get(j), closeInTaps).getMatch();
                double backward = compare(cms.get(j), cms.get(i), closeInTaps).getMatch();
                matrix[i][j] = Math.max(forward, backward);
                matrix[j][i] = matrix[i][j];
            }
        }

        return matrix;
    }

    /**
     * Groups CMs with matching responses (CM-GL-PNMP-V03 6.7.6.1 step 6, strategy "remove CMs from the pool once they are in a
     * group"). CMs without a serious echo (own MTR at least {@code unimpairedMtrDb}) are left out (step 3). In list order, each CM
     * still in the pool starts a group with every pooled CM it matches at {@code thresholdDb} or more. Groups of a single CM are kept:
     * an impaired CM that matches nobody most likely has its impairment in the home or drop.
     * @param cms {@link List} of {@link PreEqData} of CMs on the same logical channel
     * @param closeInTaps int number of taps on each side of the main tap zeroed before each comparison
     * @param thresholdDb double lowest match (dB) for two CMs to be in the same group
     * @param unimpairedMtrDb double CMs with MTR at or above this value are not grouped
     * @return {@link List} of groups, each a {@link List} of indices into {@code cms}
     */
    public static List<List<Integer>> groups(
            final List<PreEqData> cms,
            final int closeInTaps,
            final double thresholdDb,
            final double unimpairedMtrDb) {

        double[][] matrix = matchMatrix(cms, closeInTaps);
        boolean[] pooled = new boolean[cms.size()];
        for (int i = 0; i < cms.size(); i++) {
            pooled[i] = cms.get(i).getMTR() < unimpairedMtrDb;
        }

        List<List<Integer>> groups = new ArrayList<>();
        for (int i = 0; i < cms.size(); i++) {
            if (!pooled[i]) continue;
            List<Integer> group = new ArrayList<>();
            for (int j = i; j < cms.size(); j++) {
                if (pooled[j] && matrix[i][j] >= thresholdDb) {
                    group.add(j);
                    pooled[j] = false;
                }
            }
            groups.add(group);
        }

        return groups;
    }

    /**
     * Groups CMs with the default thresholds: STRONG match ({@link #DEFAULT_STRONG_THRESHOLD_DB}), unimpaired MTR
     * {@link #DEFAULT_UNIMPAIRED_MTR_DB}.
     * @param cms {@link List} of {@link PreEqData} of CMs on the same logical channel
     * @param closeInTaps int number of taps on each side of the main tap zeroed before each comparison
     * @return {@link List} of groups, each a {@link List} of indices into {@code cms}
     */
    public static List<List<Integer>> groups(
            final List<PreEqData> cms,
            final int closeInTaps) {

        return groups(cms, closeInTaps, DEFAULT_STRONG_THRESHOLD_DB, DEFAULT_UNIMPAIRED_MTR_DB);
    }

    /**
     * FFT input of size {@link #MATCH_FFT_SIZE}: taps placed relative to the main tap (main tap at index 0, pre-main taps wrapped to
     * the end), close-in taps zeroed, the rest zero.
     */
    private static Complex[] mainTapFirst(
            final PreEqData data,
            final int closeInTaps) {

        Complex[] input = new Complex[MATCH_FFT_SIZE];
        for (int i = 0; i < MATCH_FFT_SIZE; i++) {
            input[i] = Complex.ZERO;
        }

        List<Coefficient> coefficients = data.getCoefficients();
        int mainPtr = data.getMainTapIndex() - 1;
        for (int k = 0; k < coefficients.size(); k++) {
            int offset = k - mainPtr;
            if (offset != 0 && Math.abs(offset) <= closeInTaps) continue;
            int index = ((offset % MATCH_FFT_SIZE) + MATCH_FFT_SIZE) % MATCH_FFT_SIZE;
            input[index] = new Complex(coefficients.get(k).getReal(), coefficients.get(k).getImag());
        }

        return input;
    }
}
