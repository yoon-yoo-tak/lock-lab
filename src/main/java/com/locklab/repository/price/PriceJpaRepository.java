package com.locklab.repository.price;

import com.locklab.domain.price.Price;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface PriceJpaRepository extends JpaRepository<Price, Long> {

    @Modifying
    @Query(value = "UPDATE price SET amount = amount * :rate, version = version + 1 " +
            "WHERE category = :category AND amount BETWEEN :minAmount AND :maxAmount",
            nativeQuery = true)
    int updateAmountByRange(@Param("category") String category,
                            @Param("rate") BigDecimal rate,
                            @Param("minAmount") BigDecimal minAmount,
                            @Param("maxAmount") BigDecimal maxAmount);

    @Modifying
    @Query(value = "UPDATE price SET amount = amount * :rate, version = version + 1 " +
            "WHERE amount BETWEEN :minAmount AND :maxAmount",
            nativeQuery = true)
    int updateAmountByRangeNoIndex(@Param("rate") BigDecimal rate,
                                   @Param("minAmount") BigDecimal minAmount,
                                   @Param("maxAmount") BigDecimal maxAmount);
}
