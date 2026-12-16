package com.sabaresh.insurance.quote;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface QuoteRepository extends JpaRepository<Quote, Long> {

    @Query("select q.customer.id from Quote q where q.id = :quoteId")
    Optional<Long> findCustomerIdByQuoteId(@Param("quoteId") Long quoteId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from Quote q where q.id = :quoteId")
    Optional<Quote> findByIdForUpdate(@Param("quoteId") Long quoteId);
}
