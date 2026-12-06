package co.edu.upc.parking.services;

/**
 * One step of the account calculation (parking, discount, energy...). The calculator goes through
 * a list of rules without knowing what each one does: adding a new rule does not touch the others.
 */
public interface ChargeRule {

    /** Reads the account data and records its result on it. */
    void apply(ChargeAccount account);
}
