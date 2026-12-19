package org.ikigaidigital.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import org.ikigaidigital.application.port.in.GetTimeDepositsUseCase;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/time-deposits")
class TimeDepositController {

    private final GetTimeDepositsUseCase getTimeDeposits;

    TimeDepositController(GetTimeDepositsUseCase getTimeDeposits) {
        this.getTimeDeposits = getTimeDeposits;
    }

    @Operation(summary = "List all time deposits with their withdrawals, ordered by id")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    List<TimeDepositResponse> getAll() {
        return getTimeDeposits.getAll().stream().map(TimeDepositResponse::from).toList();
    }
}
