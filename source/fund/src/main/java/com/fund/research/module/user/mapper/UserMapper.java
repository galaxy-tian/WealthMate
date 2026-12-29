package com.fund.research.module.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fund.research.module.user.entity.FundUser;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<FundUser> {
    @org.apache.ibatis.annotations.Insert("""
        INSERT INTO ua_user(username,password_hash,display_name,risk_preference,avatar,signature)
        VALUES(#{username},#{passwordHash},#{username},#{riskPreference},#{avatar},#{signature})
        """)
    @org.apache.ibatis.annotations.Options(useGeneratedKeys=true,keyProperty="userId")
    int createAccount(FundUser user);

    @org.apache.ibatis.annotations.Insert("INSERT INTO sys_user_role(user_id,role_id) SELECT #{userId},id FROM sys_role WHERE role_code='CLIENT'")
    int grantDefaultRole(Long userId);
}
