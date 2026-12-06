package co.edu.upc.parking;

import co.edu.upc.parking.presentation.MainApp;
import javafx.application.Application;

/** Entry point. It is separate from {@link MainApp} so JavaFX can run outside modules. */
public final class Main {

    private Main() { }

    public static void main(String[] args) {
        Application.launch(MainApp.class, args);
    }
}
