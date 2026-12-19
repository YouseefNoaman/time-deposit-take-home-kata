package org.ikigaidigital.application.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** A stored deposit as it is read back, with its withdrawals. */
public record TimeDepositView(
        int id,
        String planType,
        BigDecimal balance,
        LocalDate openedDate,
        LocalDate lastInterestAppliedDate,
        List<WithdrawalView> withdrawals) {
}
