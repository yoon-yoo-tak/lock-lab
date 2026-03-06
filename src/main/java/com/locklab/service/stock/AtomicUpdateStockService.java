package com.locklab.service.stock;

import com.locklab.repository.stock.StockAtomicRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AtomicUpdateStockService {

    private final StockAtomicRepository stockAtomicRepository;

    @Transactional
    public boolean decrease(Long id, int amount) {
        int updatedRows = stockAtomicRepository.decreaseQuantity(id, amount);
        return updatedRows > 0;
    }
}
