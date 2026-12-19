package org.ikigaidigital.adapter.out.persistence;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.ikigaidigital.IntegrationTest;
import org.ikigaidigital.application.model.TimeDepositView;
import org.ikigaidigital.application.model.WithdrawalView;
import org.ikigaidigital.application.port.out.TimeDepositRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@Sql(scripts = "/sql/empty-tables.sql", statements = """
        insert into "timeDeposits" ("id", "planType", "openedDate", "lastInterestAppliedDate", "balance") values
          (3, 'premium', '2026-09-01', null, 20000.00),
          (1, 'basic', '2026-06-01', '2026-11-30', 10000.10),
          (2, 'student', '2026-10-01', null, 5000.00);
        insert into "withdrawals" ("id", "timeDepositId", "amount", "date") values
          (12, 1, 250.50, '2026-09-05'),
          (11, 1, 500.00, '2026-07-10'),
          (13, 2, 100.00, '2026-11-20');
        """)
class ReadTimeDepositsTest {

    @Autowired
    private TimeDepositRepository repository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void readsEveryDepositWithItsWithdrawalsInIdOrder() {
        assertThat(repository.findAllWithWithdrawals()).containsExactly(
                new TimeDepositView(1, "basic", new BigDecimal("10000.10"),
                        LocalDate.of(2026, 6, 1), LocalDate.of(2026, 11, 30), List.of(
                                new WithdrawalView(11, new BigDecimal("500.00"), LocalDate.of(2026, 7, 10)),
                                new WithdrawalView(12, new BigDecimal("250.50"), LocalDate.of(2026, 9, 5)))),
                new TimeDepositView(2, "student", new BigDecimal("5000.00"),
                        LocalDate.of(2026, 10, 1), null, List.of(
                                new WithdrawalView(13, new BigDecimal("100.00"), LocalDate.of(2026, 11, 20)))),
                new TimeDepositView(3, "premium", new BigDecimal("20000.00"),
                        LocalDate.of(2026, 9, 1), null, List.of()));
    }

    @Test
    void readsEverythingWithOneSqlStatement() {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        repository.findAllWithWithdrawals();

        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }
}
