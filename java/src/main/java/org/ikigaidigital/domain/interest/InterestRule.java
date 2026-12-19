package org.ikigaidigital.domain.interest;

public interface InterestRule {

    String planType();

    /** One month of interest, unrounded. Zero when the deposit earns nothing. */
    double monthlyInterest(InterestInput input);
}
