package org.ikigaidigital;

import org.ikigaidigital.domain.interest.InterestInput;
import org.ikigaidigital.domain.interest.InterestRule;
import org.ikigaidigital.domain.interest.StandardInterestRules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class TimeDepositCalculator {

    private final Map<String, InterestRule> rulesByPlanType;

    public TimeDepositCalculator() {
        this(StandardInterestRules.all());
    }

    public TimeDepositCalculator(List<InterestRule> rules) {
        this.rulesByPlanType = rules.stream()
                .collect(Collectors.toMap(InterestRule::planType, Function.identity()));
    }

    public void updateBalance(List<TimeDeposit> xs, LocalDate asOfDate) {
        for (TimeDeposit deposit : xs) {
            double interest = monthlyInterest(deposit, asOfDate);
            deposit.setBalance(deposit.getBalance() + roundToCents(interest));
            if (interest > 0) {
                deposit.setLastInterestAppliedDate(asOfDate);
            }
        }
    }

    private double monthlyInterest(TimeDeposit deposit, LocalDate asOfDate) {
        InterestRule rule = rulesByPlanType.get(deposit.getPlanType());
        if (rule == null) {
            return 0;
        }
        return rule.monthlyInterest(new InterestInput(deposit.getBalance(), deposit.getOpenedDate(), asOfDate));
    }

    private static double roundToCents(double interest) {
        // Rounds the exact binary value; BigDecimal.valueOf would change some results by a cent.
        return new BigDecimal(interest).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
