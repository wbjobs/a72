package com.chaos.servicec.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chaos.servicec.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserMapper extends BaseMapper<User> {

    @Select("SELECT * FROM users WHERE chaos_color = #{chaosColor}")
    List<User> findByChaosColor(@Param("chaosColor") String chaosColor);
}
