package co.edu.upc.parking.entities;

import co.edu.upc.parking.entities.exceptions.InvalidPlateException;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Immutable value object. It encapsulates the rule "abc-123 and ABC 123 are the same car":
 * the plate is always stored normalized (uppercase, no spaces or hyphens).
 */
public final class Plate {

    /** Cars and pickups: three letters and three numbers. The Ñ does not exist (only ASCII A-Z). */
    public static final Pattern CAR_FORMAT = Pattern.compile("[A-Z]{3}[0-9]{3}");
    /** Motorcycles: three letters, two numbers and a final letter (ABC12D). */
    public static final Pattern MOTORCYCLE_FORMAT = Pattern.compile("[A-Z]{3}[0-9]{2}[A-Z]");

    private final String value;

    private Plate(String value) {
        this.value = value;
    }

    /** Cleans what the doorman types: trims, uppercases and removes spaces and hyphens. */
    public static String normalize(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new InvalidPlateException("Escriba la placa del vehículo.");
        }
        return text.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s\\u00A0\\-]", "");
    }

    /** Normalizes and validates against the given format; throws {@link InvalidPlateException} if it does not match. */
    public static Plate of(String text, Pattern format) {
        String normalized = normalize(text);
        if (!format.matcher(normalized).matches()) {
            String example = format == MOTORCYCLE_FORMAT ? "ABC12D" : "ABC123";
            throw new InvalidPlateException("Placa inválida: \"" + normalized
                    + "\". Para este tipo debe tener el formato " + example + " (sin Ñ).");
        }
        return new Plate(normalized);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Plate p && p.value.equals(value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
