package org.ikigaidigital.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.ikigaidigital.application.port.in.GetTimeDepositsUseCase;
import org.ikigaidigital.application.port.in.UpdateBalancesUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/time-deposits")
class TimeDepositController {

    private static final Logger log = LoggerFactory.getLogger(TimeDepositController.class);

    private final GetTimeDepositsUseCase getTimeDeposits;
    private final UpdateBalancesUseCase updateBalances;
    private final Clock clock;

    TimeDepositController(GetTimeDepositsUseCase getTimeDeposits, UpdateBalancesUseCase updateBalances,
                          Clock clock) {
        this.getTimeDeposits = getTimeDeposits;
        this.updateBalances = updateBalances;
        this.clock = clock;
    }

    @Operation(summary = "List all time deposits with their withdrawals, ordered by id")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    List<TimeDepositResponse> getAll() {
        return getTimeDeposits.getAll().stream().map(TimeDepositResponse::from).toList();
    }

    @Operation(summary = "Update the balances of all time deposits",
            description = "Adds one month of interest to every deposit that earns it on the given date. "
                    + "Each call adds another month of interest, even for the same date.")
    @ApiResponse(responseCode = "204", description = "All deposits processed")
    @ApiResponse(responseCode = "400", description = "Malformed date")
    @PostMapping("/update-balances")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void updateBalances(
            @Parameter(description = "As-of date, for example 2026-12-19. Defaults to today.")
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate date) {
        long startedAt = System.nanoTime();
        LocalDate asOfDate = date != null ? date : LocalDate.now(clock);

        updateBalances.updateBalances(asOfDate);

        log.info("Balance update completed: asOfDate={} dateDefaulted={} durationMs={}",
                asOfDate, date == null, Duration.ofNanos(System.nanoTime() - startedAt).toMillis());
    }
}
