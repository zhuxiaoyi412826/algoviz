package com.algoviz.controller;

import com.algoviz.entity.Order;
import com.algoviz.mapper.OrderMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "订单管理", description = "订单管理相关接口")
public class OrderManagementController {

    private static final Logger logger = LoggerFactory.getLogger(OrderManagementController.class);

    @Autowired
    private OrderMapper orderMapper;

    @GetMapping
    @Operation(summary = "获取订单列表", description = "获取所有订单（含用户信息）")
    public Map<String, Object> getAllOrders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String refundStatus,
            @RequestParam(required = false) String itemType,
            @RequestParam(defaultValue = "create") String timeType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {

        Map<String, Object> result = new HashMap<>();
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 200);
        LocalDateTime startTime = parseDate(startDate, false);
        LocalDateTime endTime = parseDate(endDate, true);
        if (startDate != null && !startDate.isBlank() && startTime == null
                || endDate != null && !endDate.isBlank() && endTime == null) {
            result.put("success", false);
            result.put("message", "日期格式不正确");
            return result;
        }
        if (startTime != null && endTime != null && !startTime.isBefore(endTime)) {
            result.put("success", false);
            result.put("message", "开始日期不能晚于结束日期");
            return result;
        }

        String normalizedItemType = normalizeItemType(itemType);
        String normalizedTimeType = normalizeTimeType(timeType);
        List<Order> orders = orderMapper.searchOrders(keyword, status, refundStatus, normalizedItemType,
                normalizedTimeType, startTime, endTime, (safePage - 1) * safePageSize, safePageSize);
        long count = orderMapper.countOrders(keyword, status, refundStatus, normalizedItemType,
                normalizedTimeType, startTime, endTime);

        result.put("success", true);
        result.put("orders", orders);
        result.put("count", count);
        return result;
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "获取订单详情", description = "根据订单ID获取订单详情")
    public Map<String, Object> getOrderById(@PathVariable String orderId) {
        logger.info("获取订单详情：{}", orderId);
        
        Map<String, Object> result = new HashMap<>();
        Order order = orderMapper.getOrderById(orderId);
        
        if (order != null) {
            result.put("success", true);
            result.put("order", order);
        } else {
            result.put("success", false);
            result.put("message", "订单不存在");
        }
        
        return result;
    }

    @PutMapping("/{orderId}/refund/apply")
    @Operation(summary = "申请退款", description = "用户申请退款")
    public Map<String, Object> applyRefund(@PathVariable String orderId, @RequestBody Map<String, String> body) {
        logger.info("用户申请退款：{}", orderId);
        
        Map<String, Object> result = new HashMap<>();
        String reason = body.get("reason");
        
        try {
            Order order = orderMapper.getOrderById(orderId);
            if (order == null) {
                result.put("success", false);
                result.put("message", "订单不存在");
                return result;
            }
            
            if (!"SUCCESS".equals(order.getStatus())) {
                result.put("success", false);
                result.put("message", "只有已支付的订单才能申请退款");
                return result;
            }
            
            if ("APPLIED".equals(order.getRefundStatus())) {
                result.put("success", false);
                result.put("message", "该订单已申请退款，请勿重复申请");
                return result;
            }
            
            orderMapper.updateRefundStatus(orderId, "APPLIED", reason);
            result.put("success", true);
            result.put("message", "退款申请已提交，等待审核");
            
        } catch (Exception e) {
            logger.error("申请退款失败", e);
            result.put("success", false);
            result.put("message", "申请退款失败：" + e.getMessage());
        }
        
        return result;
    }

    @PutMapping("/{orderId}/refund/approve")
    @Operation(summary = "审批退款", description = "管理员审批退款申请")
    public Map<String, Object> approveRefund(@PathVariable String orderId) {
        logger.info("审批退款：{}", orderId);
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            Order order = orderMapper.getOrderById(orderId);
            if (order == null) {
                result.put("success", false);
                result.put("message", "订单不存在");
                return result;
            }
            
            if (!"APPLIED".equals(order.getRefundStatus())) {
                result.put("success", false);
                result.put("message", "该订单没有待审核的退款申请");
                return result;
            }
            
            // 调用微信退款API（模拟）
            // 实际项目中需要调用微信退款接口
            boolean refundSuccess = simulateWechatRefund(order);
            
            if (refundSuccess) {
                orderMapper.completeRefund(orderId);
                result.put("success", true);
                result.put("message", "退款成功");
            } else {
                orderMapper.updateRefundStatus(orderId, "FAILED", "退款失败");
                result.put("success", false);
                result.put("message", "退款失败，请重试");
            }
            
        } catch (Exception e) {
            logger.error("审批退款失败", e);
            result.put("success", false);
            result.put("message", "审批退款失败：" + e.getMessage());
        }
        
        return result;
    }

    @PutMapping("/{orderId}/refund/reject")
    @Operation(summary = "拒绝退款", description = "管理员拒绝退款申请")
    public Map<String, Object> rejectRefund(@PathVariable String orderId, @RequestBody Map<String, String> body) {
        logger.info("拒绝退款：{}", orderId);
        
        Map<String, Object> result = new HashMap<>();
        String reason = body.get("reason");
        
        try {
            Order order = orderMapper.getOrderById(orderId);
            if (order == null) {
                result.put("success", false);
                result.put("message", "订单不存在");
                return result;
            }
            
            if (!"APPLIED".equals(order.getRefundStatus())) {
                result.put("success", false);
                result.put("message", "该订单没有待审核的退款申请");
                return result;
            }
            
            orderMapper.updateRefundStatus(orderId, "REJECTED", reason);
            result.put("success", true);
            result.put("message", "已拒绝退款申请");
            
        } catch (Exception e) {
            logger.error("拒绝退款失败", e);
            result.put("success", false);
            result.put("message", "拒绝退款失败：" + e.getMessage());
        }
        
        return result;
    }

    @GetMapping("/revenue")
    @Operation(summary = "收入统计", description = "按支付与退款时间统计实收、退款、净收入及商品分类，包含模拟支付；不传日期时统计全部时间")
    public Map<String, Object> getRevenue(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String itemType,
            @RequestParam(defaultValue = "day") String groupBy) {
        Map<String, Object> result = new HashMap<>();
        LocalDateTime startTime = parseDate(startDate, false);
        LocalDateTime endTime = parseDate(endDate, true);
        boolean invalidDate = startDate != null && !startDate.isBlank() && startTime == null
                || endDate != null && !endDate.isBlank() && endTime == null;
        if (invalidDate) {
            result.put("success", false);
            result.put("message", "日期格式不正确");
            return result;
        }
        if (startTime != null && endTime != null && !startTime.isBefore(endTime)) {
            result.put("success", false);
            result.put("message", "开始日期不能晚于结束日期");
            return result;
        }
        if (!"day".equalsIgnoreCase(groupBy) && !"month".equalsIgnoreCase(groupBy)) {
            result.put("success", false);
            result.put("message", "趋势粒度仅支持 day 或 month");
            return result;
        }

        String normalizedItemType = normalizeItemType(itemType);
        String normalizedGroupBy = groupBy.toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now();
        // 未指定日期范围时，按全部时间统计，边界取实际支付/退款时间
        if (startTime == null || endTime == null) {
            Map<String, Object> bounds = orderMapper.getRevenueBounds(normalizedItemType);
            LocalDateTime minTime = toLocalDateTime(bounds == null ? null : bounds.get("minTime"));
            LocalDateTime maxTime = toLocalDateTime(bounds == null ? null : bounds.get("maxTime"));
            if (minTime == null || maxTime == null) {
                startTime = today.atStartOfDay();
                endTime = today.plusDays(1).atStartOfDay();
            } else {
                startTime = minTime.toLocalDate().atStartOfDay();
                endTime = maxTime.toLocalDate().plusDays(1).atStartOfDay();
            }
        }
        result.put("success", true);
        result.put("includesMockPayments", true);
        result.put("startDate", startTime.toLocalDate().toString());
        result.put("endDate", endTime.minusDays(1).toLocalDate().toString());
        result.put("today", buildRevenueSummary(today.atStartOfDay(), today.plusDays(1).atStartOfDay(), null));
        result.put("summary", buildRevenueSummary(startTime, endTime, normalizedItemType));
        result.put("trend", orderMapper.getRevenueTrend(startTime, endTime, normalizedItemType, normalizedGroupBy));
        result.put("categories", orderMapper.getRevenueCategories(startTime, endTime, normalizedItemType));
        return result;
    }

    private Map<String, Object> buildRevenueSummary(LocalDateTime startTime, LocalDateTime endTime, String itemType) {
        Map<String, Object> source = orderMapper.summarizeRevenue(startTime, endTime, itemType);
        Map<String, Object> summary = new HashMap<>();
        long gross = toLong(source.get("gross"));
        long refund = toLong(source.get("refund"));
        summary.put("gross", gross);
        summary.put("refund", refund);
        summary.put("net", gross - refund);
        summary.put("orderCount", toLong(source.get("orderCount")));
        summary.put("paidUsers", toLong(source.get("paidUsers")));
        return summary;
    }

    private LocalDateTime parseDate(String value, boolean endOfDayExclusive) {
        if (value == null || value.isBlank()) return null;
        try {
            LocalDate date = LocalDate.parse(value);
            return endOfDayExclusive ? date.plusDays(1).atStartOfDay() : date.atStartOfDay();
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDateTime localDateTime) return localDateTime;
        if (value instanceof java.sql.Timestamp timestamp) return timestamp.toLocalDateTime();
        if (value instanceof java.util.Date date) {
            return LocalDateTime.ofInstant(date.toInstant(), java.time.ZoneId.systemDefault());
        }
        try {
            return LocalDateTime.parse(value.toString().replace(' ', 'T'));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private String normalizeItemType(String itemType) {
        return itemType == null || itemType.isBlank() ? null : itemType.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeTimeType(String timeType) {
        if ("pay".equalsIgnoreCase(timeType)) return "pay";
        if ("refund".equalsIgnoreCase(timeType)) return "refund";
        return "create";
    }

    private long toLong(Object value) {
        if (value instanceof Number number) return number.longValue();
        if (value == null) return 0L;
        return Long.parseLong(value.toString());
    }

    @GetMapping("/stats")
    @Operation(summary = "订单统计", description = "获取订单统计信息")
    public Map<String, Object> getOrderStats() {
        logger.info("获取订单统计");
        
        Map<String, Object> result = new HashMap<>();
        
        List<Order> allOrders = orderMapper.getAllOrders();
        long pendingCount = allOrders.stream().filter(o -> "PENDING".equals(o.getStatus())).count();
        long successCount = allOrders.stream().filter(o -> "SUCCESS".equals(o.getStatus())).count();
        long appliedRefundCount = allOrders.stream().filter(o -> "APPLIED".equals(o.getRefundStatus())).count();
        long refundedCount = allOrders.stream().filter(o -> "REFUNDED".equals(o.getRefundStatus())).count();
        
        int totalAmount = allOrders.stream().mapToInt(Order::getAmount).sum();
        int successAmount = allOrders.stream().filter(o -> "SUCCESS".equals(o.getStatus())).mapToInt(Order::getAmount).sum();
        
        result.put("success", true);
        result.put("totalCount", allOrders.size());
        result.put("pendingCount", pendingCount);
        result.put("successCount", successCount);
        result.put("appliedRefundCount", appliedRefundCount);
        result.put("refundedCount", refundedCount);
        result.put("totalAmount", totalAmount);
        result.put("successAmount", successAmount);
        
        return result;
    }

    /**
     * 模拟微信退款（实际项目中需要调用真实的微信退款API）
     */
    private boolean simulateWechatRefund(Order order) {
        // 模拟退款操作
        logger.info("模拟微信退款：订单号={}, 金额={}", order.getOrderId(), order.getAmount());
        return true; // 模拟成功
    }
}