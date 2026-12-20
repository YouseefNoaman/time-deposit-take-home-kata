package org.ikigaidigital;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
@Sql(scripts = "/sql/empty-tables.sql", statements = """
        insert into "timeDeposits" ("id", "planType", "openedDate", "balance")
        values (1, 'basic', '2026-06-01', 77777.00);
        """)
class FailedWriteLoggingTest {

    @Autowired
    private MockMvcTester mvc;

    /** PostgreSQL rejects the date, and the driver puts the failed statement and its values into the error. */
    @Test
    void aFailedWriteDoesNotLogABalance(CapturedOutput output) {
        assertThat(mvc.post().uri(URI.create("/time-deposits/update-balances?date=%2B9999999-01-01")))
                .hasFailed();

        assertThat(output).contains("date out of range");
        assertThat(output).doesNotContain("77777.00", "77841.81");
    }
}
