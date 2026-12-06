package co.edu.upc.parking.services;

/** Agreement with the Mayor's Office: half of the parking (already with surcharges and maximums) for electric cars and motorcycles. */
public class ElectricDiscountRule implements ChargeRule {

    @Override
    public void apply(ChargeAccount account) {
        if (account.vehicle().hasElectricDiscount()) {
            account.registerDiscount(account.grossParking() / 2);
        }
    }
}
