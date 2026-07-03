package com.test.mapper;

import com.test.entity.Borrow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface BorrowMapper {
    @Select("select * from borrow where sid = #{uid}")
    List<Borrow> getBorrowsByUid(int uid);

    @Select("select * from borrow where bid = #{bid}")
    List<Borrow> getBorrowsByBid(int bid);

    @Select("select * from borrow where bid = #{bid} and sid = #{uid}")
    Borrow getBorrow(int uid, int bid);
}
