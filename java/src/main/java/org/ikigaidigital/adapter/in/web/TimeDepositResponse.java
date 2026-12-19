package org.ikigaidigital.adapter.in.web;

import io.swagger.v3.oas.annotations.media.Schema;
import org.ikigaidigital.application.model.TimeDepositView;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

record TimeDepositResponse(
        int id,
        String planType,
        BigDecimal balance,
        LocalDate openedDate,
        @Schema(types = {"string", "null"}, format = "date") LocalDate lastInterestAppliedDate,
        List<WithdrawalResponse> withdrawals) {

    static TimeDepositResponse from(TimeDepositView view) {
        return new TimeDepositResponse(view.id(), view.planType(), view.balance(), view.openedDate(),
                view.lastInterestAppliedDate(),
                view.withdrawals().stream().map(WithdrawalResponse::from).toList());
    }
}
