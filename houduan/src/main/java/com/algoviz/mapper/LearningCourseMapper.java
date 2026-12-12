package com.algoviz.mapper;

import com.algoviz.entity.LearningCourse;
import com.algoviz.entity.LearningCourseChapter;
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
public interface LearningCourseMapper {

    // ==================== 前台 ====================

    @Select("""
            <script>
            SELECT c.id, c.title, c.subtitle, c.summary, c.cover, c.category, c.level, c.author,
                   c.is_free AS isFree, c.price_coin AS priceCoin, c.chapter_count AS chapterCount,
                   c.subscriber_count AS subscriberCount, c.view_count AS viewCount, c.sort_order AS sortOrder
            FROM learning_course c
            WHERE c.status = 'PUBLISHED'
            <if test="category != null and category != ''">AND c.category = #{category}</if>
            <if test="level != null and level != ''">AND c.level = #{level}</if>
            <if test="keyword != null and keyword != ''">
                AND (c.title LIKE CONCAT('%', #{keyword}, '%') OR c.summary LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            ORDER BY c.sort_order, c.id
            </script>
            """)
    List<Map<String, Object>> findPublishedCourses(@Param("category") String category,
                                                   @Param("level") String level,
                                                   @Param("keyword") String keyword);

    @Select("""
            SELECT c.id, c.title, c.subtitle, c.summary, c.cover, c.category, c.level, c.author,
                   c.is_free AS isFree, c.price_coin AS priceCoin, c.chapter_count AS chapterCount,
                   c.subscriber_count AS subscriberCount, c.view_count AS viewCount
            FROM learning_course c
            WHERE c.id = #{id} AND c.status = 'PUBLISHED'
            """)
    Map<String, Object> findPublishedCourse(@Param("id") Long id);

    @Select("SELECT COUNT(*) FROM learning_course WHERE status = 'PUBLISHED'")
    int countPublishedCourses();

    @Select("""
            SELECT id, course_id AS courseId, chapter_no AS chapterNo, title,
                   is_free AS isFree, sort_order AS sortOrder
            FROM learning_course_chapter
            WHERE course_id = #{courseId}
            ORDER BY sort_order, id
            """)
    List<Map<String, Object>> findChapters(@Param("courseId") Long courseId);

    @Select("SELECT * FROM learning_course_chapter WHERE id = #{id}")
    LearningCourseChapter findChapterById(@Param("id") Long id);

    @Select("SELECT * FROM learning_course_subscription WHERE course_id = #{courseId} AND user_id = #{userId}")
    Map<String, Object> findSubscription(@Param("courseId") Long courseId, @Param("userId") Long userId);

    @Insert("""
            INSERT IGNORE INTO learning_course_subscription (course_id, user_id)
            VALUES (#{courseId}, #{userId})
            """)
    int insertSubscription(@Param("courseId") Long courseId, @Param("userId") Long userId);

    @Update("""
            UPDATE learning_course_subscription
            SET last_chapter_id = #{chapterId}, updated_at = NOW()
            WHERE course_id = #{courseId} AND user_id = #{userId}
            """)
    int updateLastChapter(@Param("courseId") Long courseId, @Param("userId") Long userId,
                          @Param("chapterId") Long chapterId);

    @Select("""
            SELECT s.course_id AS courseId, s.last_chapter_id AS lastChapterId, s.updated_at AS updatedAt,
                   c.title, c.subtitle, c.cover, c.category, c.level,
                   c.is_free AS isFree, c.chapter_count AS chapterCount, c.price_coin AS priceCoin
            FROM learning_course_subscription s
            JOIN learning_course c ON c.id = s.course_id AND c.status = 'PUBLISHED'
            WHERE s.user_id = #{userId}
            ORDER BY s.updated_at DESC
            """)
    List<Map<String, Object>> findUserSubscriptions(@Param("userId") Long userId);

    @Update("UPDATE learning_course SET subscriber_count = subscriber_count + 1 WHERE id = #{courseId}")
    int incrementSubscriber(@Param("courseId") Long courseId);

    @Update("UPDATE learning_course SET view_count = view_count + 1 WHERE id = #{courseId}")
    int incrementCourseView(@Param("courseId") Long courseId);

    // ==================== 后台管理 ====================

    @Select("""
            <script>
            SELECT c.id, c.title, c.subtitle, c.summary, c.cover, c.category, c.level, c.author,
                   c.is_free AS isFree, c.price_coin AS priceCoin, c.chapter_count AS chapterCount,
                   c.subscriber_count AS subscriberCount, c.view_count AS viewCount,
                   c.sort_order AS sortOrder, c.status, c.created_at AS createdAt, c.updated_at AS updatedAt
            FROM learning_course c
            <where>
                <if test="status != null and status != ''">AND c.status = #{status}</if>
                <if test="keyword != null and keyword != ''">AND c.title LIKE CONCAT('%', #{keyword}, '%')</if>
            </where>
            ORDER BY c.sort_order, c.id
            </script>
            """)
    List<Map<String, Object>> findAdminCourses(@Param("status") String status, @Param("keyword") String keyword);

    @Insert("""
            INSERT INTO learning_course (title, subtitle, summary, cover, category, level, author,
                                         is_free, price_coin, chapter_count, sort_order, status)
            VALUES (#{title}, #{subtitle}, #{summary}, #{cover}, #{category}, #{level}, #{author},
                    #{isFree}, #{priceCoin}, #{chapterCount}, #{sortOrder}, #{status})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertCourse(LearningCourse course);

    @Update("""
            UPDATE learning_course
            SET title = #{title}, subtitle = #{subtitle}, summary = #{summary}, cover = #{cover},
                category = #{category}, level = #{level}, author = #{author}, is_free = #{isFree},
                price_coin = #{priceCoin}, sort_order = #{sortOrder}, status = #{status}, updated_at = NOW()
            WHERE id = #{id}
            """)
    int updateCourse(LearningCourse course);

    @Delete("DELETE FROM learning_course WHERE id = #{id}")
    int deleteCourse(@Param("id") Long id);

    @Delete("DELETE FROM learning_course_chapter WHERE course_id = #{courseId}")
    int deleteChapters(@Param("courseId") Long courseId);

    @Delete("DELETE FROM learning_course_subscription WHERE course_id = #{courseId}")
    int deleteSubscriptions(@Param("courseId") Long courseId);

    @Insert("""
            INSERT INTO learning_course_chapter (course_id, chapter_no, title, content, is_free, sort_order)
            VALUES (#{courseId}, #{chapterNo}, #{title}, #{content}, #{isFree}, #{sortOrder})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertChapter(LearningCourseChapter chapter);

    @Update("""
            UPDATE learning_course_chapter
            SET chapter_no = #{chapterNo}, title = #{title}, content = #{content},
                is_free = #{isFree}, sort_order = #{sortOrder}, updated_at = NOW()
            WHERE id = #{id}
            """)
    int updateChapter(LearningCourseChapter chapter);

    @Delete("DELETE FROM learning_course_chapter WHERE id = #{id}")
    int deleteChapter(@Param("id") Long id);

    @Update("""
            UPDATE learning_course c
            SET c.chapter_count = (SELECT COUNT(*) FROM learning_course_chapter ch WHERE ch.course_id = c.id)
            WHERE c.id = #{courseId}
            """)
    int refreshChapterCount(@Param("courseId") Long courseId);
}
