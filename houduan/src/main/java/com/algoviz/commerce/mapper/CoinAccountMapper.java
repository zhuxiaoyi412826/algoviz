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

    /** 后台：金币流水审计（按用户/业务类型/关键字/时间范围筛选） */
    @Select("<script>SELECT t.id,t.user_id AS userId,t.biz_type AS bizType,t.source_id AS sourceId,t.delta,t.remark," +
            "t.created_at AS createdAt,u.username " +
            "FROM coin_transaction t LEFT JOIN user u ON u.id=t.user_id " +
            "<where>" +
            "<if test='userId!=null'> AND t.user_id=#{userId}</if>" +
            "<if test='bizType!=null and bizType!=\"\"'> AND t.biz_type=#{bizType}</if>" +
            "<if test='keyword!=null and keyword!=\"\"'> AND (u.username LIKE CONCAT('%',#{keyword},'%')" +
            " OR t.remark LIKE CONCAT('%',#{keyword},'%') OR t.source_id LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "<if test='startDate!=null and startDate!=\"\"'> AND t.created_at &gt;= CONCAT(#{startDate},' 00:00:00')</if>" +
            "<if test='endDate!=null and endDate!=\"\"'> AND t.created_at &lt;= CONCAT(#{endDate},' 23:59:59')</if>" +
            "</where> ORDER BY t.created_at DESC,t.id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    List<Map<String,Object>> findAdminLedger(@Param("userId") Long userId,@Param("bizType") String bizType,
                                             @Param("keyword") String keyword,@Param("startDate") String startDate,
                                             @Param("endDate") String endDate,@Param("offset") int offset,@Param("limit") int limit);

    /** 后台：金币流水审计总数 */
    @Select("<script>SELECT COUNT(*) FROM coin_transaction t LEFT JOIN user u ON u.id=t.user_id " +
            "<where>" +
            "<if test='userId!=null'> AND t.user_id=#{userId}</if>" +
            "<if test='bizType!=null and bizType!=\"\"'> AND t.biz_type=#{bizType}</if>" +
            "<if test='keyword!=null and keyword!=\"\"'> AND (u.username LIKE CONCAT('%',#{keyword},'%')" +
            " OR t.remark LIKE CONCAT('%',#{keyword},'%') OR t.source_id LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "<if test='startDate!=null and startDate!=\"\"'> AND t.created_at &gt;= CONCAT(#{startDate},' 00:00:00')</if>" +
            "<if test='endDate!=null and endDate!=\"\"'> AND t.created_at &lt;= CONCAT(#{endDate},' 23:59:59')</if>" +
            "</where></script>")
    int countAdminLedger(@Param("userId") Long userId,@Param("bizType") String bizType,
                         @Param("keyword") String keyword,@Param("startDate") String startDate,
                         @Param("endDate") String endDate);

    /** 后台：当前流水筛选条件下的收入/支出汇总 */
    @Select("<script>SELECT COALESCE(SUM(CASE WHEN t.delta&gt;0 THEN t.delta ELSE 0 END),0) AS earned," +
            "COALESCE(SUM(CASE WHEN t.delta&lt;0 THEN -t.delta ELSE 0 END),0) AS spent " +
            "FROM coin_transaction t LEFT JOIN user u ON u.id=t.user_id " +
            "<where>" +
            "<if test='userId!=null'> AND t.user_id=#{userId}</if>" +
            "<if test='bizType!=null and bizType!=\"\"'> AND t.biz_type=#{bizType}</if>" +
            "<if test='keyword!=null and keyword!=\"\"'> AND (u.username LIKE CONCAT('%',#{keyword},'%')" +
            " OR t.remark LIKE CONCAT('%',#{keyword},'%') OR t.source_id LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "<if test='startDate!=null and startDate!=\"\"'> AND t.created_at &gt;= CONCAT(#{startDate},' 00:00:00')</if>" +
            "<if test='endDate!=null and endDate!=\"\"'> AND t.created_at &lt;= CONCAT(#{endDate},' 23:59:59')</if>" +
            "</where></script>")
    Map<String,Object> summarizeAdminLedger(@Param("userId") Long userId,@Param("bizType") String bizType,
                                            @Param("keyword") String keyword,@Param("startDate") String startDate,
                                            @Param("endDate") String endDate);

    /** 后台：流水中出现的业务类型（筛选下拉） */
    @Select("SELECT DISTINCT biz_type FROM coin_transaction ORDER BY biz_type")
    List<String> distinctBizTypes();

    /** 后台：打赏记录分页（含收发双方用户名与题解标题） */
    @Select("<script>SELECT t.id,t.request_id AS requestId,t.sender_id AS senderId,t.receiver_id AS receiverId," +
            "t.target_type AS targetType,t.target_id AS targetId,t.amount,t.status,t.created_at AS createdAt," +
            "su.username AS senderName,ru.username AS receiverName,s.title AS solutionTitle " +
            "FROM coin_transfer t LEFT JOIN user su ON su.id=t.sender_id LEFT JOIN user ru ON ru.id=t.receiver_id " +
            "LEFT JOIN oj_solution s ON t.target_type='SOLUTION' AND s.id=t.target_id " +
            "<where>" +
            "<if test='keyword!=null and keyword!=\"\"'> AND (su.username LIKE CONCAT('%',#{keyword},'%')" +
            " OR ru.username LIKE CONCAT('%',#{keyword},'%') OR t.request_id LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "</where> ORDER BY t.created_at DESC,t.id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    List<Map<String,Object>> findAdminTransfers(@Param("keyword") String keyword,@Param("offset") int offset,@Param("limit") int limit);

    /** 后台：打赏记录总数 */
    @Select("<script>SELECT COUNT(*) FROM coin_transfer t LEFT JOIN user su ON su.id=t.sender_id LEFT JOIN user ru ON ru.id=t.receiver_id " +
            "<where>" +
            "<if test='keyword!=null and keyword!=\"\"'> AND (su.username LIKE CONCAT('%',#{keyword},'%')" +
            " OR ru.username LIKE CONCAT('%',#{keyword},'%') OR t.request_id LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "</where></script>")
    int countAdminTransfers(@Param("keyword") String keyword);

    /** 后台：打赏汇总（笔数 + 金币总额） */
    @Select("SELECT COUNT(*) AS totalCount,COALESCE(SUM(amount),0) AS totalAmount FROM coin_transfer")
    Map<String,Object> summarizeAdminTransfers();
}
