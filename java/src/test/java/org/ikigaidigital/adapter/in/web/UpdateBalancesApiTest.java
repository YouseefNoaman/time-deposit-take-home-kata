package org.ikigaidigital.adapter.in.web;

import org.ikigaidigital.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@Sql(scripts = "/sql/empty-tables.sql", statements = """
        insert into "timeDeposits" ("id", "planType", "openedDate", "balance")
        values (1, 'premium', '2026-06-01', 3.59);
        """)
class UpdateBalancesApiTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void usesTheGivenDateInsteadOfToday() {
        assertThat(mvc.post().uri("/time-deposits/update-balances?date=2026-12-19"))
                .hasStatus(HttpStatus.NO_CONTENT).body().isEmpty();

        assertDeposit("3.60", "2026-12-19");
    }

    @Test
    void usesTodayInTheClocksZoneWhenNoDateIsGiven() {
        assertThat(mvc.post().uri("/time-deposits/update-balances")).hasStatus(HttpStatus.NO_CONTENT);

        assertDeposit("3.60", "2031-01-15");
    }

    @Test
    void everyCallAddsAnotherMonthToTheStoredBalance() {
        mvc.post().uri("/time-deposits/update-balances?date=2026-12-19").exchange();
        assertDeposit("3.60", "2026-12-19");

        mvc.post().uri("/time-deposits/update-balances?date=2026-12-19").exchange();
        assertDeposit("3.62", "2026-12-19");
    }

    @Test
    void rejectsAMalformedDate() {
        assertThat(mvc.post().uri("/time-deposits/update-balances?date=19-12-2026"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    private void assertDeposit(String balance, String lastInterestAppliedDate) {
        assertThat(mvc.get().uri("/time-deposits")).bodyText().contains(
                "\"balance\":" + balance,
                "\"lastInterestAppliedDate\":\"" + lastInterestAppliedDate + "\"");
    }
}
