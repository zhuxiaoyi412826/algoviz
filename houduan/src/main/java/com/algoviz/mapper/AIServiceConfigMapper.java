package com.algoviz.mapper;

import com.algoviz.entity.AIServiceConfig;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AIServiceConfigMapper {

    @Select("SELECT id, name, provider, api_url, api_key_encrypted, model, max_tokens, temperature, request_timeout, is_active AS active, created_at, updated_at FROM ai_service_config ORDER BY created_at ASC, id ASC")
    List<AIServiceConfig> findAll();

    @Select("SELECT id, name, provider, api_url, api_key_encrypted, model, max_tokens, temperature, request_timeout, is_active AS active, created_at, updated_at FROM ai_service_config WHERE id = #{id}")
    AIServiceConfig findById(@Param("id") String id);

    @Select("SELECT id, name, provider, api_url, api_key_encrypted, model, max_tokens, temperature, request_timeout, is_active AS active, created_at, updated_at FROM ai_service_config WHERE name = #{name} LIMIT 1")
    AIServiceConfig findByName(@Param("name") String name);

    @Select("SELECT id, name, provider, api_url, api_key_encrypted, model, max_tokens, temperature, request_timeout, is_active AS active, created_at, updated_at FROM ai_service_config WHERE is_active = 1 LIMIT 1")
    AIServiceConfig findActive();

    @Select("SELECT COUNT(*) FROM ai_service_config")
    long count();

    @Insert("INSERT INTO ai_service_config " +
            "(id, name, provider, api_url, api_key_encrypted, model, max_tokens, temperature, request_timeout, is_active, created_at, updated_at) " +
            "VALUES (#{id}, #{name}, #{provider}, #{apiUrl}, #{apiKeyEncrypted}, #{model}, #{maxTokens}, #{temperature}, #{requestTimeout}, #{active}, #{createdAt}, #{updatedAt})")
    int insert(AIServiceConfig config);

    @Update("UPDATE ai_service_config SET " +
            "name = #{name}, provider = #{provider}, api_url = #{apiUrl}, " +
            "api_key_encrypted = #{apiKeyEncrypted}, model = #{model}, max_tokens = #{maxTokens}, " +
            "temperature = #{temperature}, request_timeout = #{requestTimeout}, updated_at = #{updatedAt} " +
            "WHERE id = #{id}")
    int update(AIServiceConfig config);

    @Delete("DELETE FROM ai_service_config WHERE id = #{id}")
    int deleteById(@Param("id") String id);

    @Update("UPDATE ai_service_config SET is_active = 0, updated_at = #{updatedAt} WHERE is_active = 1")
    int deactivateAll(@Param("updatedAt") LocalDateTime updatedAt);

    @Update("UPDATE ai_service_config SET is_active = 1, updated_at = #{updatedAt} WHERE id = #{id}")
    int activate(@Param("id") String id, @Param("updatedAt") LocalDateTime updatedAt);
}
