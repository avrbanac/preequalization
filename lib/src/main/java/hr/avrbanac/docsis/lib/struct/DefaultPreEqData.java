package hr.avrbanac.docsis.lib.struct;

import hr.avrbanac.docsis.lib.util.ParsingUtility;
import hr.avrbanac.docsis.lib.PreEqException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * <p>
 * Default pre-equalization data class is a 24 energy tap implementation of the {@link PreEqData}. Coefficients of this class represent CM
 * complex coefficients F1 through F24 of the 24-tap linear transversal filter structure for the upstream equalizer.
 * </p>
 * <hr>
 *
 * <h2>
 * PRE-EQ EXPLANATION (short version):
 * </h2>
 *
 * <p>
 * Each tap is coupled with delay element (for DOCSIS 2.0 and 3.0 - symbol period T; and for DOCSIS 1.1 it was T/2 and T/4).
 * In the ranging process the CM sends a ranging request message (RNG-REQ) to the CMTS, which uses a known portion of this message
 * (preamble) to determine the quality of the received signal and also the adjustments needed to better compensate the upstream distortion.
 * Thus, the response message is sent (RNG-RSP), containing a set of 24 coefficients and a parameter that defines whether it is a set
 * (initial ranging) or adjust instruction. This process can take multiple steps (adjustments). In the end adjustment instruction for all
 * taps (except main tap) is set to zero.
 * </p>
 *
 * <p>
 * RNG-RSP message is a TLV encoded message with following information: timing, frequency, power level, equalization adjustment, set
 * or adjust parameter and ranging status. For DOCSIS 2.0 and 3.0 equalization coefficients are identified as type 09 (DOCSIS 1.1 has
 * type 04). RNG-RSP and RNG-REQ messages are linked by the SID number (service ID) - present in both messages. Additionally, channel ID is
 * also provided.
 * </p>
 *
 * <p>
 * RNG-REQ message is a TLV encoded message with known portion of the message (preamble) which is used to determine needed adjustments.
 * Roughly, RNG-REQ message is divided into 3 parts: ramp-up with preamble, DOCSIS payload and FEC info/parity woth ramp-down. Docsis
 * payload part carries SID, channel ID and pending till complete info (used to inform CMTS that ranging adjustment is not yet completed).
 * </p>
 *
 * <p>
 * Historically, DOCSIS 1.0 and 1.1 had some problems with pre-eq but that is beyond the scope of this project.
 * </p>
 * <hr>
 * <h2>
 * LIMITATION:
 * </h2>
 *
 * <p>
 * The maximum delay compensation that can be achieved using pre-eq is equal to the delay between adaptive equalizer's main tap and last
 * adaptive equalizer tap. For DOCSIS 2.0 and 3.0, the delay or spacing between each adaptive equalizer tap location is equal to the symbol
 * period. Typical implementations have main eq. tap in eight. position out of 24-tap delay line. This gives us max delay of 16T.
 * </p>
 *
 * <table>
 *     <caption>Symbol rates and periods</caption>
 *     <tr>
 *         <th>Symbol Rate [MHz]</th>
 *         <th>Symbol Period (T) [msecs]</th>
 *         <th>16*T [msecs]</th>
 *     </tr>
 *     <tr>
 *         <td>5.12</td>
 *         <td>0.195</td>
 *         <td>3.125</td>
 *     </tr>
 *     <tr>
 *         <td>2.56</td>
 *         <td>0.391</td>
 *         <td>6.250</td>
 *     </tr>
 *     <tr>
 *         <td>1.28</td>
 *         <td>0.781</td>
 *         <td>12.500</td>
 *     </tr>
 * </table>
 *
 * <p>
 * Given values are approximates. Depending on the type of the micro-reflection and energy dissipation across all taps, final limits can be
 * lower than table values.
 * </p>
 * <hr>
 * <h2>
 * SOURCE OF INFORMATION:
 * </h2>
 *
 * <ul>
 *     <li>DOCS-IF-MIB (RFC4546)</li>
 *     <li>DOCS-IF-3-MIB (DOCSISv3.0)</li>
 * </ul>
 *
 * <p>
 * Pre-equalization strings can be collected from equipment via SNMP.
 * </p>
 *
 * <table>
 *     <caption>Pre-equalization OIDs</caption>
 *     <tr>
 *         <th>MIB</th>
 *         <th>Target</th>
 *         <th>Docsis</th>
 *         <th>Description</th>
 *     </tr>
 *     <tr>
 *         <td>docsIfCmtsCmStatusEqualizationData</td>
 *         <td>CMTS</td>
 *         <td>2.0</td>
 *         <td>provides the adjustment needed to update the CM coefficients</td>
 *     </tr>
 *     <tr>
 *         <td>docsIf3CmtsCmUsStatusTable</td>
 *         <td>CMTS</td>
 *         <td>3.0</td>
 *         <td>provides the adjustment (per channel) needed to update the CM coefficients</td>
 *     </tr>
 *     <tr>
 *         <td>docsIfCmStatusEqualizationData</td>
 *         <td>CM</td>
 *         <td>2.0</td>
 *         <td>indicates the current pre-distortion that is applied to the upstream</td>
 *     </tr>
 *     <tr>
 *         <td>docsIf3CmStatusUsTable</td>
 *         <td>CM</td>
 *         <td>3.0</td>
 *         <td>indicates the current pre-distortion (per ch.) that is applied to the upstream</td>
 *     </tr>
 * </table>
 */
public class DefaultPreEqData implements PreEqData {
    /**
     * Length of a normalized (no separators) 24-tap pre-eq string in hex characters: 4 header bytes + 24 * 4 coefficient bytes.
     */
    public static final int INPUT_STRING_LENGTH = 200;
    /**
     * Mask applied to the upper byte of each real / imaginary value: selects its leading (fourth) nibble.
     */
    private static final int NIBBLE_CHECK_MASK = 0b1111_0000;
    private static final int TAP_COUNT = 24;
    private static final int COEFFICIENT_PER_SYMBOL = 1;
    private static final int REVERSE_TAP_COUNT = 0;
    private static final double BORDER_DIFF_PERC = 0.0005d;
    /**
     * Limit (dB) for the energy-ratio metrics, same magnitude as the tap energy ratio boundary of {@link DefaultCoefficient} (-100 dB).
     */
    public static final double RATIO_DB_LIMIT = 100d;

    /**
     * Normalized pre-eq input string.
     */
    private final String preEqString;

    /**
     * Main tap index fetched from pre-eq header data. THIS IS AN ACTUAL INDEX, NOT AN ARRAY INDEX (use 1 less for array).
     */
    private final int mainTapIndex;

    /**
     * Parsed complex coefficients corresponding to 24 energy taps.
     */
    private final List<Coefficient> coefficients = new ArrayList<>();

    /**
     * Time in milliseconds it took for data to be parsed and calculated.
     */
    private final long elapsedTime;

    // The following are the key metrics:
    private final long lMTE;
    private final long lMTNA;
    private final long lMTNE;
    private final long lPreMTE;
    private final long lPostMTE;
    private final long lTTE;
    private final double dMTC;
    private final double dMTR;
    private final double dNMTER;
    private final double dPreMTTER;
    private final double dPostMTTER;
    private final double dPPESR;
    private final double dPPTSR;
    private final double tapEnergyRatioBoundary;

    /**
     * The only CTOR available. All key metrics will be calculated in CTOR.
     * @param rawInputPreEqString {@link String} provided raw pre-eq string
     */
    public DefaultPreEqData(final String rawInputPreEqString) {
        long start = System.nanoTime();
        this.preEqString = rawInputPreEqString
                .toLowerCase()
                .replace(":","")
                .replace(" ","");

        if (this.preEqString.length() != (TAP_COUNT + 1) * 8) {
            throw PreEqException.STRING_MISMATCH_BYTE_SIZE;
        }

        byte[] bytes = ParsingUtility.hexStringToByteArray(this.preEqString);
        this.mainTapIndex = bytes[0];

        if (bytes[1] != COEFFICIENT_PER_SYMBOL) {
            throw PreEqException.COEFFICIENT_PER_SYMBOL_MISMATCH;
        }

        if (bytes[2] != TAP_COUNT) {
            throw PreEqException.WRONG_TAP_COUNT;
        }

        // RFC 4546 DocsEqualizerData: 4th header byte is the number of reverse taps (m), total taps = n + m
        if (bytes[3] != REVERSE_TAP_COUNT) {
            throw PreEqException.REVERSE_TAP_COUNT_NOT_SUPPORTED;
        }

        // pre-main and post-main metrics (PPESR, PPTSR, PostMTE...) need at least one tap on each side of the main tap
        if (mainTapIndex < 2 || mainTapIndex > TAP_COUNT - 1) {
            throw PreEqException.MAIN_TAP_INDEX_OUT_OF_RANGE;
        }

        boolean use3NibbleEncoding = is3NibbleEncoding(bytes);

        for (int i = 4; i < bytes.length; i += 4) {
            coefficients.add(new DefaultCoefficient(Arrays.copyOfRange(bytes, i, i + 4), i / 4, use3NibbleEncoding));
        }

        try {
            Coefficient mainTap = coefficients.get(mainTapIndex - 1);
            tapEnergyRatioBoundary = mainTap.getTapEnergyRatioBoundary();
            lMTE = mainTap.getEnergy();
            lPreMTE = calculateEnergyForTaps(1, mainTapIndex - 1);
            lPostMTE = calculateEnergyForTaps(mainTapIndex + 1, TAP_COUNT);
            if (lPreMTE + lPostMTE == 0L || lPostMTE == 0L) {
                throw new PreEqException("Error in decoding, this would produce division by zero");
            }

            lTTE = lPreMTE + lMTE + lPostMTE;
            dMTC = energyRatioDb(lTTE, lMTE);
            dMTR = energyRatioDb(lMTE, lPreMTE + lPostMTE);
            dNMTER = energyRatioDb(lPreMTE + lPostMTE, lTTE);
            dPreMTTER = energyRatioDb(lPreMTE, lTTE);
            dPostMTTER = energyRatioDb(lPostMTE, lTTE);
            dPPESR = energyRatioDb(lPreMTE, lPostMTE);
            dPPTSR = energyRatioDb(coefficients.get(mainTapIndex - 2).getEnergy(), coefficients.get(mainTapIndex).getEnergy());

            lMTNA = calculateMTNA(lTTE);
            lMTNE = lMTNA * lMTNA;
        } catch (PreEqException e) {
            // just rethrow already defined error
            throw e;
        } catch (Exception e) {
            throw new PreEqException(e.getMessage());
        }

        this.elapsedTime = System.nanoTime() - start;
    }

    /**
     * Energy ratio in dB, 10 * log10(numerator / denominator), limited to [-{@link #RATIO_DB_LIMIT}, +{@link #RATIO_DB_LIMIT}]. A zero
     * numerator or denominator (e.g. no pre-main tap energy for PPESR / PreMTTER, or an empty tap next to the main tap for PPTSR) would
     * otherwise produce an infinite value. If both energies are zero the ratio is undefined and 0 dB (symmetric) is returned.
     * @param numerator long energy in the numerator
     * @param denominator long energy in the denominator
     * @return double ratio in dB, never infinite or NaN
     */
    private static double energyRatioDb(
            final long numerator,
            final long denominator) {

        if (numerator == 0L && denominator == 0L) {
            return 0d;
        }

        double ratioDb = 10 * Math.log10(1d * numerator / denominator);
        return Math.max(-RATIO_DB_LIMIT, Math.min(RATIO_DB_LIMIT, ratioDb));
    }

    private long calculateEnergyForTaps(
            final int startTap,
            final int endTap) {

        long energy = 0L;
        for (int i = startTap - 1; i < endTap; i++) {
            energy += coefficients.get(i).getEnergy();
        }

        return energy;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getPreEqString() {
        return preEqString;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Coefficient> getCoefficients() {
        return coefficients;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getTapCount() {
        return TAP_COUNT;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getMainTapIndex() {
        return mainTapIndex;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getCoefficientPerSymbol() {
        return COEFFICIENT_PER_SYMBOL;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long getMTE() {
        return lMTE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long getMTNA() {
        return lMTNA;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long getMTNE() {
        return lMTNE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long getPreMTE() {
        return lPreMTE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long getPostMTE() {
        return lPostMTE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long getTTE() {
        return lTTE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getMTC() {
        return dMTC;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getMTR() {
        return dMTR;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getNMTER() {
        return dNMTER;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getPreMTTER() {
        return dPreMTTER;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getPostMTTER() {
        return dPostMTTER;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getPPESR() {
        return dPPESR;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getPPTSR() {
        return dPPTSR;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long getElapsedTime() {
        return elapsedTime;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getTapEnergyRatioBoundary() {
        return tapEnergyRatioBoundary;
    }

    /**
     * Checks whole provided byte array for leading (fourth) nibble of each real / imaginary part of the complex coefficient. Only if all
     * checked nibbles are zero can 3-nibble decoding be used. The leading nibble is the upper nibble of the first (upper) byte of each
     * 2-byte value, so the mask is applied to that single byte (CableLabs CM-GL-PNMP-V03, section 6.2.2).
     * <p>
     * Known limitation (inherent to the format, not resolvable from the string alone): a 4-nibble string in which every value is
     * non-negative and below 0x1000 looks exactly like a 3-nibble string. It is decoded wrongly only if a value lies in 0x0800-0x0FFF
     * (positive amplitude 2048-4095). No documented CM amplitude (511, 1023, 2047, 32767) falls there, and a real pre-eq string without
     * any negative coefficient is physically implausible.
     * </p>
     * @param bytes provided array
     * @return true if all leading nibbles are zero for all coefficients and their real / imaginary parts
     * @see DefaultCoefficient
     */
    private boolean is3NibbleEncoding(final byte[] bytes) {
        for (int i = 4; i < bytes.length; i += 2) {
            if ((bytes[i] & NIBBLE_CHECK_MASK) != 0) return false;
        }

        return true;
    }

    /**
     * This empiric helper method returns calculated main tap nominal energy value. It should be a value that is <strong>2^n - 1</strong>.
     * From available documentation, usual values are 511, 1023, 2047; but in practice we see values like 32767 often. Keeping this
     * calculation in a separate method is intentional, since the math behind it is not clear. Approximate value could be calculated as a
     * sqrt of TTE. Formula found online is more precise but not 100% correct (there are some pre-eq strings that gave wrong MTNA value).
     * This happens, as it seems, when quotient of ln(sqrt(tte))/ln(2) is just a little above the integer value. Using Math.ceil gives next
     * integer, and taking 2 to the power of that increased number is landing whole scale above the correct value for MTNA.
     *
     * <p>
     * New calculation (algorithm) will use old calculation only as a top boundary for iteration process of finding the correct value. In
     * other words, if new calculation fails, old one will kick in. Finding the correct MTNA value will start with
     * <strong>2^8 - 1 = 511</strong>.
     * </p>
     * @param lTTE long total tap energy
     * @return long calculated MTNA (main tap nominal energy)
     */
    private long calculateMTNA(final long lTTE) {
        double nearValue = Math.sqrt(lTTE);
        long oldCalculation = Math.round(Math.pow(2, Math.ceil(Math.log(nearValue) / Math.log(2))) - 1);

        for (long i = (2L << 8) - 1; i < oldCalculation; i = ((i + 1) << 1) - 1) {
            if (Math.abs(1d * i - nearValue ) / nearValue < BORDER_DIFF_PERC) return i;
        }

        return oldCalculation;
    }
}
