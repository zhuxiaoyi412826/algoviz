package com.algoviz.commerce.mapper;

import com.algoviz.commerce.entity.CommerceOrder;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface CommerceOrderMapper {
    @Insert("INSERT INTO commerce_order(order_id,user_id,item_type,item_id,item_name,original_amount,promotion_amount,coupon_amount,pay_amount,coin_amount,promotion_id,user_coupon_id,group_id,payment_method,status,expires_at) " +
            "VALUES(#{orderId},#{userId},#{itemType},#{itemId},#{itemName},#{originalAmount},#{promotionAmount},#{couponAmount},#{payAmount},#{coinAmount},#{promotionId},#{userCouponId},#{groupId},#{paymentMethod},#{status},#{expiresAt})")
    int insert(CommerceOrder order);

    @Select("SELECT * FROM commerce_order WHERE order_id=#{orderId}")
    CommerceOrder findByOrderId(@Param("orderId") String orderId);

    @Select("SELECT * FROM commerce_order WHERE order_id=#{orderId} FOR UPDATE")
    CommerceOrder findByOrderIdForUpdate(@Param("orderId") String orderId);

    @Select("SELECT * FROM commerce_order WHERE user_id=#{userId} ORDER BY created_at DESC")
    List<CommerceOrder> findByUserId(@Param("userId") Long userId);

    @Select("SELECT * FROM commerce_order ORDER BY created_at DESC LIMIT #{limit} OFFSET #{offset}")
    List<CommerceOrder> findAll(@Param("offset") int offset, @Param("limit") int limit);

    @Update("UPDATE commerce_order SET status=IF(group_id IS NULL,'PAID','GROUPING'),paid_at=NOW() WHERE order_id=#{orderId} AND status='PENDING'")
    int markPaid(@Param("orderId") String orderId);

    @Update("UPDATE commerce_order SET status='FULFILLED' WHERE order_id=#{orderId} AND status IN ('PAID','GROUPING')")
    int markFulfilled(@Param("orderId") String orderId);

    @Update("UPDATE commerce_order SET status='REFUNDED',refund_amount=pay_amount,refunded_at=NOW() WHERE order_id=#{orderId} AND status IN ('PAID','GROUPING','FULFILLED')")
    int markRefunded(@Param("orderId") String orderId);

    @Update("UPDATE commerce_order SET status='CLOSED' WHERE order_id=#{orderId} AND status='PENDING'")
    int close(@Param("orderId") String orderId);

    @Select("SELECT * FROM commerce_order WHERE group_id=#{groupId} ORDER BY id")
    List<CommerceOrder> findByGroup(@Param("groupId") Long groupId);

    @Select("SELECT * FROM commerce_order WHERE group_id=#{groupId} ORDER BY id FOR UPDATE")
    List<CommerceOrder> findByGroupForUpdate(@Param("groupId") Long groupId);

    @Select("SELECT * FROM commerce_order WHERE status='PENDING' AND expires_at<NOW()")
    List<CommerceOrder> findExpiredPending();

    @Select("SELECT * FROM commerce_order WHERE paid_at>=#{start} AND paid_at<#{end} ORDER BY paid_at")
    List<CommerceOrder> findPaidBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COALESCE(SUM(pay_amount),0) AS gross,COALESCE(SUM(refund_amount),0) AS refund,COALESCE(SUM(pay_amount-refund_amount),0) AS net,COUNT(*) AS orderCount " +
            "FROM commerce_order WHERE paid_at>=#{start} AND paid_at<#{end}")
    Map<String,Object> summarize(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT o.order_id AS orderId,o.status AS legacyStatus,c.status AS commerceStatus,o.amount AS legacyAmount,c.pay_amount AS commerceAmount,c.refund_amount AS refundAmount " +
            "FROM commerce_order c JOIN orders o ON o.order_id=c.order_id COLLATE utf8mb4_unicode_ci WHERE o.create_time>=#{start} AND o.create_time<#{end} " +
            "AND ((o.status='SUCCESS' AND c.status NOT IN ('PAID','GROUPING','FULFILLED','REFUNDED')) OR o.amount<>c.pay_amount " +
            "OR (c.status='REFUNDED' AND o.refund_status<>'REFUNDED'))")
    List<Map<String,Object>> findDifferences(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}
