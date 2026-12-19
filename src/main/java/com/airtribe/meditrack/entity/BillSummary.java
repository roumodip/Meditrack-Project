package com.airtribe.meditrack.entity;

import java.io.Serializable;
import java.math.BigDecimal;

/** Immutable receipt. It holds neither a patient nor a mutable appointment reference. */
public final class BillSummary implements Serializable {
    private static final long serialVersionUID = 1L;
    private final long appointmentId;
    private final BigDecimal subtotal;
    private final BigDecimal discount;
    private final BigDecimal tax;
    private final BigDecimal total;

    BillSummary(long appointmentId, BigDecimal subtotal, BigDecimal discount, BigDecimal tax) {
        this.appointmentId = appointmentId;
        this.subtotal = subtotal;
        this.discount = discount;
        this.tax = tax;
        this.total = subtotal.subtract(discount).add(tax);
    }

    public long getAppointmentId() { return appointmentId; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getDiscount() { return discount; }
    public BigDecimal getTax() { return tax; }
    public BigDecimal getTotal() { return total; }

    @Override
    public String toString() {
        return "Appointment #" + appointmentId + " | Subtotal " + subtotal + " | Discount "
                + discount + " | Tax " + tax + " | Total INR " + total;
    }
}
