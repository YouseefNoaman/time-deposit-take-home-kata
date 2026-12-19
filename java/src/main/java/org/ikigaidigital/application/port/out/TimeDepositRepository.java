package org.ikigaidigital.application.port.out;

import org.ikigaidigital.application.model.TimeDepositView;

import java.util.List;

public interface TimeDepositRepository {

    /** Every deposit with its withdrawals, both ordered by id. */
    List<TimeDepositView> findAllWithWithdrawals();
}
