package com.locklab.service.price;

import com.locklab.repository.price.PriceJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class GapLockPriceService {

    private final PriceJpaRepository priceJpaRepository;

    @Transactional
    public int updateByRangeWithIndex(String category, BigDecimal rate,
                                      BigDecimal minAmount, BigDecimal maxAmount) {
        return priceJpaRepository.updateAmountByRange(category, rate, minAmount, maxAmount);
    }

    @Transactional
    public int updateByRangeWithoutIndex(BigDecimal rate,
                                         BigDecimal minAmount, BigDecimal maxAmount) {
        return priceJpaRepository.updateAmountByRangeNoIndex(rate, minAmount, maxAmount);
    }
}
