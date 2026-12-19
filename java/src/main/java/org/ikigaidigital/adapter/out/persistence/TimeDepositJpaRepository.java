package org.ikigaidigital.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

interface TimeDepositJpaRepository extends JpaRepository<TimeDepositEntity, Integer> {

    @Query("select d from TimeDepositEntity d left join fetch d.withdrawals w order by d.id, w.id")
    List<TimeDepositEntity> findAllWithWithdrawals();
}
