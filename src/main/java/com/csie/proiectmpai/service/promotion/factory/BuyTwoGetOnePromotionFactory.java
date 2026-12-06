package com.csie.proiectmpai.service.promotion.factory;

import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.service.promotion.BuyTwoGetOneDecorator;
import com.csie.proiectmpai.service.promotion.CartPricing;
import org.springframework.stereotype.Component;

@Component
public class BuyTwoGetOnePromotionFactory implements PromotionDecoratorFactory {
    @Override
    public PromotionType supports() {
        return PromotionType.BUY_TWO_GET_ONE;
    }

    @Override
    public CartPricing createDecorator(CartPricing delegate, Promotion promotion) {
        return new BuyTwoGetOneDecorator(delegate, promotion);
    }
}
