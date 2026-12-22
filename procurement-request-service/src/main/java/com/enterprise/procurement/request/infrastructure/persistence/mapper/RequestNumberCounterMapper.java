package com.enterprise.procurement.request.infrastructure.persistence.mapper;

import java.time.LocalDate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface RequestNumberCounterMapper {
    @Insert("""
        INSERT INTO purchase_request_number_counter (number_date, current_value) VALUES (#{date}, 1)
        ON DUPLICATE KEY UPDATE current_value = current_value + 1
        """)
    int increment(@Param("date") LocalDate date);

    @Select("SELECT current_value FROM purchase_request_number_counter WHERE number_date = #{date}")
    Integer current(@Param("date") LocalDate date);
}