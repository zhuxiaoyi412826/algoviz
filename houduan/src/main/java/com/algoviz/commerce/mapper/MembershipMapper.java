package com.algoviz.commerce.mapper;

import com.algoviz.commerce.entity.MembershipPlan;
import com.algoviz.commerce.entity.MembershipRecord;
import org.apache.ibatis.annotations.*;
import java.util.List;
import java.util.Map;

@Mapper
public interface MembershipMapper {
    @Select("SELECT * FROM membership_plan WHERE status='ACTIVE' ORDER BY duration_days")
    List<MembershipPlan> findActivePlans();

    @Select("SELECT * FROM membership_plan ORDER BY duration_days")
    List<MembershipPlan> findAllPlans();

    @Select("SELECT * FROM membership_plan WHERE id=#{id}")
    MembershipPlan findPlanById(@Param("id") Long id);

    @Select("SELECT * FROM membership_plan WHERE code=#{code}")
    MembershipPlan findPlanByCode(@Param("code") String code);

    @Insert("INSERT INTO membership_plan(code,name,duration_days,price_cash,price_coin,description,status) VALUES(#{code},#{name},#{durationDays},#{priceCash},#{priceCoin},#{description},#{status})")
    @Options(useGeneratedKeys=true,keyProperty="id")
    int insertPlan(MembershipPlan plan);

    @Update("UPDATE membership_plan SET name=#{name},duration_days=#{durationDays},price_cash=#{priceCash},price_coin=#{priceCoin},description=#{description},status=#{status} WHERE id=#{id}")
    int updatePlan(MembershipPlan plan);

    @Select("SELECT * FROM membership_record WHERE user_id=#{userId} AND status='ACTIVE' AND ends_at>NOW() ORDER BY ends_at DESC LIMIT 1")
    MembershipRecord findActive(@Param("userId") Long userId);

    @Select("SELECT MAX(ends_at) FROM membership_record WHERE user_id=#{userId} AND status='ACTIVE' AND ends_at>NOW()")
    java.time.LocalDateTime findLatestEnd(@Param("userId") Long userId);

    @Insert("INSERT INTO membership_record(user_id,plan_id,starts_at,ends_at,status,source_type,source_id) VALUES(#{userId},#{planId},#{startsAt},#{endsAt},'ACTIVE',#{sourceType},#{sourceId})")
    @Options(useGeneratedKeys=true,keyProperty="id")
    int insertRecord(MembershipRecord record);

    @Update("UPDATE membership_record SET status='REVOKED',revoked_at=NOW() WHERE source_type=#{sourceType} AND source_id=#{sourceId} AND status='ACTIVE'")
    int revokeBySource(@Param("sourceType") String sourceType,@Param("sourceId") String sourceId);

    @Update("UPDATE membership_record SET status='EXPIRED' WHERE status='ACTIVE' AND ends_at<=NOW()")
    int expireRecords();

    @Select("SELECT r.*,p.name AS planName,p.code AS planCode FROM membership_record r JOIN membership_plan p ON p.id=r.plan_id WHERE r.user_id=#{userId} ORDER BY r.created_at DESC")
    List<Map<String,Object>> findUserRecords(@Param("userId") Long userId);
}
