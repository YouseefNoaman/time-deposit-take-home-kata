package org.ikigaidigital;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

/** Follows the steps in README.md on the real seed data. Its values repeat the table there: update both together. */
@IntegrationTest
@Sql({"/sql/empty-tables.sql", "/db/migration/V2__seed_time_deposits.sql"})
class ReadmeWalkthroughTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void oneUpdateOfTheSeedDataGivesTheBalancesInTheReadme() {
        assertThat(mvc.post().uri("/time-deposits/update-balances?date=2026-12-19"))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/time-deposits")).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                [
                  {
                    "id": 1, "planType": "basic", "balance": 10008.33,
                    "openedDate": "2026-06-01", "lastInterestAppliedDate": "2026-12-19",
                    "withdrawals": [
                      {"id": 1, "amount": 500.00, "date": "2026-07-10"},
                      {"id": 2, "amount": 250.50, "date": "2026-09-05"}
                    ]
                  },
                  {
                    "id": 2, "planType": "student", "balance": 5012.50,
                    "openedDate": "2026-10-01", "lastInterestAppliedDate": "2026-12-19",
                    "withdrawals": [{"id": 3, "amount": 100.00, "date": "2026-11-20"}]
                  },
                  {
                    "id": 3, "planType": "premium", "balance": 20083.33,
                    "openedDate": "2026-09-01", "lastInterestAppliedDate": "2026-12-19",
                    "withdrawals": []
                  },
                  {
                    "id": 4, "planType": "student", "balance": 3000.00,
                    "openedDate": "2025-01-15", "lastInterestAppliedDate": "2026-01-15",
                    "withdrawals": []
                  },
                  {
                    "id": 5, "planType": "premium", "balance": 8000.00,
                    "openedDate": "2026-11-14", "lastInterestAppliedDate": null,
                    "withdrawals": []
                  },
                  {
                    "id": 6, "planType": "gold", "balance": 1000.00,
                    "openedDate": "2026-06-01", "lastInterestAppliedDate": null,
                    "withdrawals": []
                  }
                ]
                """);
    }
}
