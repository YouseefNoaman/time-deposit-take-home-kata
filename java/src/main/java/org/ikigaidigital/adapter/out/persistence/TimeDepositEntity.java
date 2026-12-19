package org.ikigaidigital.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Entity
@Table(name = "\"timeDeposits\"")
class TimeDepositEntity {

    @Id
    @Column(name = "\"id\"")
    private Integer id;

    @Column(name = "\"planType\"", nullable = false, updatable = false, length = 50)
    private String planType;

    @Column(name = "\"openedDate\"", nullable = false, updatable = false)
    private LocalDate openedDate;

    @Column(name = "\"lastInterestAppliedDate\"")
    private LocalDate lastInterestAppliedDate;

    @Column(name = "\"balance\"", nullable = false, precision = 15, scale = 2)
    private BigDecimal balance;

    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "\"timeDepositId\"", nullable = false, insertable = false, updatable = false)
    private List<WithdrawalEntity> withdrawals;

    protected TimeDepositEntity() {
    }

    void updateBalance(BigDecimal balance, LocalDate lastInterestAppliedDate) {
        this.balance = balance;
        this.lastInterestAppliedDate = lastInterestAppliedDate;
    }

    Integer getId() {
        return id;
    }

    String getPlanType() {
        return planType;
    }

    LocalDate getOpenedDate() {
        return openedDate;
    }

    LocalDate getLastInterestAppliedDate() {
        return lastInterestAppliedDate;
    }

    BigDecimal getBalance() {
        return balance;
    }

    List<WithdrawalEntity> getWithdrawals() {
        return withdrawals;
    }
}
