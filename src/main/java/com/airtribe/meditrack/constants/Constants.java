package com.airtribe.meditrack.constants;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Classroom pricing and local storage defaults. All amounts use INR. */
public final class Constants {
    public static final BigDecimal TAX_RATE = new BigDecimal("0.05");
    public static final BigDecimal EXTENDED_FEE = new BigDecimal("200.00");
    public static final BigDecimal DISCOUNT_RATE = new BigDecimal("0.10");
    public static final Path DATA_FILE;
    public static final int SLOT_MINUTES = 30;

    static {
        DATA_FILE = Paths.get("data", "clinic.csv");
    }

    private Constants() { }
}
