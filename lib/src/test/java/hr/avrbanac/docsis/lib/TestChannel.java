package hr.avrbanac.docsis.lib;

import org.apache.commons.math3.complex.Complex;

import java.util.function.DoubleFunction;

/**
 * Helper pojo wrapper class for a named channel frequency response H(f) (f in units of the symbol rate), used to generate the same
 * channel at different CM amplitudes, normalizations and encodings ({@link EchoChannelGenerator#fromChannelResponse}).
 */
public class TestChannel {
    private final String name;
    private final DoubleFunction<Complex> response;

    public TestChannel(
            final String name,
            final DoubleFunction<Complex> response) {

        this.name = name;
        this.response = response;
    }

    /**
     * Returns stored channel name (used as assertion message).
     * @return {@link String} name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns stored channel frequency response.
     * @return {@link DoubleFunction} H(f)
     */
    public DoubleFunction<Complex> getResponse() {
        return response;
    }

    @Override
    public String toString() {
        return name;
    }
}
