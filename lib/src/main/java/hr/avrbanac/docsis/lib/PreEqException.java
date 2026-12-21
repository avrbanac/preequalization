package hr.avrbanac.docsis.lib;

/**
 * Custom {@link RuntimeException} for pre-eq lib purposes. This exception will be thrown in case something fails with API (lib) usage in
 * runtime. Since pre-eq lib will be used to parse pre-eq strings (which may or may not be of correct format) it is possible to fail either
 * in parsing phase, or in processing (calculation) phase.
 */
public class PreEqException extends RuntimeException {
    private static final long serialVersionUID = 20220810000000L;

    /** Shared instance for {@link ErrorClass#GENERAL_ERROR}. */
    public static final PreEqException GENERAL_ERROR = new PreEqException(ErrorClass.GENERAL_ERROR);
    /** Shared instance for {@link ErrorClass#COEFFICIENT_MISMATCH_BYTE_SIZE}. */
    public static final PreEqException COEFFICIENT_MISMATCH_BYTE_SIZE = new PreEqException(ErrorClass.COEFFICIENT_MISMATCH_BYTE_SIZE);
    /** Shared instance for {@link ErrorClass#STRING_MISMATCH_BYTE_SIZE}. */
    public static final PreEqException STRING_MISMATCH_BYTE_SIZE = new PreEqException(ErrorClass.STRING_MISMATCH_BYTE_SIZE);
    /** Shared instance for {@link ErrorClass#COEFFICIENT_PER_SYMBOL_MISMATCH}. */
    public static final PreEqException COEFFICIENT_PER_SYMBOL_MISMATCH = new PreEqException(ErrorClass.COEFFICIENT_PER_SYMBOL_MISMATCH);
    /** Shared instance for {@link ErrorClass#WRONG_TAP_COUNT}. */
    public static final PreEqException WRONG_TAP_COUNT = new PreEqException(ErrorClass.WRONG_TAP_COUNT);
    /** Shared instance for {@link ErrorClass#STRING_NOT_BYTE_REPRESENTATION}. */
    public static final PreEqException STRING_NOT_BYTE_REPRESENTATION = new PreEqException(ErrorClass.STRING_NOT_BYTE_REPRESENTATION);
    /** Shared instance for {@link ErrorClass#FFT_TAP_COUNT_ERROR}. */
    public static final PreEqException FFT_TAP_COUNT_ERROR = new PreEqException(ErrorClass.FFT_TAP_COUNT_ERROR);
    /** Shared instance for {@link ErrorClass#TDR_CALCULATION_ERROR}. */
    public static final PreEqException TDR_CALCULATION_ERROR = new PreEqException(ErrorClass.TDR_CALCULATION_ERROR);
    /** Shared instance for {@link ErrorClass#REVERSE_TAP_COUNT_NOT_SUPPORTED}. */
    public static final PreEqException REVERSE_TAP_COUNT_NOT_SUPPORTED = new PreEqException(ErrorClass.REVERSE_TAP_COUNT_NOT_SUPPORTED);
    /** Shared instance for {@link ErrorClass#MAIN_TAP_INDEX_OUT_OF_RANGE}. */
    public static final PreEqException MAIN_TAP_INDEX_OUT_OF_RANGE = new PreEqException(ErrorClass.MAIN_TAP_INDEX_OUT_OF_RANGE);
    /** Shared instance for {@link ErrorClass#TEST_ERROR}. */
    public static final PreEqException TEST_ERROR = new PreEqException(ErrorClass.TEST_ERROR);

    private final ErrorClass errorClass;

    private PreEqException(final ErrorClass errorClass) {
        super(errorClass.errorMessage);
        this.errorClass = errorClass;
    }

    /**
     * Creates {@link ErrorClass#WRAPPER_ERROR} exception with additional information appended to the wrapper message.
     * @param customPreEqErrorMessage {@link String} additional error information
     */
    public PreEqException(final String customPreEqErrorMessage) {
        super(ErrorClass.WRAPPER_ERROR.errorMessage + customPreEqErrorMessage);
        this.errorClass = ErrorClass.WRAPPER_ERROR;
    }

    /**
     * Returns the error class of this exception.
     * @return {@link ErrorClass} of this exception
     */
    public ErrorClass getErrorClass() {
        return errorClass;
    }

    /**
     * Pre-eq error classes with numeric error code and default message.
     */
    public enum ErrorClass {

        /**
         * General unspecified pre-eq error occurred in API (lib) during either parsing or processing of the pre-eq string.
         */
        GENERAL_ERROR (1,
                "General error occurred (unspecified pre-equalization error)"),

        /**
         * Wrapper pre-eq error. Similar to the {@link #GENERAL_ERROR}, but with additional information provided.
         */
        WRAPPER_ERROR (100,
                "Following pre-equalization error occurred: "),

        /**
         * Pre-eq error occurred while trying to create PreEqData with the wrong byte array size (input error?).
         */
        STRING_MISMATCH_BYTE_SIZE(1000,
                "Provided string contains wrong byte size"),

        /**
         * Pre-eq error occurred while trying to convert string representation of the byte array into real byte array.
         */
        STRING_NOT_BYTE_REPRESENTATION(1001,
                "Given string contains characters not part of byte array representation (0-9,a-f)"),

        /**
         * Pre-eq error occurred while trying to create coefficient with the wrong byte array size (input error?).
         */
        COEFFICIENT_MISMATCH_BYTE_SIZE(2000,
                "Byte array of the wrong size provided for single coefficient"),

        /**
         * Pre-eq error occurred while parsing pre-eq string data: wrong coefficient per symbol rate.
         */
        COEFFICIENT_PER_SYMBOL_MISMATCH(2001,
                "Expected different value for coefficient per symbol, current implementation does not support this"),

        /**
         * Pre-eq error occurred while parsing pre-eq string data: wrong tap count information.
         */
        WRONG_TAP_COUNT(3000,
                "PreEqualization string contains header with wrong tap count information"),

        /**
         * Pre-eq error occurred while trying to determine FFT input array size.
         */
        FFT_TAP_COUNT_ERROR(3001,
                "PreEqualization tap count too large for FFT calculation, parsed structure wrong?"),

        /**
         * Pre-eq error occurred while estimating the echo delay (TDR): the searched region is empty (near-tap count beyond the last tap).
         * A response without any echo is not an error: it gives {@code EchoEstimate.noEcho}.
         */
        TDR_CALCULATION_ERROR(3002,
                "Error occurred while trying to calculate TDR: the searched region is empty (near-tap count beyond the last tap)"),

        /**
         * Pre-eq error occurred while parsing pre-eq string header: number of reverse taps (header byte 4, RFC 4546) is not zero. Only
         * forward (linear transversal) equalizer data is supported.
         */
        REVERSE_TAP_COUNT_NOT_SUPPORTED(3003,
                "PreEqualization string header defines reverse taps, current implementation supports only forward taps"),

        /**
         * Pre-eq error occurred while parsing pre-eq string header: main tap index is outside the range where all key metrics are
         * defined (there must be at least one tap before and one tap after the main tap).
         */
        MAIN_TAP_INDEX_OUT_OF_RANGE(3004,
                "PreEqualization string header contains main tap index outside of the supported range (2 to tap count - 1)"),

        /**
         * Error used only by test structures, not part of the production code.
         */
        TEST_ERROR (Integer.MAX_VALUE,
                "Error occurred while trying to create test structure, this is not part of the production code")

        ;

        private final int errorCode;
        private final String errorMessage;

        ErrorClass(
                final int errorCode,
                final String errorMessage) {

            this.errorCode = errorCode;
            this.errorMessage = errorMessage;
        }

        /**
         * Returns numeric error code.
         * @return int error code
         */
        public int getErrorCode() {
            return errorCode;
        }

        /**
         * Returns default error message.
         * @return {@link String} error message
         */
        public String getErrorMessage() {
            return errorMessage;
        }
    }
}
