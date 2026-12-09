package com.algoviz.mapper;

import com.algoviz.entity.UserExp;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

@Mapper
public interface UserExpMapper {

    @Insert("INSERT IGNORE INTO user_exp (user_id, total_exp, level) VALUES (#{userId}, 0, 1)")
    int ensureRow(@Param("userId") Long userId);

    @Select("SELECT user_id AS userId, total_exp AS totalExp, level, updated_at AS updatedAt FROM user_exp WHERE user_id = #{userId}")
    UserExp find(@Param("userId") Long userId);

    /** 幂等写入经验流水：同一 user + sourceType + sourceId 只会成功一次 */
    @Insert("""
            INSERT IGNORE INTO user_exp_log (user_id, exp, source_type, source_id, remark)
            VALUES (#{userId}, #{exp}, #{sourceType}, #{sourceId}, #{remark})
            """)
    int insertLog(@Param("userId") Long userId, @Param("exp") int exp,
                  @Param("sourceType") String sourceType, @Param("sourceId") String sourceId,
                  @Param("remark") String remark);

    @Update("UPDATE user_exp SET total_exp = total_exp + #{exp} WHERE user_id = #{userId}")
    int addExp(@Param("userId") Long userId, @Param("exp") int exp);

    @Update("UPDATE user_exp SET level = #{level} WHERE user_id = #{userId}")
    int updateLevel(@Param("userId") Long userId, @Param("level") int level);

    @Select("""
            SELECT COALESCE(SUM(exp), 0) FROM user_exp_log
            WHERE user_id = #{userId} AND DATE(created_at) = CURDATE()
            """)
    int sumTodayExp(@Param("userId") Long userId);

    @Select("""
            SELECT exp, source_type AS sourceType, remark, created_at AS createdAt
            FROM user_exp_log
            WHERE user_id = #{userId}
            ORDER BY created_at DESC, id DESC
            LIMIT #{limit}
            """)
    List<Map<String, Object>> findRecentLogs(@Param("userId") Long userId, @Param("limit") int limit);
}
