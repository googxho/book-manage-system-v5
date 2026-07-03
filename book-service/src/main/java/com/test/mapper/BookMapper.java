package com.test.mapper;

import com.test.entity.Book;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface BookMapper {

    @Select("select * from book where id = #{bid}")
    // 数据库列名是 b_id，但 Java 实体字段是 bid，MyBatis 就自动对不上了
    @Results(@Result(column = "id", property = "bid"))
    Book getBookById(int bid);
}