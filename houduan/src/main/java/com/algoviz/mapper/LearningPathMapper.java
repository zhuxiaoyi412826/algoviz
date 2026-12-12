package com.algoviz.mapper;

import com.algoviz.entity.LearningPath;
import com.algoviz.entity.LearningPathProblem;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

@Mapper
public interface LearningPathMapper {

    // ==================== 前台 ====================

    @Select("""
            <script>
            SELECT p.id, p.title, p.subtitle, p.description, p.level, p.cover, p.tags,
                   p.estimated_days AS estimatedDays, p.problem_count AS problemCount,
                   p.subscriber_count AS subscriberCount, p.sort_order AS sortOrder,
                   p.is_vip AS isVip, p.price_cash AS priceCash, p.price_coin AS priceCoin
            FROM learning_path p
            WHERE p.status = 'PUBLISHED'
            <if test="level != null and level != ''">AND p.level = #{level}</if>
            <if test="keyword != null and keyword != ''">
                AND (p.title LIKE CONCAT('%', #{keyword}, '%') OR p.tags LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            ORDER BY p.sort_order, p.id
            </script>
            """)
    List<Map<String, Object>> findPublishedPaths(@Param("level") String level, @Param("keyword") String keyword);

    @Select("""
            SELECT p.id, p.title, p.subtitle, p.description, p.level, p.cover, p.tags,
                   p.estimated_days AS estimatedDays, p.problem_count AS problemCount,
                   p.subscriber_count AS subscriberCount, p.is_vip AS isVip,
                   p.price_cash AS priceCash, p.price_coin AS priceCoin
            FROM learning_path p
            WHERE p.id = #{id} AND p.status = 'PUBLISHED'
            """)
    Map<String, Object> findPublishedPath(@Param("id") Long id);

    @Select("""
            SELECT pp.id, pp.problem_id AS problemId, pp.stage, pp.sort_order AS sortOrder,
                   o.problem_no AS problemNo, o.title, o.difficulty, o.tags, o.ac_rate AS acRate
            FROM learning_path_problem pp
            JOIN oj_problem o ON o.id = pp.problem_id
            WHERE pp.path_id = #{pathId}
            ORDER BY pp.sort_order, pp.id
            """)
    List<Map<String, Object>> findPathProblems(@Param("pathId") Long pathId);

    @Select("""
            SELECT problem_id AS problemId, status, accepted_at AS acceptedAt
            FROM learning_path_progress
            WHERE user_id = #{userId} AND path_id = #{pathId}
            """)
    List<Map<String, Object>> findUserProgress(@Param("userId") Long userId, @Param("pathId") Long pathId);

    @Select("""
            SELECT p.id, p.title, p.subtitle, p.level, p.tags,
                   p.estimated_days AS estimatedDays, p.problem_count AS problemCount,
                   COUNT(pr.id) AS joinedCount,
                   SUM(CASE WHEN pr.status = 'AC' THEN 1 ELSE 0 END) AS solvedCount,
                   MAX(pr.updated_at) AS lastStudyAt
            FROM learning_path p
            LEFT JOIN learning_path_progress pr ON pr.path_id = p.id AND pr.user_id = #{userId}
            WHERE p.status = 'PUBLISHED'
            GROUP BY p.id, p.title, p.subtitle, p.level, p.tags, p.estimated_days, p.problem_count, p.sort_order
            ORDER BY p.sort_order, p.id
            """)
    List<Map<String, Object>> findUserPathSummaries(@Param("userId") Long userId);

    @Select("""
            SELECT COUNT(*) FROM learning_path_progress
            WHERE user_id = #{userId} AND path_id = #{pathId}
            """)
    int countUserEnrollment(@Param("userId") Long userId, @Param("pathId") Long pathId);

    @Insert("""
            INSERT IGNORE INTO learning_path_progress (path_id, user_id, problem_id)
            SELECT pp.path_id, #{userId}, pp.problem_id
            FROM learning_path_problem pp
            WHERE pp.path_id = #{pathId}
            """)
    int enrollPath(@Param("userId") Long userId, @Param("pathId") Long pathId);

    @Update("""
            UPDATE learning_path_progress
            SET status = 'AC', accepted_at = COALESCE(accepted_at, NOW())
            WHERE user_id = #{userId} AND problem_id = #{problemId} AND status <> 'AC'
            """)
    int markAccepted(@Param("userId") Long userId, @Param("problemId") Long problemId);

    @Update("""
            UPDATE learning_path p
            SET p.subscriber_count = (SELECT COUNT(DISTINCT pr.user_id) FROM learning_path_progress pr WHERE pr.path_id = p.id)
            WHERE p.id = #{pathId}
            """)
    int refreshSubscriberCount(@Param("pathId") Long pathId);

    @Select("SELECT COUNT(*) FROM learning_path WHERE status = 'PUBLISHED'")
    int countPublishedPaths();

    @Select("""
            SELECT problem_id AS problemId
            FROM learning_path_progress
            WHERE user_id = #{userId} AND status = 'AC'
            """)
    List<Long> findAcceptedProblemIds(@Param("userId") Long userId);

    // ==================== 后台管理 ====================

    @Select("""
            <script>
            SELECT p.id, p.title, p.subtitle, p.description, p.level, p.cover, p.tags,
                   p.estimated_days AS estimatedDays, p.problem_count AS problemCount,
                   p.subscriber_count AS subscriberCount, p.sort_order AS sortOrder,
                   p.is_vip AS isVip, p.price_cash AS priceCash, p.price_coin AS priceCoin,
                   p.status, p.created_at AS createdAt, p.updated_at AS updatedAt
            FROM learning_path p
            <where>
                <if test="status != null and status != ''">AND p.status = #{status}</if>
                <if test="keyword != null and keyword != ''">AND p.title LIKE CONCAT('%', #{keyword}, '%')</if>
            </where>
            ORDER BY p.sort_order, p.id
            </script>
            """)
    List<Map<String, Object>> findAdminPaths(@Param("status") String status, @Param("keyword") String keyword);

    @Select("""
            SELECT id, path_id AS pathId, problem_id AS problemId, stage, sort_order AS sortOrder
            FROM learning_path_problem
            WHERE path_id = #{pathId}
            ORDER BY sort_order, id
            """)
    List<Map<String, Object>> findAdminPathProblems(@Param("pathId") Long pathId);

    @Insert("""
            INSERT INTO learning_path (title, subtitle, description, level, cover, tags,
                                       estimated_days, problem_count, sort_order, status,
                                       is_vip, price_cash, price_coin)
            VALUES (#{title}, #{subtitle}, #{description}, #{level}, #{cover}, #{tags},
                    #{estimatedDays}, #{problemCount}, #{sortOrder}, #{status},
                    COALESCE(#{isVip}, 0), COALESCE(#{priceCash}, 0), COALESCE(#{priceCoin}, 0))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertPath(LearningPath path);

    @Update("""
            UPDATE learning_path
            SET title = #{title}, subtitle = #{subtitle}, description = #{description}, level = #{level},
                cover = #{cover}, tags = #{tags}, estimated_days = #{estimatedDays},
                sort_order = #{sortOrder}, status = #{status},
                is_vip = COALESCE(#{isVip}, 0), price_cash = COALESCE(#{priceCash}, 0),
                price_coin = COALESCE(#{priceCoin}, 0), updated_at = NOW()
            WHERE id = #{id}
            """)
    int updatePath(LearningPath path);

    @Delete("DELETE FROM learning_path WHERE id = #{id}")
    int deletePath(@Param("id") Long id);

    @Delete("DELETE FROM learning_path_problem WHERE path_id = #{pathId}")
    int deletePathProblems(@Param("pathId") Long pathId);

    @Delete("DELETE FROM learning_path_progress WHERE path_id = #{pathId}")
    int deletePathProgress(@Param("pathId") Long pathId);

    @Insert("""
            INSERT IGNORE INTO learning_path_problem (path_id, problem_id, stage, sort_order)
            VALUES (#{pathId}, #{problemId}, #{stage}, #{sortOrder})
            """)
    int insertPathProblem(LearningPathProblem problem);

    @Update("""
            UPDATE learning_path p
            SET p.problem_count = (SELECT COUNT(*) FROM learning_path_problem pp WHERE pp.path_id = p.id)
            WHERE p.id = #{pathId}
            """)
    int refreshProblemCount(@Param("pathId") Long pathId);
}
