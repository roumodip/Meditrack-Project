package com.airtribe.meditrack.billing;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.BillSummary;
import com.airtribe.meditrack.util.Validator;

/** Selects the concrete bill independently of the discount policy. */
public final class BillFactory {
    public enum Visit { CONSULTATION, EXTENDED }

    private BillFactory() { }

    /**
     * Creates a bill for the selected visit and discount policy.
     * @param appointment a confirmed visit
     * @param visit determines the base charge
     * @param strategy determines the discount before tax
     * @return a bill capturing the agreed consultation fee
     * @throws com.airtribe.meditrack.exception.InvalidDataException if the visit cannot be billed
     */
    public static Bill create(Appointment appointment, Visit visit, BillingStrategy strategy) {
        switch (Validator.required(visit, "Visit type")) {
            case CONSULTATION:
                return new Bill(appointment, strategy);
            case EXTENDED:
                return new ExtendedBill(appointment, strategy);
            default:
                throw new AssertionError(visit);
        }
    }

    private static final class ExtendedBill extends Bill {
        private ExtendedBill(Appointment appointment, BillingStrategy strategy) {
            super(appointment, strategy);
        }

        @Override
        public BillSummary generateBill() {
            return calculate(Constants.EXTENDED_FEE);
        }
    }
}
