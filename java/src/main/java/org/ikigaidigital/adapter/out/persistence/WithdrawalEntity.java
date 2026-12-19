package org.ikigaidigital.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Immutable
@Table(name = "\"withdrawals\"")
class WithdrawalEntity {

    @Id
    @Column(name = "\"id\"")
    private Integer id;

    @Column(name = "\"amount\"", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "\"date\"", nullable = false)
    private LocalDate date;

    protected WithdrawalEntity() {
    }

    Integer getId() {
        return id;
    }

    BigDecimal getAmount() {
        return amount;
    }

    LocalDate getDate() {
        return date;
    }
}
