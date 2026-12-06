package com.csie.proiectmpai.service.promotion.factory;

import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.service.promotion.CartPricing;

public interface PromotionDecoratorFactory {

    PromotionType supports();

    CartPricing createDecorator(CartPricing delegate, Promotion promotion);
}
