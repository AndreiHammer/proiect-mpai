package com.csie.proiectmpai.utils;

public final class Constants {

    private Constants() {
    }

    // View & Model attributes
    public static final String VIEW_CATALOG = "catalog";
    public static final String MODEL_PAGE = "page";
    public static final String MODEL_FILTER = "filter";

    // Product entity field names (JPA Criteria / Sort)
    public static final String PRODUCT_FIELD_CATEGORY = "category";
    public static final String PRODUCT_FIELD_PRICE = "price";
    public static final String PRODUCT_FIELD_NAME = "name";
    public static final String PRODUCT_FIELD_DESCRIPTION = "description";
    public static final String PRODUCT_FIELD_SKU = "sku";
    public static final String PRODUCT_FIELD_STOCK_QUANTITY = "stockQuantity";
}
