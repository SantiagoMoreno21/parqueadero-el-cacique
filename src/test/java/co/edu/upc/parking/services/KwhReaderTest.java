package co.edu.upc.parking.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.edu.upc.parking.entities.exceptions.InvalidKwhException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class KwhReaderTest {

    @Test
    void acceptsDotAndComma() {
        assertEquals(new BigDecimal("12.5"), KwhReader.read("12.5", true));
        assertEquals(new BigDecimal("12.5"), KwhReader.read("12,5", true));
        assertEquals(new BigDecimal("80.0"), KwhReader.read("80", true));
    }

    @Test
    void emptyIsZero() {
        assertEquals(new BigDecimal("0.0"), KwhReader.read("", false));
    }

    @Test
    void rejectsMoreThanOneDecimalNegativesAndOverEighty() {
        assertThrows(InvalidKwhException.class, () -> KwhReader.read("12.55", true));
        assertThrows(InvalidKwhException.class, () -> KwhReader.read("-1", true));
        assertThrows(InvalidKwhException.class, () -> KwhReader.read("80.1", true));
        assertThrows(InvalidKwhException.class, () -> KwhReader.read("abc", true));
    }

    @Test
    void nonElectricCannotHaveKwh() {
        assertThrows(InvalidKwhException.class, () -> KwhReader.read("1.0", false));
        assertEquals(new BigDecimal("0.0"), KwhReader.read("0", false));
    }
}
