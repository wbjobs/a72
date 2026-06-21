package com.chaos.servicec.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chaos.servicec.entity.Order;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface OrderMapper extends BaseMapper<Order> {

    @Select("SELECT * FROM orders WHERE chaos_color = #{chaosColor}")
    List<Order> findByChaosColor(@Param("chaosColor") String chaosColor);
}
