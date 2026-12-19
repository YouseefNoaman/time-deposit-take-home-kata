package org.ikigaidigital.adapter.out.persistence;

import org.ikigaidigital.application.model.TimeDepositView;
import org.ikigaidigital.application.model.WithdrawalView;
import org.ikigaidigital.application.port.out.TimeDepositRepository;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
class TimeDepositPersistenceAdapter implements TimeDepositRepository {

    private final TimeDepositJpaRepository jpaRepository;

    TimeDepositPersistenceAdapter(TimeDepositJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public List<TimeDepositView> findAllWithWithdrawals() {
        return jpaRepository.findAllWithWithdrawals().stream()
                .map(TimeDepositPersistenceAdapter::toView)
                .toList();
    }

    private static TimeDepositView toView(TimeDepositEntity entity) {
        List<WithdrawalView> withdrawals = entity.getWithdrawals().stream()
                .map(withdrawal -> new WithdrawalView(
                        withdrawal.getId(), withdrawal.getAmount(), withdrawal.getDate()))
                .toList();
        return new TimeDepositView(entity.getId(), entity.getPlanType(), entity.getBalance(),
                entity.getOpenedDate(), entity.getLastInterestAppliedDate(), withdrawals);
    }
}
