package org.ikigaidigital;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins what the original calculator returns. Every expected value was read from a run of that
 * code and is compared exactly, including floating-point noise such as 1000.9300000000001.
 */
class TimeDepositCalculatorTest {

    private static final LocalDate AS_OF = LocalDate.of(2026, 12, 19);

    private final TimeDepositCalculator calculator = new TimeDepositCalculator();

    @ParameterizedTest(name = "{0}, {1} days old: {2} becomes {3}, interest date {4}")
    @CsvSource(delimiter = '|', textBlock = """
            # plan  | age |    balance |   new balance      | interest date

            # Basic earns 1% a year after 30 days
            basic   |  30 |   12000.00 |   12000.00         |
            basic   |  31 |   12000.00 |   12010.00         | 2026-12-19
            basic   |  45 |   12000.00 |   12010.00         | 2026-12-19
            basic   |  46 |   12000.00 |   12010.00         | 2026-12-19
            basic   | 365 |   12000.00 |   12010.00         | 2026-12-19
            basic   | 366 |   12000.00 |   12010.00         | 2026-12-19

            # Student earns 3% a year after 30 days and stops at 366
            student |  30 |   12000.00 |   12000.00         |
            student |  31 |   12000.00 |   12030.00         | 2026-12-19
            student |  45 |   12000.00 |   12030.00         | 2026-12-19
            student |  46 |   12000.00 |   12030.00         | 2026-12-19
            student | 365 |   12000.00 |   12030.00         | 2026-12-19
            student | 366 |   12000.00 |   12000.00         |

            # Premium earns 5% a year after 45 days
            premium |  30 |   12000.00 |   12000.00         |
            premium |  31 |   12000.00 |   12000.00         |
            premium |  45 |   12000.00 |   12000.00         |
            premium |  46 |   12000.00 |   12050.00         | 2026-12-19
            premium | 365 |   12000.00 |   12050.00         | 2026-12-19
            premium | 366 |   12000.00 |   12050.00         | 2026-12-19

            # Opened after the as-of date
            basic   | -60 |   12000.00 |   12000.00         |

            # Unknown plans earn nothing, and plan names are case-sensitive
            gold    |  60 |   12000.00 |   12000.00         |
            BASIC   |  60 |   12000.00 |   12000.00         |

            # Zero and negative balances; negative interest is applied but not dated
            basic   |  60 |       0.00 |       0.00         |
            basic   |  60 |    -150.00 |    -150.13         |

            # Interest is rounded half up from its exact binary value
            basic   |  60 | 1234567.00 | 1235595.81         | 2026-12-19
            basic   |  60 |     150.00 |     150.13         | 2026-12-19
            basic   |  60 |      18.00 |      18.01         | 2026-12-19
            premium |  60 |      18.00 |      18.07         | 2026-12-19
            basic   |  60 |      30.00 |      30.02         | 2026-12-19
            student |  60 |      10.00 |      10.02         | 2026-12-19
            premium |  60 |      42.00 |      42.18         | 2026-12-19

            # The new balance itself is not rounded
            basic   |  60 |    1000.10 |    1000.9300000000001 | 2026-12-19

            # Interest that rounds to 0.00 still sets the date
            basic   |  60 |       1.00 |       1.00         | 2026-12-19
            """)
    void appliesOneMonthOfInterest(String planType, int ageInDays, double balance,
                                   double expectedBalance, LocalDate expectedInterestDate) {
        TimeDeposit deposit = new TimeDeposit(1, planType, balance, AS_OF.minusDays(ageInDays));

        calculator.updateBalance(List.of(deposit), AS_OF);

        assertThat(deposit.getBalance()).isEqualTo(expectedBalance);
        assertThat(deposit.getLastInterestAppliedDate()).isEqualTo(expectedInterestDate);
    }

    @Test
    void keepsTheStoredInterestDateWhenNothingIsEarned() {
        TimeDeposit deposit = new TimeDeposit(1, "student", 3000.00,
                LocalDate.of(2025, 1, 15), LocalDate.of(2026, 1, 15));

        calculator.updateBalance(List.of(deposit), AS_OF);

        assertThat(deposit.getBalance()).isEqualTo(3000.00);
        assertThat(deposit.getLastInterestAppliedDate()).isEqualTo(LocalDate.of(2026, 1, 15));
    }

    @Test
    void everyRunAddsInterestToTheNewBalanceEvenOnTheSameDay() {
        TimeDeposit deposit = new TimeDeposit(1, "premium", 10000.00, LocalDate.of(2026, 6, 1));

        calculator.updateBalance(List.of(deposit), AS_OF);
        assertThat(deposit.getBalance()).isEqualTo(10041.67);

        calculator.updateBalance(List.of(deposit), AS_OF);
        assertThat(deposit.getBalance()).isEqualTo(10083.51);
        assertThat(deposit.getLastInterestAppliedDate()).isEqualTo(LocalDate.of(2026, 12, 19));

        calculator.updateBalance(List.of(deposit), LocalDate.of(2027, 1, 19));
        assertThat(deposit.getBalance()).isEqualTo(10125.52);
        assertThat(deposit.getLastInterestAppliedDate()).isEqualTo(LocalDate.of(2027, 1, 19));
    }

    @Test
    void updatesEachDepositInAMixedListByItsOwnPlan() {
        TimeDeposit unknown = new TimeDeposit(1, "gold", 1000.00, LocalDate.of(2026, 6, 1));
        TimeDeposit basic = new TimeDeposit(2, "basic", 10000.00, LocalDate.of(2026, 6, 1));
        TimeDeposit student = new TimeDeposit(3, "student", 5000.00, LocalDate.of(2026, 10, 1));
        TimeDeposit premium = new TimeDeposit(4, "premium", 20000.00, LocalDate.of(2026, 9, 1));

        calculator.updateBalance(List.of(unknown, basic, student, premium), AS_OF);

        assertThat(unknown.getBalance()).isEqualTo(1000.00);
        assertThat(basic.getBalance()).isEqualTo(10008.33);
        assertThat(student.getBalance()).isEqualTo(5012.50);
        assertThat(premium.getBalance()).isEqualTo(20083.33);
        assertThat(unknown.getLastInterestAppliedDate()).isNull();
        assertThat(basic.getLastInterestAppliedDate()).isEqualTo(LocalDate.of(2026, 12, 19));
        assertThat(student.getLastInterestAppliedDate()).isEqualTo(LocalDate.of(2026, 12, 19));
        assertThat(premium.getLastInterestAppliedDate()).isEqualTo(LocalDate.of(2026, 12, 19));
    }
}
