package org.ikigaidigital.adapter.out.persistence;

import org.ikigaidigital.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class DatabaseSchemaTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void columnsHaveTheNamesTypesAndNullabilityOfTheBrief() {
        List<String> columns = jdbc.queryForList("""
                select concat_ws(' ', table_name, column_name, data_type,
                                 character_maximum_length,
                                 case when data_type = 'numeric'
                                      then numeric_precision || ',' || numeric_scale end,
                                 case is_nullable when 'NO' then 'required' else 'nullable' end)
                from information_schema.columns
                where table_schema = 'public' and table_name <> 'flyway_schema_history'
                order by table_name, ordinal_position
                """, String.class);

        assertThat(columns).containsExactlyInAnyOrder(
                "timeDeposits id integer required",
                "timeDeposits planType character varying 50 required",
                "timeDeposits openedDate date required",
                "timeDeposits lastInterestAppliedDate date nullable",
                "timeDeposits balance numeric 15,2 required",
                "withdrawals id integer required",
                "withdrawals timeDepositId integer required",
                "withdrawals amount numeric 15,2 required",
                "withdrawals date date required");
    }

    @Test
    void tablesHaveTheirKeysAndTheForeignKeyIsIndexed() {
        List<String> keys = jdbc.queryForList("""
                select conrelid::regclass || ' ' || pg_get_constraintdef(oid)
                from pg_constraint
                where conrelid in ('"timeDeposits"'::regclass, 'withdrawals'::regclass)
                  and contype in ('p', 'f')
                """, String.class);
        List<String> indexes = jdbc.queryForList("""
                select indexname from pg_indexes
                where schemaname = 'public' and tablename <> 'flyway_schema_history'
                """, String.class);

        assertThat(keys).containsExactlyInAnyOrder(
                "\"timeDeposits\" PRIMARY KEY (id)",
                "withdrawals PRIMARY KEY (id)",
                "withdrawals FOREIGN KEY (\"timeDepositId\") REFERENCES \"timeDeposits\"(id)");
        assertThat(indexes).containsExactlyInAnyOrder(
                "timeDeposits_pkey", "withdrawals_pkey", "withdrawals_timeDepositId_idx");
    }
}
