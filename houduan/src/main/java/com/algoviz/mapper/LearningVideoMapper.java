package com.algoviz.mapper;

import com.algoviz.entity.LearningVideo;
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
public interface LearningVideoMapper {

    @Select("""
            <script>
            SELECT v.id, v.title, v.description, v.cover, v.video_url AS videoUrl,
                   v.duration_minutes AS durationMinutes, v.category, v.level,
                   v.view_count AS viewCount, v.sort_order AS sortOrder
            FROM learning_video v
            WHERE v.status = 'PUBLISHED'
            <if test="category != null and category != ''">AND v.category = #{category}</if>
            <if test="level != null and level != ''">AND v.level = #{level}</if>
            ORDER BY v.sort_order, v.id
            </script>
            """)
    List<Map<String, Object>> findPublishedVideos(@Param("category") String category,
                                                  @Param("level") String level);

    @Select("SELECT COUNT(*) FROM learning_video WHERE status = 'PUBLISHED'")
    int countPublishedVideos();

    @Update("UPDATE learning_video SET view_count = view_count + 1 WHERE id = #{id}")
    int incrementView(@Param("id") Long id);

    @Select("""
            <script>
            SELECT v.id, v.title, v.description, v.cover, v.video_url AS videoUrl,
                   v.duration_minutes AS durationMinutes, v.category, v.level,
                   v.view_count AS viewCount, v.sort_order AS sortOrder, v.status,
                   v.created_at AS createdAt, v.updated_at AS updatedAt
            FROM learning_video v
            <where>
                <if test="status != null and status != ''">AND v.status = #{status}</if>
                <if test="keyword != null and keyword != ''">AND v.title LIKE CONCAT('%', #{keyword}, '%')</if>
            </where>
            ORDER BY v.sort_order, v.id
            </script>
            """)
    List<Map<String, Object>> findAdminVideos(@Param("status") String status, @Param("keyword") String keyword);

    @Insert("""
            INSERT INTO learning_video (title, description, cover, video_url, duration_minutes,
                                        category, level, sort_order, status)
            VALUES (#{title}, #{description}, #{cover}, #{videoUrl}, #{durationMinutes},
                    #{category}, #{level}, #{sortOrder}, #{status})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertVideo(LearningVideo video);

    @Update("""
            UPDATE learning_video
            SET title = #{title}, description = #{description}, cover = #{cover}, video_url = #{videoUrl},
                duration_minutes = #{durationMinutes}, category = #{category}, level = #{level},
                sort_order = #{sortOrder}, status = #{status}, updated_at = NOW()
            WHERE id = #{id}
            """)
    int updateVideo(LearningVideo video);

    @Delete("DELETE FROM learning_video WHERE id = #{id}")
    int deleteVideo(@Param("id") Long id);
}
