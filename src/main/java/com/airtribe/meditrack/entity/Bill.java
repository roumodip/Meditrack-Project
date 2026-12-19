package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.billing.BillingStrategy;
import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.interfaces.Payable;
import com.airtribe.meditrack.util.Validator;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Standard consultation. Subclasses may include additional charges. */
public class Bill implements Payable {
    private final long appointmentId;
    private final BigDecimal fee;
    private final BillingStrategy strategy;

    public Bill(Appointment appointment, BillingStrategy strategy) {
        Validator.required(appointment, "Appointment").requireBillable();
        this.appointmentId = appointment.getId();
        this.fee = appointment.getBookedFee();
        this.strategy = Validator.required(strategy, "Billing strategy");
    }

    @Override
    public BillSummary generateBill() {
        return calculate(BigDecimal.ZERO);
    }

    /** Applies a visit surcharge before the member discount and tax. */
    protected final BillSummary calculate(BigDecimal extra) {
        BigDecimal subtotal = fee.add(extra);
        BigDecimal discount = strategy.discount(subtotal);
        BigDecimal tax = subtotal.subtract(discount)
                .multiply(Constants.TAX_RATE).setScale(2, RoundingMode.HALF_UP);
        return new BillSummary(appointmentId, subtotal, discount, tax);
    }
}
