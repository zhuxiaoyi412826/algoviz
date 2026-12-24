package com.algoviz.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 用户金币与消费统计查询
 * 消费口径：已支付订单实付金额（扣除退款），即 pay_amount - refund_amount
 */
@Mapper
public interface UserConsumptionMapper {

    /** 有效支付订单状态 */
    String PAID_STATUS = "'FULFILLED', 'REFUNDED', 'PAID', 'COMPLETED'";

    /** 有消费的用户列表（按累计实付倒序） */
    @Select("SELECT u.id AS userId, u.username, u.nickname, u.coins AS coins, " +
            "COALESCE(SUM(GREATEST(o.pay_amount - o.refund_amount, 0)), 0) AS payTotal, " +
            "COUNT(o.id) AS orderCount, MAX(o.paid_at) AS lastPaidAt " +
            "FROM commerce_order o JOIN user u ON u.id = o.user_id " +
            "WHERE o.status IN (" + PAID_STATUS + ") " +
            "GROUP BY u.id, u.username, u.nickname, u.coins " +
            "ORDER BY payTotal DESC, u.id ASC LIMIT #{offset}, #{limit}")
    List<Map<String, Object>> listConsumers(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(DISTINCT o.user_id) FROM commerce_order o WHERE o.status IN (" + PAID_STATUS + ")")
    int countConsumers();

    /** 按关键词（用户ID/用户名/昵称）查询用户消费情况 */
    @Select("SELECT u.id AS userId, u.username, u.nickname, u.coins AS coins, " +
            "COALESCE(SUM(GREATEST(o.pay_amount - o.refund_amount, 0)), 0) AS payTotal, " +
            "COUNT(o.id) AS orderCount, MAX(o.paid_at) AS lastPaidAt " +
            "FROM user u LEFT JOIN commerce_order o ON o.user_id = u.id AND o.status IN (" + PAID_STATUS + ") " +
            "WHERE (CAST(u.id AS CHAR) = #{keyword} OR u.username LIKE CONCAT('%', #{keyword}, '%') " +
            "OR u.nickname LIKE CONCAT('%', #{keyword}, '%')) " +
            "GROUP BY u.id, u.username, u.nickname, u.coins " +
            "ORDER BY payTotal DESC, u.id ASC LIMIT #{offset}, #{limit}")
    List<Map<String, Object>> listConsumersByKeyword(@Param("keyword") String keyword,
                                                     @Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM user u WHERE (CAST(u.id AS CHAR) = #{keyword} " +
            "OR u.username LIKE CONCAT('%', #{keyword}, '%') OR u.nickname LIKE CONCAT('%', #{keyword}, '%'))")
    int countConsumersByKeyword(@Param("keyword") String keyword);

    /** 汇总：有消费用户数、累计实付、已支付订单数 */
    @Select("SELECT COUNT(DISTINCT o.user_id) AS consumerCount, " +
            "COALESCE(SUM(GREATEST(o.pay_amount - o.refund_amount, 0)), 0) AS totalPaid, " +
            "COUNT(o.id) AS orderCount FROM commerce_order o WHERE o.status IN (" + PAID_STATUS + ")")
    Map<String, Object> selectPaySummary();

    /** 金币流水累计值 */
    @Select("SELECT COALESCE(SUM(delta), 0) AS coinFlow FROM coin_transaction")
    Long selectCoinFlow();

    /** 单个用户的订单明细 */
    @Select("SELECT order_id AS orderId, item_type AS itemType, item_name AS itemName, " +
            "pay_amount AS payAmount, refund_amount AS refundAmount, coin_amount AS coinAmount, " +
            "status, payment_method AS paymentMethod, paid_at AS paidAt, created_at AS createdAt " +
            "FROM commerce_order WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC LIMIT 200")
    List<Map<String, Object>> listOrders(@Param("userId") long userId);

    /** 单个用户的金币流水 */
    @Select("SELECT id, biz_type AS bizType, delta, remark, created_at AS createdAt " +
            "FROM coin_transaction WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC LIMIT 200")
    List<Map<String, Object>> listCoinTransactions(@Param("userId") long userId);

    /** 单个用户基础信息与消费汇总 */
    @Select("SELECT u.id AS userId, u.username, u.nickname, u.coins AS coins, u.created_at AS createdAt, " +
            "(SELECT COALESCE(SUM(GREATEST(o.pay_amount - o.refund_amount, 0)), 0) FROM commerce_order o " +
            " WHERE o.user_id = u.id AND o.status IN (" + PAID_STATUS + ")) AS payTotal, " +
            "(SELECT COUNT(*) FROM commerce_order o WHERE o.user_id = u.id AND o.status IN (" + PAID_STATUS + ")) AS orderCount " +
            "FROM user u WHERE u.id = #{userId}")
    Map<String, Object> selectUserSummary(@Param("userId") long userId);
}
