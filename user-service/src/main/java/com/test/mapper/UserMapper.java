package com.test.mapper;

import com.test.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper {
    @Select("select * from account where sid = #{uid}")
    // 数据库列名是 sid，但 Java 实体字段是 uid，MyBatis 就自动对不上了
    @Results(@Result(column = "sid", property = "uid"))
    User getUserById(int uid);
}
