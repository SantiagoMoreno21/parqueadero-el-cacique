package co.edu.upc.parking.entities;

import java.math.BigDecimal;

/**
 * Detail of an account, as shown when charging.
 *
 * @param minutes        total length of the stay
 * @param fractions      15-minute fractions charged (0 if it was within the 10 free minutes)
 * @param nightFractions how many of them started between 10:00 p.m. and 5:59 a.m.
 * @param grossParking   parking with night surcharge and 24 h maximums, before the discount
 * @param discount       50 % of the parking for electric vehicles (0 if it does not apply)
 * @param kwh            energy consumed
 * @param energy         kWh x $900, no discount
 * @param total          parking - discount + energy, rounded up to a multiple of $50
 */
public record ChargeDetail(long minutes, int fractions, int nightFractions, long grossParking,
                           long discount, BigDecimal kwh, long energy, long total) {

    public long netParking() {
        return grossParking - discount;
    }
}
