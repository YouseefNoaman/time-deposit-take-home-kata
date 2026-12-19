package org.ikigaidigital.application.port.out;

import org.ikigaidigital.TimeDeposit;
import org.ikigaidigital.application.model.TimeDepositView;

import java.util.List;

public interface TimeDepositRepository {

    /** Every deposit with its withdrawals, both ordered by id. */
    List<TimeDepositView> findAllWithWithdrawals();

    /**
     * Every deposit, locked against other updates until the caller's transaction ends.
     * Fails when the caller has no transaction.
     */
    List<TimeDeposit> findAllForUpdate();

    /**
     * Stores the balance and interest date of deposits loaded by {@link #findAllForUpdate()}.
     * Must run in the same transaction, and fails when the caller has none.
     */
    void saveBalances(List<TimeDeposit> deposits);
}
