package co.edu.upc.parking.presentation;

import co.edu.upc.parking.entities.ChargeDetail;
import co.edu.upc.parking.entities.ClosingSummary;
import co.edu.upc.parking.entities.Ticket;
import co.edu.upc.parking.entities.VehicleType;
import co.edu.upc.parking.entities.exceptions.ParkingException;
import co.edu.upc.parking.services.ParkingService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Single window. It only captures data, blocks impossible combinations and delegates everything to the service;
 * any business error is shown in a message and the application keeps working.
 */
public class ParkingController {

    private final ParkingService service;

    private final TextField entryPlate = new TextField();
    private final ComboBox<VehicleType> type = new ComboBox<>(FXCollections.observableArrayList(VehicleType.values()));
    private final CheckBox electric = new CheckBox("Vehículo eléctrico (convenio Alcaldía)");

    private final RadioButton systemTime = new RadioButton("Hora del computador");
    private final RadioButton manualTime = new RadioButton("Escribir fecha y hora");
    private final TextField typedTime = new TextField();

    private final TextField exitPlate = new TextField();
    private final Label kwhLabel = new Label("kWh consumidos");
    private final TextField kwh = new TextField();
    private final DatePicker closingDate = new DatePicker(LocalDate.now());

    private final TableView<Ticket> table = new TableView<>();
    private final Label carSpots = new Label();
    private final Label motorcycleSpots = new Label();

    private final Label detailTime = value();
    private final Label detailFractions = value();
    private final Label detailNight = value();
    private final Label detailParking = value();
    private final Label detailDiscount = value();
    private final Label detailEnergy = value();
    private final Label detailTotal = value();

    public ParkingController(ParkingService service) {
        this.service = service;
    }

    // -------------------------------------------------------------------- view

    public BorderPane buildView() {
        type.getSelectionModel().select(VehicleType.CAR);
        type.valueProperty().addListener((o, before, selected) -> {
            boolean pickup = selected == VehicleType.PICKUP;
            if (pickup) {
                electric.setSelected(false);
            }
            electric.setDisable(pickup); // a pickup has no electric agreement
        });

        ToggleGroup timeGroup = new ToggleGroup();
        systemTime.setToggleGroup(timeGroup);
        manualTime.setToggleGroup(timeGroup);
        systemTime.setSelected(true);
        typedTime.setPromptText("dd/MM/aaaa HH:mm");
        typedTime.setDisable(true);
        manualTime.selectedProperty().addListener((o, a, manual) -> typedTime.setDisable(!manual));

        exitPlate.textProperty().addListener((o, a, text) -> updateKwhField());
        updateKwhField();

        configureTable();

        VBox left = new VBox(12,
                panel("1. Hora de la operación", timeBox()),
                panel("2. Registrar entrada", entryForm()),
                panel("3. Salida o anulación", exitForm()),
                panel("4. Cierre de caja", closingForm()));
        left.setPadding(new Insets(0, 6, 0, 0));
        left.setPrefWidth(400);

        VBox right = new VBox(12, spotsHeader(), table, panel("Detalle de la cuenta", detail()));
        VBox.setVgrow(table, Priority.ALWAYS);

        BorderPane root = new BorderPane();
        root.setLeft(left);
        root.setCenter(right);
        BorderPane.setMargin(right, new Insets(0, 0, 0, 12));
        root.setPadding(new Insets(14));
        refresh();
        return root;
    }

    private Node timeBox() {
        return new VBox(6, systemTime, manualTime, typedTime);
    }

    private Node entryForm() {
        entryPlate.setPromptText("Placa (ABC-123, abc 123, ABC12D...)");
        type.setMaxWidth(Double.MAX_VALUE);
        Button register = new Button("Registrar entrada");
        register.setMaxWidth(Double.MAX_VALUE);
        register.setOnAction(e -> execute(() -> {
            Ticket t = service.registerEntry(entryPlate.getText(), type.getValue(),
                    electric.isSelected(), readTime());
            entryPlate.clear();
            showInfo("Entrada registrada. Recibo " + t.id() + " para la placa " + t.vehicle().plate() + ".");
        }));
        return new VBox(8, entryPlate, type, electric, register);
    }

    private Node exitForm() {
        exitPlate.setPromptText("Placa (o selecciónela en la tabla)");
        kwh.setPromptText("0.0  (punto o coma, máx. 1 decimal)");
        Button view = new Button("Ver cuenta");
        view.setOnAction(e -> execute(() -> showDetail(
                service.calculateAccount(exitPlate.getText(), readTime(), kwh.getText()))));
        Button charge = new Button("Cobrar y registrar salida");
        charge.setDefaultButton(false);
        charge.setOnAction(e -> execute(() -> {
            ChargeDetail d = service.registerExit(exitPlate.getText(), readTime(), kwh.getText());
            showDetail(d);
            exitPlate.clear();
            kwh.clear();
            showInfo("Salida registrada. Total a pagar: " + pesos(d.total()));
        }));
        Button cancel = new Button("Anular registro");
        cancel.setOnAction(e -> execute(() -> {
            Ticket t = service.cancel(exitPlate.getText(), readTime());
            exitPlate.clear();
            kwh.clear();
            showInfo("Registro " + t.id() + " anulado. Se liberó el puesto y no se cobra nada.");
        }));
        HBox buttons = new HBox(8, view, charge, cancel);
        return new VBox(8, exitPlate, kwhLabel, kwh, buttons);
    }

    private Node closingForm() {
        Button generate = new Button("Generar cierre del día");
        generate.setOnAction(e -> execute(() -> {
            if (closingDate.getValue() == null) {
                throw new ParkingException("Elija la fecha del cierre.");
            }
            ClosingSummary r = service.generateClosing(closingDate.getValue());
            showInfo("Cierre generado en datos/cierre_" + r.date() + ".txt\n"
                    + "Vehículos: " + r.totalCount() + "   Total: " + pesos(r.totalValue())
                    + "   (energía incluida: " + pesos(r.energyValue()) + ")");
        }));
        return new VBox(8, closingDate, generate);
    }

    private Node spotsHeader() {
        carSpots.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");
        motorcycleSpots.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");
        Label title = new Label("Parqueadero El Cacique");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");
        HBox spots = new HBox(30, carSpots, motorcycleSpots);
        spots.setAlignment(Pos.CENTER_LEFT);
        return new VBox(6, title, spots, new Label("Vehículos adentro:"));
    }

    private Node detail() {
        GridPane g = new GridPane();
        g.setHgap(14);
        g.setVgap(4);
        String[] names = {"Tiempo", "Fracciones cobradas", "Fracciones nocturnas", "Parqueo",
                "Descuento eléctrico", "Energía", "TOTAL A PAGAR"};
        Label[] amounts = {detailTime, detailFractions, detailNight, detailParking, detailDiscount, detailEnergy, detailTotal};
        for (int i = 0; i < names.length; i++) {
            g.add(new Label(names[i]), 0, i);
            g.add(amounts[i], 1, i);
        }
        detailTotal.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        return g;
    }

    @SuppressWarnings("unchecked")
    private void configureTable() {
        TableColumn<Ticket, String> id = column("Recibo", t -> t.id());
        TableColumn<Ticket, String> plate = column("Placa", t -> t.vehicle().plate().value());
        TableColumn<Ticket, String> typeColumn = column("Tipo", t -> t.vehicle().type().csvName());
        TableColumn<Ticket, String> electric = column("Eléctrico", t -> t.vehicle().isElectric() ? "Sí" : "No");
        TableColumn<Ticket, String> entryTime = column("Ingreso", t -> t.entryTime().format(Ticket.DATE_FORMAT));
        table.getColumns().addAll(id, plate, typeColumn, electric, entryTime);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No hay vehículos adentro."));
        table.getSelectionModel().selectedItemProperty().addListener((o, a, t) -> {
            if (t != null) {
                exitPlate.setText(t.vehicle().plate().value());
            }
        });
    }

    private static TableColumn<Ticket, String> column(String title, java.util.function.Function<Ticket, String> f) {
        TableColumn<Ticket, String> c = new TableColumn<>(title);
        c.setCellValueFactory(cell -> new ReadOnlyStringWrapper(f.apply(cell.getValue())));
        return c;
    }

    // ---------------------------------------------------------------- actions

    /** Runs a user action: business errors -> clear notice; unexpected ones -> notice, without closing. */
    private void execute(Runnable action) {
        try {
            action.run();
        } catch (ParkingException e) {
            alert(Alert.AlertType.WARNING, e.getMessage());
        } catch (RuntimeException e) {
            alert(Alert.AlertType.ERROR, "Ocurrió un error inesperado: " + e);
        } finally {
            refresh();
        }
    }

    private LocalDateTime readTime() {
        if (manualTime.isSelected()) {
            return ParkingService.readDateTime(typedTime.getText());
        }
        return LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
    }

    private void updateKwhField() {
        boolean applies = service.findActive(exitPlate.getText())
                .map(t -> t.vehicle().hasElectricDiscount()).orElse(false);
        kwh.setDisable(!applies);
        kwhLabel.setDisable(!applies);
        if (!applies) {
            kwh.clear();
        }
        kwhLabel.setText(applies ? "kWh consumidos (vehículo eléctrico)" : "kWh (solo para eléctricos)");
    }

    private void refresh() {
        table.setItems(FXCollections.observableArrayList(service.vehiclesInside()));
        carSpots.setText("Puestos libres carros: " + service.freeCarSpots() + " de " + ParkingService.CAR_SPOTS);
        motorcycleSpots.setText("Puestos libres motos: " + service.freeMotorcycleSpots() + " de " + ParkingService.MOTORCYCLE_SPOTS);
        updateKwhField();
    }

    private void showDetail(ChargeDetail d) {
        detailTime.setText(d.minutes() / 60 + " h " + d.minutes() % 60 + " min (" + d.minutes() + " min)");
        detailFractions.setText(String.valueOf(d.fractions()));
        detailNight.setText(String.valueOf(d.nightFractions()));
        detailParking.setText(pesos(d.grossParking()));
        detailDiscount.setText("- " + pesos(d.discount()));
        detailEnergy.setText(pesos(d.energy()) + "  (" + d.kwh().toPlainString() + " kWh)");
        detailTotal.setText(pesos(d.total()));
    }

    public void showInitialNotices() {
        for (String notice : service.loadNotices()) {
            alert(Alert.AlertType.WARNING, notice);
        }
    }

    // ---------------------------------------------------------------- helpers

    static String pesos(long value) {
        return "$" + String.format(Locale.forLanguageTag("es-CO"), "%,d", value);
    }

    private static Label value() {
        return new Label("-");
    }

    private static TitledPane panel(String title, Node content) {
        TitledPane p = new TitledPane(title, content);
        p.setCollapsible(false);
        return p;
    }

    private static void showInfo(String message) {
        alert(Alert.AlertType.INFORMATION, message);
    }

    static void alert(Alert.AlertType type, String message) {
        Alert a = new Alert(type, message);
        a.setHeaderText(null);
        a.setTitle("Parqueadero El Cacique");
        a.showAndWait();
    }
}
