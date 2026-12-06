package co.edu.upc.parking.services;

import co.edu.upc.parking.entities.ChargeDetail;
import co.edu.upc.parking.entities.Vehicle;
import co.edu.upc.parking.entities.exceptions.BusinessRuleException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Calculates the account by applying the rules in order and rounding ONLY ONCE at the end. */
public class FareCalculator {

    static final int ROUNDING_MULTIPLE = 50;

    private final List<ChargeRule> rules =
            List.of(new FractionParkingRule(), new ElectricDiscountRule(), new EnergyRule());

    public ChargeDetail calculate(Vehicle vehicle, LocalDateTime entryTime, LocalDateTime exitTime, BigDecimal kwh) {
        if (exitTime.isBefore(entryTime)) {
            throw new BusinessRuleException("Nadie puede salir antes de haber entrado: la salida es anterior al ingreso.");
        }
        ChargeAccount account = new ChargeAccount(vehicle, entryTime, exitTime, kwh);
        for (ChargeRule rule : rules) {
            rule.apply(account);
        }
        long withoutRounding = account.grossParking() - account.discount() + account.energy();
        return new ChargeDetail(account.minutes(), account.fractions(), account.nightFractions(),
                account.grossParking(), account.discount(), kwh, account.energy(), roundUp(withoutRounding));
    }

    /** Rounds up to the next multiple of $50. */
    static long roundUp(long value) {
        return (value + ROUNDING_MULTIPLE - 1) / ROUNDING_MULTIPLE * ROUNDING_MULTIPLE;
    }
}
