package com.chaos.servicec.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chaos.servicec.entity.TraceRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface TraceRecordMapper extends BaseMapper<TraceRecord> {

    @Select("SELECT * FROM trace_records WHERE trace_id = #{traceId} ORDER BY service_hop ASC")
    List<TraceRecord> findByTraceId(@Param("traceId") String traceId);

    @Select("SELECT * FROM trace_records WHERE chaos_color = #{chaosColor} ORDER BY created_at DESC")
    List<TraceRecord> findByChaosColor(@Param("chaosColor") String chaosColor);
}
