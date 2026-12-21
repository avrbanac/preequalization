package hr.avrbanac.docsis.app;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.util.Objects;

import static hr.avrbanac.docsis.app.PreEqAppConfiguration.*;

/**
 * Main entry point class for pre-eq java FX test application.
 */
public class PreEqualizationApplication extends Application {

    @Override
    public void start(final Stage stage) throws Exception {
        FXMLLoader fxmlLoader = new FXMLLoader(PreEqualizationApplication.class.getResource(APP_VIEW_FILE));
        Scene scene = new Scene(fxmlLoader.load(), APP_WIDTH, APP_HEIGHT);
        scene.getStylesheets().add(APP_CSS_FILE);
        stage.getIcons().addAll(
                new Image(Objects.requireNonNull(PreEqualizationApplication.class.getResourceAsStream(ICON_16_FILE))),
                new Image(Objects.requireNonNull(PreEqualizationApplication.class.getResourceAsStream(ICON_32_FILE))),
                new Image(Objects.requireNonNull(PreEqualizationApplication.class.getResourceAsStream(ICON_64_FILE))));
        stage.setTitle(APP_TITLE);
        stage.setScene(scene);
        // resizable, with the original 1024 x 768 as the minimum (OpenJFX 17 handles size hints correctly on Linux / XWayland)
        stage.setMinWidth(APP_MIN_WIDTH);
        stage.setMinHeight(APP_MIN_HEIGHT);
        stage.show();
    }

    public static void main(String[] args) {
        launch();
    }

}
