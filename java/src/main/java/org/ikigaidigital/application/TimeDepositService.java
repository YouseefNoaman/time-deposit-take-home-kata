package org.ikigaidigital.application;

import org.ikigaidigital.application.model.TimeDepositView;
import org.ikigaidigital.application.port.in.GetTimeDepositsUseCase;
import org.ikigaidigital.application.port.out.TimeDepositRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
class TimeDepositService implements GetTimeDepositsUseCase {

    private final TimeDepositRepository repository;

    TimeDepositService(TimeDepositRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TimeDepositView> getAll() {
        return repository.findAllWithWithdrawals();
    }
}
