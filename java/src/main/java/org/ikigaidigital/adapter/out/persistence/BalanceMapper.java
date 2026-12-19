package org.ikigaidigital.adapter.out.persistence;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Converts between the calculator's double balance and the two-decimal column. */
final class BalanceMapper {

    private BalanceMapper() {
    }

    static double toDomain(BigDecimal balance) {
        return balance.doubleValue();
    }

    static BigDecimal toColumn(double balance) {
        // valueOf is deliberate: it drops binary noise from a balance whose interest is already
        // rounded. It is not the calculator's rounding, which needs new BigDecimal(interest).
        return BigDecimal.valueOf(balance).setScale(2, RoundingMode.HALF_UP);
    }
}
