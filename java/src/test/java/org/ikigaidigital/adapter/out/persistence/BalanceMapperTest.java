package org.ikigaidigital.adapter.out.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class BalanceMapperTest {

    @ParameterizedTest
    @CsvSource({
            "1000.9300000000001, 1000.93",
            "20167.010000000002, 20167.01",
            "3.5999999999999996, 3.60",
            "12345678.0, 12345678.00"
    })
    void storesTheBalanceWithTwoDecimals(double balance, BigDecimal expected) {
        assertThat(BalanceMapper.toColumn(balance)).isEqualTo(expected);
    }

    @Test
    void readsTheStoredBalanceAsADouble() {
        assertThat(BalanceMapper.toDomain(new BigDecimal("1000.93"))).isEqualTo(1000.93);
    }
}
