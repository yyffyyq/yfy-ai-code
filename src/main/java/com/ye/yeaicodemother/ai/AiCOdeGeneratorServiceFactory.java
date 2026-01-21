package com.ye.yeaicodemother.ai;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Configurable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * AI 服务创建工厂
 */
@Configuration
public class AiCOdeGeneratorServiceFactory {

    @Resource
    private ChatModel chatModel;

    /**
     * 创建AI代码生产服务
     * @return
     */
    @Bean
    public AiCodeGeneratorService aiCodeGeneratorService(){
        return AiServices.create(AiCodeGeneratorService.class,chatModel);
    }
}
