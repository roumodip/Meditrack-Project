package com.airtribe.meditrack.interfaces;

import com.airtribe.meditrack.entity.BillSummary;

/** A bill can be calculated or printed through the same interface. */
public interface Payable {
    BillSummary generateBill();

    default String receipt() {
        return generateBill().toString();
    }
}
