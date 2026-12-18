package com.csie.proiectmpai;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ProiectMpaiApplicationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void contextLoadsAndLiquibaseSeedsInitialDataOnH2() {
        Integer productCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM products", Integer.class);
        Integer promotionCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM promotions", Integer.class);
        Integer bundlePromotions = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM promotions WHERE is_bundle_promotion = TRUE", Integer.class);
        Integer exclusivePromotions = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM promotions WHERE is_bundle_promotion = FALSE", Integer.class);
        Integer auditCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM audit_events", Integer.class);
        Integer orderCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM customer_orders", Integer.class);
        Integer orderItemCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM order_items", Integer.class);
        Integer userCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        Integer adminCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE role = 'ADMIN'", Integer.class);
        Integer customerCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE role = 'CUSTOMER'", Integer.class);
        Integer ordersWithUser = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM customer_orders WHERE user_id IS NOT NULL", Integer.class);

        assertThat(productCount).isEqualTo(10);
        assertThat(promotionCount).isEqualTo(5);
        assertThat(bundlePromotions).isEqualTo(4);
        assertThat(exclusivePromotions).isEqualTo(1);
        assertThat(auditCount).isEqualTo(6);
        assertThat(orderCount).isEqualTo(3);
        assertThat(orderItemCount).isEqualTo(6);
        assertThat(userCount).isEqualTo(3);
        assertThat(adminCount).isEqualTo(1);
        assertThat(customerCount).isEqualTo(2);
        assertThat(ordersWithUser).isEqualTo(3);
    }

    @Test
    void liquibaseCreatesPhase7IndexesAndProductVersionColumn() {
        List<String> indexNames = jdbcTemplate.queryForList(
                "SELECT LOWER(INDEX_NAME) FROM INFORMATION_SCHEMA.INDEXES",
                String.class);

        assertThat(indexNames).contains(
                "idx_order_items_order_id",
                "idx_order_items_product_id",
                "idx_customer_orders_created_at",
                "idx_audit_events_created_at_id",
                "idx_audit_events_order_number_created_at_id",
                "idx_audit_events_event_type_created_at_id",
                "idx_promotions_active_priority",
                "idx_products_category_price",
                "idx_customer_orders_user_created_at"
        );

        Integer versionedProducts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM products WHERE version = 0",
                Integer.class);
        assertThat(versionedProducts).isEqualTo(10);
    }
}
