package co.edu.upc.parking.presentation;

import co.edu.upc.parking.data.CsvTicketRepository;
import co.edu.upc.parking.services.FareCalculator;
import co.edu.upc.parking.services.ParkingService;
import java.nio.file.Path;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

/** JavaFX startup: wires the layers (data -> services -> presentation) and shows the single window. */
public class MainApp extends Application {

    @Override
    public void start(Stage stage) {
        // Safety net: an unexpected error is shown, it never closes the application.
        Thread.setDefaultUncaughtExceptionHandler((thread, error) ->
                Platform.runLater(() -> ParkingController.alert(Alert.AlertType.ERROR,
                        "Ocurrió un error inesperado: " + error)));

        ParkingService service;
        try {
            service = new ParkingService(new CsvTicketRepository(Path.of("datos")), new FareCalculator());
        } catch (RuntimeException e) {
            ParkingController.alert(Alert.AlertType.ERROR,
                    "No se pudieron abrir los archivos de datos: " + e.getMessage());
            Platform.exit();
            return;
        }
        ParkingController controller = new ParkingController(service);
        stage.setTitle("Parqueadero El Cacique");
        stage.setScene(new Scene(controller.buildView(), 1120, 740));
        stage.setMinWidth(980);
        stage.setMinHeight(680);
        stage.show();
        controller.showInitialNotices();
    }
}
