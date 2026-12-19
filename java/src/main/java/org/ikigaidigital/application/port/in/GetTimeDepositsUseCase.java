package org.ikigaidigital.application.port.in;

import org.ikigaidigital.application.model.TimeDepositView;

import java.util.List;

public interface GetTimeDepositsUseCase {

    List<TimeDepositView> getAll();
}
