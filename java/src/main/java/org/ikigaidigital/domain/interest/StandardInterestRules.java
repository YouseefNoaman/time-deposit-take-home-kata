package org.ikigaidigital.domain.interest;

import java.util.List;

import static org.ikigaidigital.domain.interest.FlatRateInterestRule.NO_UPPER_BOUND;

/** The bank's current plans. A new plan is one more entry here. */
public final class StandardInterestRules {

    private StandardInterestRules() {
    }

    public static List<InterestRule> all() {
        return List.of(
                new FlatRateInterestRule("basic", 0.01, 30, NO_UPPER_BOUND),
                new FlatRateInterestRule("student", 0.03, 30, 366),
                new FlatRateInterestRule("premium", 0.05, 45, NO_UPPER_BOUND));
    }
}
