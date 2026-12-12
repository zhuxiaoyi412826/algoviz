package com.algoviz.mapper;

import com.algoviz.entity.AiCallLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface AiCallLogMapper {

    @Insert("INSERT INTO ai_call_log " +
            "(user_id, username, scene, model, prompt_tokens, completion_tokens, total_tokens, duration_ms, success, error_message, created_at) " +
            "VALUES (#{userId}, #{username}, #{scene}, #{model}, #{promptTokens}, #{completionTokens}, #{totalTokens}, #{durationMs}, #{success}, #{errorMessage}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AiCallLog log);

    /** 汇总：总调用次数、Token 消耗、失败次数 */
    @Select("<script>" +
            "SELECT COUNT(*) AS calls, " +
            "COALESCE(SUM(prompt_tokens), 0) AS promptTokens, " +
            "COALESCE(SUM(completion_tokens), 0) AS completionTokens, " +
            "COALESCE(SUM(total_tokens), 0) AS totalTokens, " +
            "COALESCE(SUM(CASE WHEN success = 0 THEN 1 ELSE 0 END), 0) AS failedCalls " +
            "FROM ai_call_log " +
            "<where>" +
            "<if test='startAt != null'> AND created_at &gt;= #{startAt} </if>" +
            "<if test='endAt != null'> AND created_at &lt;= #{endAt} </if>" +
            "</where>" +
            "</script>")
    Map<String, Object> summary(@Param("startAt") LocalDateTime startAt, @Param("endAt") LocalDateTime endAt);

    /** 今日调用次数与 Token（不受时间筛选影响） */
    @Select("SELECT COUNT(*) AS calls, COALESCE(SUM(total_tokens), 0) AS totalTokens FROM ai_call_log WHERE created_at >= #{todayStart}")
    Map<String, Object> todaySummary(@Param("todayStart") LocalDateTime todayStart);

    /** 按用户聚合用量 */
    @Select("<script>" +
            "SELECT l.user_id AS userId, " +
            "COALESCE(NULLIF(u.username, ''), l.username) AS username, " +
            "u.status + 0 AS status, " +
            "COUNT(*) AS calls, " +
            "COALESCE(SUM(l.prompt_tokens), 0) AS promptTokens, " +
            "COALESCE(SUM(l.completion_tokens), 0) AS completionTokens, " +
            "COALESCE(SUM(l.total_tokens), 0) AS totalTokens, " +
            "MAX(l.created_at) AS lastCallAt " +
            "FROM ai_call_log l LEFT JOIN user u ON u.id = l.user_id " +
            "<where>" +
            "<if test='startAt != null'> AND l.created_at &gt;= #{startAt} </if>" +
            "<if test='endAt != null'> AND l.created_at &lt;= #{endAt} </if>" +
            "</where>" +
            "GROUP BY l.user_id, u.username, l.username, u.status " +
            "ORDER BY totalTokens DESC, calls DESC " +
            "LIMIT #{offset}, #{pageSize}" +
            "</script>")
    List<Map<String, Object>> groupByUser(@Param("startAt") LocalDateTime startAt,
                                          @Param("endAt") LocalDateTime endAt,
                                          @Param("offset") int offset,
                                          @Param("pageSize") int pageSize);

    @Select("<script>" +
            "SELECT COUNT(*) FROM (" +
            "SELECT l.user_id FROM ai_call_log l " +
            "<where>" +
            "<if test='startAt != null'> AND l.created_at &gt;= #{startAt} </if>" +
            "<if test='endAt != null'> AND l.created_at &lt;= #{endAt} </if>" +
            "</where>" +
            "GROUP BY l.user_id" +
            ") t" +
            "</script>")
    int countUserGroups(@Param("startAt") LocalDateTime startAt, @Param("endAt") LocalDateTime endAt);

    /** 按模型聚合用量 */
    @Select("<script>" +
            "SELECT COALESCE(NULLIF(model, ''), '未知模型') AS model, " +
            "COUNT(*) AS calls, " +
            "COALESCE(SUM(prompt_tokens), 0) AS promptTokens, " +
            "COALESCE(SUM(completion_tokens), 0) AS completionTokens, " +
            "COALESCE(SUM(total_tokens), 0) AS totalTokens " +
            "FROM ai_call_log " +
            "<where>" +
            "<if test='startAt != null'> AND created_at &gt;= #{startAt} </if>" +
            "<if test='endAt != null'> AND created_at &lt;= #{endAt} </if>" +
            "</where>" +
            "GROUP BY model ORDER BY totalTokens DESC" +
            "</script>")
    List<Map<String, Object>> groupByModel(@Param("startAt") LocalDateTime startAt, @Param("endAt") LocalDateTime endAt);

    /** 调用明细 */
    @Select("<script>" +
            "SELECT l.id AS id, l.user_id AS userId, " +
            "COALESCE(NULLIF(u.username, ''), l.username) AS username, " +
            "l.scene AS scene, l.model AS model, l.prompt_tokens AS promptTokens, " +
            "l.completion_tokens AS completionTokens, l.total_tokens AS totalTokens, " +
            "l.duration_ms AS durationMs, l.success + 0 AS success, l.error_message AS errorMessage, l.created_at AS createdAt " +
            "FROM ai_call_log l LEFT JOIN user u ON u.id = l.user_id " +
            "<where>" +
            "<if test='startAt != null'> AND l.created_at &gt;= #{startAt} </if>" +
            "<if test='endAt != null'> AND l.created_at &lt;= #{endAt} </if>" +
            "<if test='userId != null'> AND l.user_id = #{userId} </if>" +
            "</where>" +
            "ORDER BY l.id DESC LIMIT #{offset}, #{pageSize}" +
            "</script>")
    List<Map<String, Object>> pageLogs(@Param("startAt") LocalDateTime startAt,
                                      @Param("endAt") LocalDateTime endAt,
                                      @Param("userId") Long userId,
                                      @Param("offset") int offset,
                                      @Param("pageSize") int pageSize);

    @Select("<script>" +
            "SELECT COUNT(*) FROM ai_call_log l " +
            "<where>" +
            "<if test='startAt != null'> AND l.created_at &gt;= #{startAt} </if>" +
            "<if test='endAt != null'> AND l.created_at &lt;= #{endAt} </if>" +
            "<if test='userId != null'> AND l.user_id = #{userId} </if>" +
            "</where>" +
            "</script>")
    int countLogs(@Param("startAt") LocalDateTime startAt,
                  @Param("endAt") LocalDateTime endAt,
                  @Param("userId") Long userId);
}
