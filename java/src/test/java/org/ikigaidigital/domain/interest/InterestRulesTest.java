package org.ikigaidigital.domain.interest;

import org.ikigaidigital.TimeDeposit;
import org.ikigaidigital.TimeDepositCalculator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InterestRulesTest {

    private static final LocalDate OPENED = LocalDate.of(2026, 6, 1);
    private static final LocalDate AS_OF = LocalDate.of(2026, 12, 19);

    @Test
    void aNewPlanIsAddedByPassingItsRuleToTheCalculator() {
        InterestRule fixedAmount = new InterestRule() {
            @Override
            public String planType() {
                return "loyalty";
            }

            @Override
            public double monthlyInterest(InterestInput input) {
                return 7.50;
            }
        };
        TimeDeposit deposit = new TimeDeposit(1, "loyalty", 100.00, OPENED);

        new TimeDepositCalculator(List.of(fixedAmount)).updateBalance(List.of(deposit), AS_OF);

        assertThat(deposit.getBalance()).isEqualTo(107.50);
        assertThat(deposit.getLastInterestAppliedDate()).isEqualTo(AS_OF);
    }

    @Test
    void twoRulesForTheSamePlanAreRejected() {
        List<InterestRule> rules = List.of(
                new FlatRateInterestRule("basic", 0.01, 30, 366),
                new FlatRateInterestRule("basic", 0.02, 30, 366));

        assertThatThrownBy(() -> new TimeDepositCalculator(rules))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("basic");
    }

    @Test
    void aPlanWithoutARuleEarnsNothing() {
        TimeDeposit deposit = new TimeDeposit(1, "basic", 10000.00, OPENED);

        new TimeDepositCalculator(List.of()).updateBalance(List.of(deposit), AS_OF);

        assertThat(deposit.getBalance()).isEqualTo(10000.00);
        assertThat(deposit.getLastInterestAppliedDate()).isNull();
    }
}
