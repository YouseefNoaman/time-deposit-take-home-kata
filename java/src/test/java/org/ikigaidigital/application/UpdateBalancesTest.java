package org.ikigaidigital.application;

import org.ikigaidigital.IntegrationTest;
import org.ikigaidigital.application.model.TimeDepositView;
import org.ikigaidigital.application.model.WithdrawalView;
import org.ikigaidigital.application.port.in.GetTimeDepositsUseCase;
import org.ikigaidigital.application.port.in.UpdateBalancesUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@IntegrationTest
class UpdateBalancesTest {

    private static final LocalDate AS_OF = LocalDate.of(2026, 12, 19);

    @Autowired
    private UpdateBalancesUseCase updateBalances;

    @Autowired
    private GetTimeDepositsUseCase getTimeDeposits;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @Sql(scripts = "/sql/empty-tables.sql", statements = """
            insert into "timeDeposits" ("id", "planType", "openedDate", "lastInterestAppliedDate", "balance") values
              (1, 'basic', '2026-06-01', null, 1000.10),
              (2, 'student', '2025-01-15', '2026-01-15', 3000.00),
              (3, 'premium', '2026-09-01', '2026-11-19', 20000.00);
            insert into "withdrawals" ("id", "timeDepositId", "amount", "date") values
              (1, 1, 500.00, '2026-07-10'),
              (2, 2, 250.50, '2026-09-05');
            """)
    void storesTheNewBalancesAndDatesAndLeavesTheRestAlone() {
        updateBalances.updateBalances(AS_OF);

        assertThat(getTimeDeposits.getAll()).containsExactly(
                new TimeDepositView(1, "basic", new BigDecimal("1000.93"),
                        LocalDate.of(2026, 6, 1), LocalDate.of(2026, 12, 19), List.of(
                                new WithdrawalView(1, new BigDecimal("500.00"), LocalDate.of(2026, 7, 10)))),
                new TimeDepositView(2, "student", new BigDecimal("3000.00"),
                        LocalDate.of(2025, 1, 15), LocalDate.of(2026, 1, 15), List.of(
                                new WithdrawalView(2, new BigDecimal("250.50"), LocalDate.of(2026, 9, 5)))),
                new TimeDepositView(3, "premium", new BigDecimal("20083.33"),
                        LocalDate.of(2026, 9, 1), LocalDate.of(2026, 12, 19), List.of()));
    }

    @Test
    @Timeout(30)
    @Sql(scripts = "/sql/empty-tables.sql", statements = """
            insert into "timeDeposits" ("id", "planType", "openedDate", "balance")
            values (1, 'basic', '2026-06-01', 10000.00);
            """)
    void waitsForAConcurrentUpdateAndWorksFromItsCommittedBalance() throws Exception {
        CompletableFuture<Void> update;
        try (Connection otherUpdate = dataSource.getConnection();
             Statement statement = otherUpdate.createStatement()) {
            otherUpdate.setAutoCommit(false);
            try {
                statement.execute("select * from \"timeDeposits\" for update");
                update = CompletableFuture.runAsync(() -> updateBalances.updateBalances(AS_OF));
                await().until(this::aSessionIsWaitingForALock);
                statement.execute("update \"timeDeposits\" set \"balance\" = 20000.00");
                otherUpdate.commit();
            } finally {
                otherUpdate.rollback();
            }
        }
        update.get();

        assertThat(jdbc.queryForObject("select \"balance\" from \"timeDeposits\"", BigDecimal.class))
                .isEqualTo(new BigDecimal("20016.67"));
    }

    private boolean aSessionIsWaitingForALock() {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from pg_stat_activity
                               where datname = current_database() and wait_event_type = 'Lock')
                """, Boolean.class));
    }
}
