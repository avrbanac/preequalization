package hr.avrbanac.docsis.app;

import hr.avrbanac.docsis.lib.PreEqException;
import hr.avrbanac.docsis.lib.analysis.ChannelWidth;
import hr.avrbanac.docsis.lib.analysis.EchoEstimate;
import hr.avrbanac.docsis.lib.analysis.MicroReflectionBound;
import hr.avrbanac.docsis.lib.analysis.PreEqAnalysis;
import hr.avrbanac.docsis.lib.analysis.PreEqResponseSummary;
import hr.avrbanac.docsis.lib.analysis.Signature;
import hr.avrbanac.docsis.lib.struct.Coefficient;
import hr.avrbanac.docsis.lib.struct.DefaultPreEqData;
import hr.avrbanac.docsis.lib.struct.PreEqData;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import org.apache.commons.math3.util.Precision;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;

/**
 * Main (the only) java FX controller addressed by java FXML; used for test application.
 */
public class PreEqualizationController {
    private static final String FONT_FAMILY = "Arial";
    public static final int ROUND_SCALE = 5;
    @FXML
    private TextField preEqStringInput;
    @FXML
    private ToggleGroup channelWidthGroup;
    @FXML
    private TableView<TableCoefficient> coefficientTable;
    @FXML
    private VBox leftTextVBox;
    @FXML
    private VBox rightTextVBox;
    @FXML
    private VBox responseKeysVBox;
    @FXML
    private VBox responseValuesVBox;
    @FXML
    private TapBarChart tapsBarChart;
    @FXML
    private ICFRLineChart icfrLineChart;
    @FXML
    private Label signature;
    @FXML
    private Label versionLabel;

    private ChannelWidth channelWidth = ChannelWidth.CW_US_6_4;

    /**
     * Called by the FXML loader after the fields are injected: shows the application version from {@code app.properties}, which Maven
     * fills with the project version at build time (see app/pom.xml), so the label can no longer go stale.
     */
    @FXML
    public void initialize() {
        versionLabel.setText("Current version: v" + readVersion());
    }

    /**
     * Reads the application version from the filtered {@code app.properties} resource.
     * @return {@link String} version, or "unknown" if the resource is missing or was not filtered (e.g. built without Maven)
     */
    private static String readVersion() {
        try (InputStream in = PreEqualizationController.class.getResourceAsStream(PreEqAppConfiguration.APP_PROPERTIES_FILE)) {
            if (in == null) return "unknown";
            Properties properties = new Properties();
            properties.load(in);
            String version = properties.getProperty(PreEqAppConfiguration.APP_VERSION_KEY, "unknown");
            return version.startsWith("${") ? "unknown" : version;
        } catch (IOException e) {
            return "unknown";
        }
    }

    /**
     * Plotting for this app happens only after pre-eq string has been provided. That is why it is safe to apply lookup inline styling to
     * the charts since css has already been parsed and applied.
     */
    public void onCalculateClick() {
        String inputString = preEqStringInput.getText();
        channelWidth = ChannelWidth.valueOf(channelWidthGroup.getSelectedToggle().getUserData().toString());

        // everything is calculated before the UI is touched, so a failure can never leave results of a previous string on screen
        PreEqData preEqData;
        EchoEstimate echo;
        double[] icfrMagnitude;
        double[] icfrFrequencies;
        Signature preEqSignature;
        PreEqResponseSummary responseSummary;
        try {
            preEqData = new DefaultPreEqData(inputString);
            PreEqAnalysis preEqAnalysis = new PreEqAnalysis(preEqData);
            // the near-tap count only matters with onlyFarReflections; all echoes are searched (same as Signature)
            echo = preEqAnalysis.getEchoEstimate(0, false);
            icfrMagnitude = preEqAnalysis.getInChannelFrequencyResponseMagnitude();
            icfrFrequencies = preEqAnalysis.getInChannelFrequencyResponseFrequencies(channelWidth);
            preEqSignature = preEqAnalysis.getSignature(channelWidth);
            responseSummary = preEqAnalysis.getResponseSummary(channelWidth);
        } catch (PreEqException e) {
            showError(e.getMessage());
            return;
        }

        coefficientTable.setItems(getTableCoefficients(preEqData));
        addMetricsToVBoxes(preEqData, echo, responseSummary);

        tapsBarChart.setBarChartData(preEqData, channelWidth);
        icfrLineChart.setICFRData(icfrMagnitude, icfrFrequencies);

        addMRSeverity(preEqSignature);
    }

    /**
     * Clears all results (table, metrics, charts) and shows the error message in the signature label. The input field is kept, so the
     * user can see and correct the string.
     * @param message {@link String} error message to show
     */
    private void showError(final String message) {
        coefficientTable.setItems(FXCollections.observableArrayList());
        leftTextVBox.getChildren().clear();
        rightTextVBox.getChildren().clear();
        responseKeysVBox.getChildren().clear();
        responseValuesVBox.getChildren().clear();
        tapsBarChart.getData().clear();
        icfrLineChart.getData().clear();

        signature.setFont(Font.font(FONT_FAMILY, FontWeight.BOLD, 12));
        signature.setTextFill(Color.DARKRED);
        signature.setText("Invalid pre-eq string: " + message);
    }

    /**
     * Helper method to fill up both {@link VBox} with metrics text.
     * @param preEqData {@link PreEqData} provided parsed pre-eq data
     * @param echo {@link EchoEstimate} of the dominant echo, used for the TDR value
     * @param responseSummary {@link PreEqResponseSummary} amplitude and group delay summary of the equalizer response
     */
    private void addMetricsToVBoxes(
            final PreEqData preEqData,
            final EchoEstimate echo,
            final PreEqResponseSummary responseSummary) {

        Text title = new Text("Key metrics:");
        title.setFont(Font.font(FONT_FAMILY, FontWeight.BOLD, 14));
        VBox.setMargin(title, new Insets(0, 0, 5, 0));
        leftTextVBox.getChildren().setAll(title);

        Text invisibleTitle = new Text("");
        invisibleTitle.setFont(Font.font(FONT_FAMILY, FontWeight.BOLD, 14));
        VBox.setMargin(invisibleTitle, new Insets(0, 0, 5, 0));
        rightTextVBox.getChildren().setAll(invisibleTitle);

        Text[] keys = new Text[] {
                new Text("MTE (main tap energy):"),
                new Text("MTNA (main tap nominal amplitude):"),
                new Text("MTNE (main tap nominal energy):"),
                new Text("preMTE (pre-main tap energy):"),
                new Text("postMTE (post-main tap energy):"),
                new Text("TTE (total tap energy):"),
                new Text("MTC (main tap compression):"),
                new Text("MTR (main tap ratio):"),
                new Text("NMTER (non-main tap to total energy):"),
                new Text("preMTTER (pre-main tap to total energy):"),
                new Text("postMTTER (post-main tap to total energy):"),
                new Text("PPESR (pre-post energy symetry ratio):"),
                new Text("PPTSR (pre-post tap symetry ratio):"),
                new Text("TDR (time domain reflectometry - (" + channelWidth.getValue() + " Mhz)):")
        };
        for (Text text : keys) {
            VBox.setMargin(text, new Insets(0, 0, 0, 10));
            leftTextVBox.getChildren().add(text);
        }

        Text[] values = new Text[]{
                new Text(String.valueOf(preEqData.getMTE())),
                new Text(String.valueOf(preEqData.getMTNA())),
                new Text(String.valueOf(preEqData.getMTNE())),
                new Text(String.valueOf(preEqData.getPreMTE())),
                new Text(String.valueOf(preEqData.getPostMTE())),
                new Text(String.valueOf(preEqData.getTTE())),
                new Text(Precision.round(preEqData.getMTC(), ROUND_SCALE) + " dB"),
                new Text(Precision.round(preEqData.getMTR(), ROUND_SCALE) + " dB"),
                new Text(Precision.round(preEqData.getNMTER(), ROUND_SCALE) + " dB"),
                new Text(Precision.round(preEqData.getPreMTTER(), ROUND_SCALE) + " dB"),
                new Text(Precision.round(preEqData.getPostMTTER(), ROUND_SCALE) + " dB"),
                new Text(Precision.round(preEqData.getPPESR(), ROUND_SCALE) + " dB"),
                new Text(Precision.round(preEqData.getPPTSR(), ROUND_SCALE) + " dB"),
                new Text(formatTDR(echo))
        };
        for (Text text : values) {
            rightTextVBox.getChildren().add(text);
        }

        addTitle(responseKeysVBox, responseValuesVBox, "Equalizer response:");
        String[][] response = new String[][]{
                {"Amplitude mean:", String.format("%.2f dB", responseSummary.getAmplitudeMean())},
                {"Amplitude slope:", String.format("%.3f dB/MHz", responseSummary.getAmplitudeSlope())},
                {"Amplitude ripple (p-p):", String.format("%.2f dB", responseSummary.getAmplitudeRipplePeakToPeak())},
                {"Group delay mean:", String.format("%.1f ns", responseSummary.getGroupDelayMean())},
                {"Group delay slope:", String.format("%.1f ns/MHz", responseSummary.getGroupDelaySlope())},
                {"Group delay ripple (p-p):", String.format("%.1f ns", responseSummary.getGroupDelayRipplePeakToPeak())}
        };
        for (String[] row : response) {
            Text key = new Text(row[0]);
            VBox.setMargin(key, new Insets(0, 0, 0, 10));
            responseKeysVBox.getChildren().add(key);
            responseValuesVBox.getChildren().add(new Text(row[1]));
        }
    }

    /**
     * Starts a metrics group: a bold title in the keys column and an empty line of the same height in the values column, so the rows
     * of both columns stay aligned. Previous content of both columns is removed.
     * @param keys {@link VBox} keys column
     * @param values {@link VBox} values column
     * @param text {@link String} group title
     */
    private static void addTitle(
            final VBox keys,
            final VBox values,
            final String text) {

        Text title = new Text(text);
        title.setFont(Font.font(FONT_FAMILY, FontWeight.BOLD, 14));
        VBox.setMargin(title, new Insets(0, 0, 5, 0));
        keys.getChildren().setAll(title);

        Text spacer = new Text("");
        spacer.setFont(Font.font(FONT_FAMILY, FontWeight.BOLD, 14));
        VBox.setMargin(spacer, new Insets(0, 0, 5, 0));
        values.getChildren().setAll(spacer);
    }

    /**
     * Helper method to fetch table coefficients from preEqString.
     * @param preEqData {@link PreEqData} validated pre-eq string
     * @return {@link ObservableList} of {@link TableCoefficient} pojo elements created from pre-eq coefficients
     */
    private ObservableList<TableCoefficient> getTableCoefficients(final PreEqData preEqData) {
        List<Coefficient> coefficients = preEqData.getCoefficients();
        long lMTNA = preEqData.getMTNA();
        long lMTNE = preEqData.getMTNE();

        ObservableList<TableCoefficient> tableCoefficients = FXCollections.observableArrayList();
        for (int i = 0; i < coefficients.size(); i++) {
            tableCoefficients.add(new TableCoefficient(coefficients.get(i),i + 1, lMTNA, lMTNE, ROUND_SCALE));
        }

        return tableCoefficients;
    }

    /**
     * Helper method to deal with MR and severity label.
     * @param preEqSignature {@link Signature} calculated for the current string and channel width
     */
    private void addMRSeverity(final Signature preEqSignature) {
        int severity = preEqSignature.getMicroReflectionSeverity().getLevel();
        signature.setFont(Font.font(FONT_FAMILY, FontWeight.BOLD, 12));
        signature.setTextFill(calculateSeverityColor(severity));
        MicroReflectionBound bound = preEqSignature.getPhyBound();
        String phy = preEqSignature.isWithinPhyBound()
                ? "within"
                : String.format("EXCEEDED by %.1f dB", preEqSignature.getMicroReflection() - bound.getLevelDbc());
        String boundDelay = Double.isInfinite(bound.getMaxDelayNs())
                ? "> 1.0 \u00b5s"
                : String.format("\u2264 %.1f \u00b5s", bound.getMaxDelayNs() / 1000d);
        String delay = !preEqSignature.hasEcho()
                ? "no echo"
                : String.format("%s%.1f ns", preEqSignature.isDelayResolved() ? "" : "\u2264 ", preEqSignature.getDelay());
        signature.setText(String.format("Severity: %s  |  MR %.2f dBc  |  delay %s  |  PHY bound %.0f dBc (%s): %s",
                preEqSignature.getMicroReflectionSeverity().getName(),
                preEqSignature.getMicroReflection(),
                delay,
                bound.getLevelDbc(),
                boundDelay,
                phy));
    }

    /**
     * Helper method to format TDR distance. An echo that is too close to the main tap is shown as an upper bound.
     * @param echo {@link EchoEstimate} of the dominant echo
     * @return {@link String} formatted distance
     */
    private String formatTDR(final EchoEstimate echo) {
        if (!echo.isPresent()) return "no echo";
        double distance = Precision.round(echo.getDistance(channelWidth), 2);
        return echo.isResolved()
                ? distance + " m"
                : "<= " + distance + " m (echo next to main tap)";
    }

    /**
     * Helper method for severity coloring.
     * @param severity int code value of the severity
     * @return {@link Color} of the provided severity
     */
    private Color calculateSeverityColor(final int severity) {
        switch (severity) {
            case 2: return Color.DARKRED;
            case 1: return Color.GOLDENROD;
            default: return Color.DARKGREEN;
        }
    }
}
