package com.personal.smartpark.repo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.personal.smartpark.model.Payment;

@Repository
public interface PaymentRepo extends JpaRepository<Payment, Long> {

    @EntityGraph(attributePaths = {"session", "session.vehicle", "session.slot"})
    Page<Payment> findAllBy(Pageable pageable);

    List<Payment> findBySessionIdIn(Collection<Long> sessionIds);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.status = com.personal.smartpark.model.PaymentStatus.SUCCESS")
    BigDecimal totalRevenue();

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.status = com.personal.smartpark.model.PaymentStatus.SUCCESS and p.paidAt >= :since")
    BigDecimal revenueSince(@Param("since") Instant since);
}
