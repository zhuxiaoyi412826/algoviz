package com.algoviz.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface GrowthCheckinMakeupMapper {

    @Insert("INSERT IGNORE INTO growth_checkin_makeup (user_id, checkin_date, reason) VALUES (#{userId}, #{date}, #{reason})")
    int insert(@Param("userId") Long userId, @Param("date") LocalDate date, @Param("reason") String reason);

    @Select("SELECT checkin_date FROM growth_checkin_makeup WHERE user_id = #{userId} ORDER BY checkin_date DESC LIMIT 500")
    List<LocalDate> findDates(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM growth_checkin_makeup WHERE user_id = #{userId} AND checkin_date = #{date}")
    int exists(@Param("userId") Long userId, @Param("date") LocalDate date);

    @Select("""
            SELECT COUNT(*) FROM growth_checkin_makeup
            WHERE user_id = #{userId} AND created_at >= #{since}
            """)
    int countSince(@Param("userId") Long userId, @Param("since") java.time.LocalDateTime since);
}
