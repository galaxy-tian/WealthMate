package com.example.advisor.client.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.client.entity.ClientMessage;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ClientMessageMapper extends BaseMapper<ClientMessage> {
}
