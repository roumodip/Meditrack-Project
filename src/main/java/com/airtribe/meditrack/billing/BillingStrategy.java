package com.airtribe.meditrack.billing;

import com.airtribe.meditrack.constants.Constants;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Choose the discount independently of the type of visit. */
public enum BillingStrategy {
    STANDARD {
        @Override
        public BigDecimal discount(BigDecimal subtotal) {
            return new BigDecimal("0.00");
        }
    },
    MEMBER {
        @Override
        public BigDecimal discount(BigDecimal subtotal) {
            return subtotal.multiply(Constants.DISCOUNT_RATE).setScale(2, RoundingMode.HALF_UP);
        }
    };

    public abstract BigDecimal discount(BigDecimal subtotal);
}
