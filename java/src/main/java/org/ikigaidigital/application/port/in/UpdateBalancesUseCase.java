package org.ikigaidigital.application.port.in;

import java.time.LocalDate;

public interface UpdateBalancesUseCase {

    /** Adds one month of interest to every deposit that earns it. Each call adds another month. */
    void updateBalances(LocalDate asOfDate);
}
