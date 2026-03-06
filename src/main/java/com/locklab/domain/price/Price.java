package com.locklab.domain.price;

import com.locklab.domain.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "price", indexes = {
        @Index(name = "idx_price_category_amount", columnList = "category, amount")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Price extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String category;

    private BigDecimal amount;

    @Version
    private Long version;

    public Price(String category, BigDecimal amount) {
        this.category = category;
        this.amount = amount;
    }
}
