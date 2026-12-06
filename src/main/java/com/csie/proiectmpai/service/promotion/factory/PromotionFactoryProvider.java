package com.csie.proiectmpai.service.promotion.factory;

import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.service.promotion.CartPricing;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class PromotionFactoryProvider {

    private final Map<PromotionType, PromotionDecoratorFactory> factories;

    public PromotionFactoryProvider(List<PromotionDecoratorFactory> factoryList) {
        this.factories = new EnumMap<>(PromotionType.class);
        for (PromotionDecoratorFactory factory : factoryList) {
            this.factories.put(factory.supports(), factory);
        }
    }

    public PromotionDecoratorFactory getFactory(PromotionType type) {
        PromotionDecoratorFactory factory = factories.get(type);
        if (factory == null) {
            throw new IllegalArgumentException("Unsupported promotion type: " + type);
        }
        return factory;
    }

    public CartPricing createDecorator(CartPricing delegate, Promotion promotion) {
        return getFactory(promotion.getType()).createDecorator(delegate, promotion);
    }
}
