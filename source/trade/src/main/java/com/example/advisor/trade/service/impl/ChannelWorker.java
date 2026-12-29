package com.example.advisor.trade.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("!readonly")
@EnableScheduling
@ConditionalOnProperty(name="trade.channel.enabled",havingValue="true")
@RequiredArgsConstructor
@Slf4j
class ChannelWorker {
    private final TradeChannel channel;
    @Scheduled(fixedDelayString="${trade.channel.poll-ms:3000}",initialDelay=3000)
    public void run() {
        for(long id:channel.due()) {
            try {channel.process(id);}
            catch(RuntimeException ex) {log.error("渠道回报处理失败，保留原记录 orderId={}",id,ex);}
        }
    }
}
