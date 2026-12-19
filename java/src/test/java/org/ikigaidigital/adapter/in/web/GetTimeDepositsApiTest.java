package org.ikigaidigital.adapter.in.web;

import org.ikigaidigital.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@Sql("/sql/empty-tables.sql")
class GetTimeDepositsApiTest {

    private static final String DEPOSITS = """
            insert into "timeDeposits" ("id", "planType", "openedDate", "lastInterestAppliedDate", "balance") values
              (2, 'premium', '2026-09-01', '2026-11-30', 12345678.00),
              (1, 'basic', '2026-06-01', null, 10000.10);
            insert into "withdrawals" ("id", "timeDepositId", "amount", "date") values
              (2, 1, 250.50, '2026-09-05'),
              (1, 1, 500.00, '2026-07-10');
            """;

    @Autowired
    private MockMvcTester mvc;

    @Test
    @Sql(scripts = "/sql/empty-tables.sql", statements = DEPOSITS)
    void returnsEveryDepositWithExactlyTheSixFields() {
        assertThat(mvc.get().uri("/time-deposits")).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                [
                  {
                    "id": 1, "planType": "basic", "balance": 10000.10,
                    "openedDate": "2026-06-01", "lastInterestAppliedDate": null,
                    "withdrawals": [
                      {"id": 1, "amount": 500.00, "date": "2026-07-10"},
                      {"id": 2, "amount": 250.50, "date": "2026-09-05"}
                    ]
                  },
                  {
                    "id": 2, "planType": "premium", "balance": 12345678.00,
                    "openedDate": "2026-09-01", "lastInterestAppliedDate": "2026-11-30",
                    "withdrawals": []
                  }
                ]
                """);
    }

    @Test
    @Sql(scripts = "/sql/empty-tables.sql", statements = DEPOSITS)
    void writesMoneyWithTwoDecimals() {
        assertThat(mvc.get().uri("/time-deposits")).bodyText().contains(
                "\"balance\":10000.10", "\"balance\":12345678.00",
                "\"amount\":500.00", "\"amount\":250.50");
    }

    @Test
    void returnsAnEmptyArrayWhenThereAreNoDeposits() {
        assertThat(mvc.get().uri("/time-deposits")).hasStatusOk().hasBodyTextEqualTo("[]");
    }
}
