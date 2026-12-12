package com.algoviz.commerce.mapper;

import org.apache.ibatis.annotations.*;
import java.util.List;
import java.util.Map;

@Mapper
public interface CoinAccountMapper {
    @Insert("INSERT IGNORE INTO coin_transaction(user_id,biz_type,source_id,delta,remark) VALUES(#{userId},#{bizType},#{sourceId},#{delta},#{remark})")
    int insertLedger(@Param("userId") Long userId,@Param("bizType") String bizType,@Param("sourceId") String sourceId,@Param("delta") int delta,@Param("remark") String remark);

    @Select("SELECT * FROM coin_transaction WHERE user_id=#{userId} ORDER BY created_at DESC,id DESC LIMIT #{limit} OFFSET #{offset}")
    List<Map<String,Object>> findLedger(@Param("userId") Long userId,@Param("offset") int offset,@Param("limit") int limit);

    @Select("SELECT COALESCE(SUM(CASE WHEN delta>0 THEN delta ELSE 0 END),0) AS earned,COALESCE(SUM(CASE WHEN delta<0 THEN -delta ELSE 0 END),0) AS spent FROM coin_transaction WHERE user_id=#{userId}")
    Map<String,Object> summarize(@Param("userId") Long userId);

    @Insert("INSERT INTO coin_transfer(request_id,sender_id,receiver_id,target_type,target_id,amount,status) VALUES(#{requestId},#{senderId},#{receiverId},#{targetType},#{targetId},#{amount},'SUCCESS')")
    int insertTransfer(@Param("requestId") String requestId,@Param("senderId") Long senderId,@Param("receiverId") Long receiverId,@Param("targetType") String targetType,@Param("targetId") Long targetId,@Param("amount") int amount);

    @Select("SELECT * FROM coin_transfer WHERE request_id=#{requestId}")
    Map<String,Object> findTransfer(@Param("requestId") String requestId);

    @Select("SELECT * FROM coin_transfer WHERE request_id=#{requestId} FOR UPDATE")
    Map<String,Object> findTransferForUpdate(@Param("requestId") String requestId);
}
