package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.trade.entity.AccountRebalance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AccountRebalanceMapper extends BaseMapper<AccountRebalance> {

    @Select("SELECT * FROM account_rebalance WHERE id = #{id} FOR UPDATE")
    AccountRebalance selectByIdForUpdate(@Param("id") Long id);
}
