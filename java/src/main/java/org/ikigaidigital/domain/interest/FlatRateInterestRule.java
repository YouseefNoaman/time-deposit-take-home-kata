package org.ikigaidigital.domain.interest;

/**
 * A fixed annual rate, earned while the deposit's age lies strictly between the two bounds.
 */
public record FlatRateInterestRule(String planType, double annualRate, long earnsAfterDays, long earnsBeforeDays)
        implements InterestRule {

    public static final long NO_UPPER_BOUND = Long.MAX_VALUE;

    @Override
    public double monthlyInterest(InterestInput input) {
        long age = input.ageInDays();
        if (age <= earnsAfterDays || age >= earnsBeforeDays) {
            return 0;
        }
        // The order matters: dividing the rate by 12 first changes some results by a cent.
        return input.balance() * annualRate / 12;
    }
}
