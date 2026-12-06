package co.edu.upc.parking.services;

/** Battery charging: $900 per kWh, no discount. The kWh have one decimal, so it is calculated in tenths. */
public class EnergyRule implements ChargeRule {

    static final int PESOS_PER_KWH = 900;

    @Override
    public void apply(ChargeAccount account) {
        long tenthsKwh = account.kwh().movePointRight(1).longValueExact();
        account.registerEnergy(tenthsKwh * (PESOS_PER_KWH / 10));
    }
}
