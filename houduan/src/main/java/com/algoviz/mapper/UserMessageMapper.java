package com.algoviz.mapper;

import com.algoviz.entity.UserMessage;
import org.apache.ibatis.annotations.*;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface UserMessageMapper {

    @Insert("""
            INSERT INTO user_message (user_id, type, title, content, link)
            VALUES (#{userId}, #{type}, #{title}, #{content}, #{link})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(UserMessage message);

    @Insert("""
            INSERT INTO user_message (user_id, type, title, content, link)
            SELECT id, #{type}, #{title}, #{content}, #{link} FROM user
            WHERE is_deleted = 0 AND status = 1
            """)
    int broadcast(@Param("type") String type, @Param("title") String title,
                  @Param("content") String content, @Param("link") String link);

    @Select("""
            <script>
            SELECT id, user_id, type, title, content, link, is_read, created_at
            FROM user_message WHERE user_id = #{userId}
            <if test="type != null and type != ''">AND type = #{type}</if>
            ORDER BY created_at DESC, id DESC
            LIMIT #{offset}, #{limit}
            </script>
            """)
    List<UserMessage> findPage(@Param("userId") Long userId, @Param("type") String type,
                               @Param("offset") int offset, @Param("limit") int limit);

    @Select("""
            <script>
            SELECT COUNT(*) FROM user_message WHERE user_id = #{userId}
            <if test="type != null and type != ''">AND type = #{type}</if>
            </script>
            """)
    int count(@Param("userId") Long userId, @Param("type") String type);

    @Select("SELECT COUNT(*) FROM user_message WHERE user_id = #{userId} AND is_read = 0")
    int countUnread(@Param("userId") Long userId);

    @Update("UPDATE user_message SET is_read = 1 WHERE id = #{id} AND user_id = #{userId}")
    int markRead(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE user_message SET is_read = 1 WHERE user_id = #{userId} AND is_read = 0")
    int markAllRead(@Param("userId") Long userId);

    @Select("""
            SELECT COUNT(*) FROM user_message
            WHERE user_id = #{userId} AND type = #{type} AND title = #{title} AND created_at >= #{since}
            """)
    int countByTitleSince(@Param("userId") Long userId, @Param("type") String type,
                          @Param("title") String title, @Param("since") LocalDateTime since);
}
