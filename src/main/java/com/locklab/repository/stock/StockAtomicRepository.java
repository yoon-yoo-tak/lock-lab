package com.locklab.repository.stock;

import com.locklab.domain.stock.Stock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockAtomicRepository extends JpaRepository<Stock, Long> {

    @Modifying
    @Query(value = "UPDATE stock SET quantity = quantity - :amount WHERE id = :id AND quantity >= :amount",
            nativeQuery = true)
    int decreaseQuantity(@Param("id") Long id, @Param("amount") int amount);
}
