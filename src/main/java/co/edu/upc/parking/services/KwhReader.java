package co.edu.upc.parking.services;

import co.edu.upc.parking.entities.exceptions.InvalidKwhException;
import java.math.BigDecimal;
import java.util.regex.Pattern;

/** Turns the text the doorman types ("12.5" or "12,5") into validated kWh. */
public final class KwhReader {

    private static final Pattern FORMAT = Pattern.compile("\\d+([.,]\\d)?");
    private static final BigDecimal MAXIMUM = new BigDecimal("80");

    private KwhReader() { }

    /**
     * @param text     empty is read as 0.0
     * @param electric if the vehicle is not electric, only 0 is accepted
     */
    public static BigDecimal read(String text, boolean electric) {
        String clean = text == null ? "" : text.trim();
        if (clean.isEmpty()) {
            return new BigDecimal("0.0");
        }
        if (!FORMAT.matcher(clean).matches()) {
            throw new InvalidKwhException("kWh inválidos: \"" + clean + "\". Use punto o coma y un decimal como máximo.");
        }
        BigDecimal kwh = new BigDecimal(clean.replace(',', '.')).setScale(1);
        if (kwh.compareTo(MAXIMUM) > 0) {
            throw new InvalidKwhException("Nadie carga más de 80 kWh.");
        }
        if (!electric && kwh.signum() > 0) {
            throw new InvalidKwhException("Un vehículo que no es eléctrico no puede tener kWh.");
        }
        return kwh;
    }
}
