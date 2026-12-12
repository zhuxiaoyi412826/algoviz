package com.algoviz.commerce.mapper;

import org.apache.ibatis.annotations.*;
import java.util.List;
import java.util.Map;

@Mapper
public interface EntitlementMapper {
    @Select("SELECT COUNT(*) FROM user_entitlement WHERE user_id=#{userId} AND target_type=#{targetType} AND target_id=#{targetId} AND status='ACTIVE'")
    int countActive(@Param("userId") Long userId,@Param("targetType") String targetType,@Param("targetId") Long targetId);

    @Insert("INSERT INTO user_entitlement(user_id,target_type,target_id,source_type,source_id,status) VALUES(#{userId},#{targetType},#{targetId},#{sourceType},#{sourceId},'ACTIVE') " +
            "ON DUPLICATE KEY UPDATE status='ACTIVE',source_type=VALUES(source_type),source_id=VALUES(source_id),unlocked_at=NOW(),revoked_at=NULL")
    int grant(@Param("userId") Long userId,@Param("targetType") String targetType,@Param("targetId") Long targetId,@Param("sourceType") String sourceType,@Param("sourceId") String sourceId);

    @Update("UPDATE user_entitlement SET status='REVOKED',revoked_at=NOW() WHERE source_type=#{sourceType} AND source_id=#{sourceId} AND status='ACTIVE'")
    int revokeBySource(@Param("sourceType") String sourceType,@Param("sourceId") String sourceId);

    @Select("SELECT e.*,CASE e.target_type WHEN 'PROBLEM' THEN p.title ELSE l.title END AS targetName " +
            "FROM user_entitlement e LEFT JOIN oj_problem p ON e.target_type='PROBLEM' AND p.id=e.target_id " +
            "LEFT JOIN learning_path l ON e.target_type='PATH' AND l.id=e.target_id WHERE e.user_id=#{userId} ORDER BY e.unlocked_at DESC")
    List<Map<String,Object>> findByUser(@Param("userId") Long userId);

    @Insert("INSERT INTO payment_fulfillment(order_id,user_id,fulfillment_type,status,detail) VALUES(#{orderId},#{userId},#{type},'SUCCESS',#{detail})")
    int insertFulfillment(@Param("orderId") String orderId,@Param("userId") Long userId,@Param("type") String type,@Param("detail") String detail);

    @Select("SELECT COUNT(*) FROM payment_fulfillment WHERE order_id=#{orderId}")
    int countFulfillment(@Param("orderId") String orderId);
}
