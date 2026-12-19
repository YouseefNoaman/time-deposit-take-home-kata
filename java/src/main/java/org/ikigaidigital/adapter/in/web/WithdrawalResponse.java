package org.ikigaidigital.adapter.in.web;

import org.ikigaidigital.application.model.WithdrawalView;

import java.math.BigDecimal;
import java.time.LocalDate;

record WithdrawalResponse(int id, BigDecimal amount, LocalDate date) {

    static WithdrawalResponse from(WithdrawalView view) {
        return new WithdrawalResponse(view.id(), view.amount(), view.date());
    }
}
