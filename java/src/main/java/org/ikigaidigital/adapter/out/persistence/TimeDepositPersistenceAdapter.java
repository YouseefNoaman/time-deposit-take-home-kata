package org.ikigaidigital.adapter.out.persistence;

import org.ikigaidigital.TimeDeposit;
import org.ikigaidigital.application.model.TimeDepositView;
import org.ikigaidigital.application.model.WithdrawalView;
import org.ikigaidigital.application.port.out.TimeDepositRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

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

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<TimeDeposit> findAllForUpdate() {
        return jpaRepository.findAllForUpdate().stream()
                .map(TimeDepositPersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void saveBalances(List<TimeDeposit> deposits) {
        // The entities are already loaded, so findById costs no SQL and the commit writes the changes.
        for (TimeDeposit deposit : deposits) {
            jpaRepository.findById(deposit.getId()).orElseThrow().updateBalance(
                    BalanceMapper.toColumn(deposit.getBalance()), deposit.getLastInterestAppliedDate());
        }
    }

    private static TimeDeposit toDomain(TimeDepositEntity entity) {
        // Without the stored date, saving a deposit that earned nothing would erase it.
        return new TimeDeposit(entity.getId(), entity.getPlanType(),
                BalanceMapper.toDomain(entity.getBalance()), entity.getOpenedDate(),
                entity.getLastInterestAppliedDate());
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
