package com.csie.proiectmpai.utils;

public final class Constants {

    private Constants() {
    }

    // View & Model attributes
    public static final String VIEW_CATALOG = "catalog";
    public static final String VIEW_CART = "cart";
    public static final String VIEW_ORDERS = "orders";
    public static final String VIEW_ORDER_DETAIL = "order-detail";
    public static final String VIEW_ADMIN_PRODUCTS = "admin/products";
    public static final String VIEW_ADMIN_PROMOTIONS = "admin/promotions";
    public static final String VIEW_ADMIN_AUDIT = "admin/audit";
    public static final String VIEW_ADMIN_CARTS = "admin/carts";
    public static final String VIEW_ERROR = "error";
    public static final String VIEW_LOGIN = "login";
    public static final String VIEW_REGISTER = "register";
    public static final String MODEL_REGISTRATION_FORM = "registrationForm";
    public static final String MODEL_PAGE = "page";
    public static final String MODEL_PAGINATION = "pagination";
    public static final String MODEL_FILTER = "filter";
    public static final String MODEL_CART = "cart";
    public static final String MODEL_CART_COUNT = "cartCount";
    public static final String MODEL_ACTIVE_PROMOTIONS = "activePromotions";
    public static final String MODEL_CHECKOUT_FORM = "checkoutForm";
    public static final String MODEL_ORDERS = "orders";
    public static final String MODEL_ORDER = "order";
    public static final String MODEL_AUDIT_EVENTS = "auditEvents";
    public static final String MODEL_PRODUCTS = "products";
    public static final String MODEL_PRODUCT_FORM = "productForm";
    public static final String MODEL_PROMOTIONS = "promotions";
    public static final String MODEL_PROMOTION_FORM = "promotionForm";
    public static final String MODEL_CATEGORIES = "categories";
    public static final String MODEL_PROMOTION_TYPES = "promotionTypes";
    public static final String MODEL_AUDIT_TYPES = "auditTypes";
    public static final String MODEL_SELECTED_EVENT_TYPE = "selectedEventType";
    public static final String MODEL_CUSTOMERS = "customers";
    public static final String MODEL_SELECTED_USER_ID = "selectedUserId";
    public static final String MODEL_USER_CARTS = "userCarts";
    public static final String FLASH_SUCCESS = "successMessage";
    public static final String FLASH_ERROR = "errorMessage";

    // Product entity field names (JPA Criteria / Sort)
    public static final String PRODUCT_FIELD_CATEGORY = "category";
    public static final String PRODUCT_FIELD_PRICE = "price";
    public static final String PRODUCT_FIELD_NAME = "name";
    public static final String PRODUCT_FIELD_DESCRIPTION = "description";
    public static final String PRODUCT_FIELD_SKU = "sku";
    public static final String PRODUCT_FIELD_STOCK_QUANTITY = "stockQuantity";

    public static final String PROMOTION_FIELD_ACTIVE = "active";
    public static final String PROMOTION_FIELD_TARGET_CATEGORY = "targetCategory";
    public static final String PROMOTION_FIELD_MIN_ORDER_AMOUNT = "minOrderAmount";
    public static final String PROMOTION_FIELD_PRIORITY = "priority";

    // Money embeddable field names (JPA Criteria)
    public static final String MONEY_FIELD_AMOUNT = "amount";
    public static final String MONEY_FIELD_CURRENCY_CODE = "currencyCode";
}
