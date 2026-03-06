package com.locklab.service.stock;

import com.locklab.domain.stock.Stock;
import com.locklab.repository.stock.StockJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OptimisticLockStockService {

    private final StockJpaRepository stockJpaRepository;

    @Transactional
    public void decrease(Long id, int amount) {
        Stock stock = stockJpaRepository.findByIdWithOptimisticLock(id)
                .orElseThrow(() -> new IllegalArgumentException("Stock not found: " + id));
        stock.decrease(amount);
    }
}
