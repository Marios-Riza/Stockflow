package com.stockflow.service;

import com.stockflow.exception.InvalidSearchException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.time.Instant;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private final NamedParameterJdbcTemplate jdbc;
    public ReportService(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record Report(LocalDate from, LocalDate to, Map<String,Object> totals,
                         List<Map<String,Object>> daily, List<Map<String,Object>> bestSellers,
                         List<Map<String,Object>> orderStatuses) {}

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Report report(LocalDate from, LocalDate to) {
        if (from.isAfter(to) || ChronoUnit.DAYS.between(from, to) > 365 ||
                from.getYear() < 2000 || to.getYear() > 9998)
            throw new InvalidSearchException("Choose a valid date range of at most 366 days");
        // Inclusive date selection, represented as a half-open UTC timestamp range.
        var params = Map.of("start", Timestamp.from(from.atStartOfDay().toInstant(ZoneOffset.UTC)),
                "end", Timestamp.from(to.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC)));
        var totals = jdbc.queryForMap("""
                SELECT
                  (SELECT COALESCE(SUM(total),0) FROM sales_orders WHERE status='DELIVERED'
                     AND updated_at >= :start AND updated_at < :end) AS delivered_sales,
                  (SELECT COALESCE(SUM(total),0) FROM purchase_orders WHERE status='RECEIVED'
                     AND received_at >= :start AND received_at < :end) AS received_purchases,
                  (SELECT COUNT(*) FROM sales_orders WHERE status='DELIVERED'
                     AND updated_at >= :start AND updated_at < :end) AS delivered_orders,
                  (SELECT COUNT(*) FROM sales_orders WHERE created_at >= :start AND created_at < :end) AS created_orders,
                  (SELECT COALESCE(SUM(quantity::numeric * price),0) FROM products WHERE NOT archived) AS active_stock_value,
                  (SELECT COALESCE(SUM(quantity::numeric * price),0) FROM products WHERE archived) AS archived_stock_value,
                  (SELECT COALESCE(SUM(quantity::bigint),0) FROM products WHERE NOT archived) AS active_units
                """, params);
        var daily = jdbc.queryForList("""
                SELECT day::text AS day, SUM(sales) AS sales, SUM(purchases) AS purchases
                FROM (
                  SELECT (updated_at AT TIME ZONE 'UTC')::date AS day, SUM(total) AS sales, 0::numeric AS purchases
                  FROM sales_orders WHERE status='DELIVERED' AND updated_at >= :start AND updated_at < :end GROUP BY 1
                  UNION ALL
                  SELECT (received_at AT TIME ZONE 'UTC')::date AS day, 0::numeric AS sales, SUM(total) AS purchases
                  FROM purchase_orders WHERE status='RECEIVED' AND received_at >= :start AND received_at < :end GROUP BY 1
                ) d GROUP BY day ORDER BY day
                """, params);
        var best = jdbc.queryForList("""
                SELECT i.product_id, p.name, p.sku, SUM(i.quantity::bigint) AS units,
                       SUM(i.quantity::numeric * i.unit_price) AS sales
                FROM sales_order_items i JOIN sales_orders o ON o.id=i.order_id
                JOIN products p ON p.id=i.product_id
                WHERE o.status='DELIVERED' AND o.updated_at >= :start AND o.updated_at < :end
                GROUP BY i.product_id,p.name,p.sku ORDER BY units DESC, i.product_id ASC LIMIT 10
                """, params);
        var statuses = jdbc.queryForList("""
                SELECT status, COUNT(*) AS count FROM sales_orders
                WHERE created_at >= :start AND created_at < :end GROUP BY status ORDER BY status
                """, params);
        return new Report(from,to,totals,daily,best,statuses);
    }
}
