package com.algoviz.commerce.mapper;

import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface MarketingMapper {
    @Select("SELECT * FROM coupon WHERE status='ACTIVE' AND starts_at<=NOW() AND ends_at>NOW() ORDER BY id DESC")
    List<Map<String,Object>> findAvailableCoupons();

    @Select("SELECT * FROM coupon ORDER BY id DESC")
    List<Map<String,Object>> findAllCoupons();

    @Select("SELECT * FROM coupon WHERE id=#{id}")
    Map<String,Object> findCouponById(@Param("id") Long id);

    @Select("SELECT * FROM coupon WHERE id=#{id} FOR UPDATE")
    Map<String,Object> findCouponByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM coupon WHERE code=#{code}")
    Map<String,Object> findCouponByCode(@Param("code") String code);

    @Select("SELECT COUNT(*) FROM user_coupon WHERE coupon_id=#{couponId} AND user_id=#{userId}")
    int countUserClaims(@Param("couponId") Long couponId,@Param("userId") Long userId);

    @Update("UPDATE coupon SET claimed_count=claimed_count+1 WHERE id=#{couponId} AND status='ACTIVE' AND starts_at<=NOW() AND ends_at>NOW() AND (total_count=0 OR claimed_count<total_count)")
    int increaseClaim(@Param("couponId") Long couponId);

    @Insert("INSERT INTO user_coupon(coupon_id,user_id,status) VALUES(#{couponId},#{userId},'AVAILABLE')")
    int insertUserCoupon(@Param("couponId") Long couponId,@Param("userId") Long userId);

    @Select("SELECT uc.*,c.code,c.name,c.coupon_type AS couponType,c.discount_amount AS discountAmount,c.discount_percent AS discountPercent,c.min_amount AS minAmount,c.starts_at AS startsAt,c.ends_at AS endsAt,c.status AS couponStatus " +
            "FROM user_coupon uc JOIN coupon c ON c.id=uc.coupon_id WHERE uc.user_id=#{userId} ORDER BY uc.claimed_at DESC")
    List<Map<String,Object>> findUserCoupons(@Param("userId") Long userId);

    @Select("SELECT uc.*,c.code,c.name,c.coupon_type AS couponType,c.discount_amount AS discountAmount,c.discount_percent AS discountPercent,c.min_amount AS minAmount,c.starts_at AS startsAt,c.ends_at AS endsAt,c.status AS couponStatus " +
            "FROM user_coupon uc JOIN coupon c ON c.id=uc.coupon_id WHERE uc.id=#{id} FOR UPDATE")
    Map<String,Object> findUserCouponForUpdate(@Param("id") Long id);

    @Update("UPDATE user_coupon SET status='LOCKED',locked_order_id=#{orderId} WHERE id=#{id} AND user_id=#{userId} AND status='AVAILABLE'")
    int lockCoupon(@Param("id") Long id,@Param("userId") Long userId,@Param("orderId") String orderId);

    @Update("UPDATE user_coupon SET status='USED',used_at=NOW() WHERE id=#{id} AND locked_order_id=#{orderId} AND status='LOCKED'")
    int useCoupon(@Param("id") Long id,@Param("orderId") String orderId);

    @Update("UPDATE user_coupon SET status='AVAILABLE',locked_order_id=NULL WHERE locked_order_id=#{orderId} AND status='LOCKED'")
    int releaseCoupon(@Param("orderId") String orderId);

    @Insert("INSERT INTO coupon(code,name,coupon_type,discount_amount,discount_percent,min_amount,total_count,per_user_limit,starts_at,ends_at,status) " +
            "VALUES(#{code},#{name},#{couponType},#{discountAmount},#{discountPercent},#{minAmount},#{totalCount},#{perUserLimit},#{startsAt},#{endsAt},#{status})")
    int insertCoupon(Map<String,Object> coupon);

    @Update("UPDATE coupon SET name=#{name},coupon_type=#{couponType},discount_amount=#{discountAmount},discount_percent=#{discountPercent},min_amount=#{minAmount},total_count=#{totalCount},per_user_limit=#{perUserLimit},starts_at=#{startsAt},ends_at=#{endsAt},status=#{status} WHERE id=#{id}")
    int updateCoupon(Map<String,Object> coupon);

    @Select("SELECT * FROM promotion WHERE status='ACTIVE' AND starts_at<=NOW() AND ends_at>NOW() AND (item_type='ALL' OR (item_type=#{itemType} AND (item_id='ALL' OR item_id=#{itemId}))) ORDER BY priority DESC,id DESC")
    List<Map<String,Object>> findActivePromotions(@Param("itemType") String itemType,@Param("itemId") String itemId);

    @Select("SELECT * FROM promotion ORDER BY id DESC")
    List<Map<String,Object>> findAllPromotions();

    @Select("SELECT * FROM promotion WHERE id=#{id}")
    Map<String,Object> findPromotionById(@Param("id") Long id);

    @Insert("INSERT INTO promotion(name,promotion_type,item_type,item_id,discount_amount,discount_percent,group_price,group_size,group_hours,priority,starts_at,ends_at,status) " +
            "VALUES(#{name},#{promotionType},#{itemType},#{itemId},#{discountAmount},#{discountPercent},#{groupPrice},#{groupSize},#{groupHours},#{priority},#{startsAt},#{endsAt},#{status})")
    int insertPromotion(Map<String,Object> promotion);

    @Update("UPDATE promotion SET name=#{name},promotion_type=#{promotionType},item_type=#{itemType},item_id=#{itemId},discount_amount=#{discountAmount},discount_percent=#{discountPercent},group_price=#{groupPrice},group_size=#{groupSize},group_hours=#{groupHours},priority=#{priority},starts_at=#{startsAt},ends_at=#{endsAt},status=#{status} WHERE id=#{id}")
    int updatePromotion(Map<String,Object> promotion);

    @Insert("INSERT INTO commerce_group(group_no,promotion_id,item_type,item_id,required_size,status,expires_at) VALUES(#{groupNo},#{promotionId},#{itemType},#{itemId},#{requiredSize},'OPEN',#{expiresAt})")
    int insertGroup(@Param("groupNo") String groupNo,@Param("promotionId") Long promotionId,@Param("itemType") String itemType,@Param("itemId") String itemId,@Param("requiredSize") int requiredSize,@Param("expiresAt") LocalDateTime expiresAt);

    @Select("SELECT * FROM commerce_group WHERE id=#{id}")
    Map<String,Object> findGroupById(@Param("id") Long id);

    @Select("SELECT * FROM commerce_group WHERE group_no=#{groupNo}")
    Map<String,Object> findGroupByNo(@Param("groupNo") String groupNo);

    @Select("SELECT * FROM commerce_group WHERE id=#{id} FOR UPDATE")
    Map<String,Object> findGroupByIdForUpdate(@Param("id") Long id);

    @Select("SELECT g.*,COUNT(m.id) AS memberCount,COUNT(CASE WHEN m.status IN ('PAID','FULFILLED') THEN 1 END) AS paidCount " +
            "FROM commerce_group g LEFT JOIN commerce_group_member m ON m.group_id=g.id WHERE g.id=#{id} GROUP BY g.id")
    Map<String,Object> findGroupDetail(@Param("id") Long id);

    @Select("SELECT g.*,COUNT(m.id) AS memberCount,COUNT(CASE WHEN m.status IN ('PAID','FULFILLED') THEN 1 END) AS paidCount " +
            "FROM commerce_group g LEFT JOIN commerce_group_member m ON m.group_id=g.id GROUP BY g.id ORDER BY g.created_at DESC,g.id DESC")
    List<Map<String,Object>> findAllGroups();

    @Select("SELECT * FROM commerce_group_member WHERE group_id=#{groupId} ORDER BY id")
    List<Map<String,Object>> findGroupMembers(@Param("groupId") Long groupId);

    @Insert("INSERT INTO commerce_group_member(group_id,user_id,order_id,status) VALUES(#{groupId},#{userId},#{orderId},'PENDING')")
    int insertGroupMember(@Param("groupId") Long groupId,@Param("userId") Long userId,@Param("orderId") String orderId);

    @Update("UPDATE commerce_group_member SET status='PAID',paid_at=NOW() WHERE order_id=#{orderId} AND status='PENDING'")
    int markMemberPaid(@Param("orderId") String orderId);

    @Update("UPDATE commerce_group_member SET status='FULFILLED' WHERE group_id=#{groupId} AND status='PAID'")
    int markGroupMembersFulfilled(@Param("groupId") Long groupId);

    @Update("UPDATE commerce_group SET status='FULFILLED',finished_at=NOW() WHERE id=#{groupId} AND status='OPEN'")
    int markGroupFulfilled(@Param("groupId") Long groupId);

    @Select("SELECT * FROM commerce_group WHERE status IN ('OPEN','EXPIRED') AND expires_at<=NOW()")
    List<Map<String,Object>> findExpiredGroups();

    @Update("UPDATE commerce_group SET status='EXPIRED',finished_at=NOW() WHERE id=#{groupId} AND status='OPEN'")
    int markGroupExpired(@Param("groupId") Long groupId);

    @Update("UPDATE commerce_group_member SET status='REFUNDED' WHERE order_id=#{orderId}")
    int markMemberRefunded(@Param("orderId") String orderId);

    @Update("UPDATE commerce_group_member SET status='CLOSED' WHERE order_id=#{orderId} AND status='PENDING'")
    int markMemberClosed(@Param("orderId") String orderId);

    @Update("UPDATE commerce_group SET status='REFUNDED',finished_at=NOW() WHERE id=#{groupId} AND status IN ('OPEN','EXPIRED')")
    int markGroupRefunded(@Param("groupId") Long groupId);
}
