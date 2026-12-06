package com.csie.proiectmpai.service.promotion.factory;

import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.service.promotion.CartPricing;
import com.csie.proiectmpai.service.promotion.ThresholdDiscountDecorator;
import org.springframework.stereotype.Component;

@Component
public class ThresholdPromotionFactory implements PromotionDecoratorFactory {
    @Override
    public PromotionType supports() {
        return PromotionType.THRESHOLD;
    }

    @Override
    public CartPricing createDecorator(CartPricing delegate, Promotion promotion) {
        return new ThresholdDiscountDecorator(delegate, promotion);
    }
}
