package org.ikigaidigital.domain.interest;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record InterestInput(double balance, LocalDate openedDate, LocalDate asOfDate) {

    public long ageInDays() {
        return ChronoUnit.DAYS.between(openedDate, asOfDate);
    }
}
