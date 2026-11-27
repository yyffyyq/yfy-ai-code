package com.ye.yeaicodemother.ai;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.ye.yeaicodemother.ai.tools.FileWriteTool;
import com.ye.yeaicodemother.exception.BusinessException;
import com.ye.yeaicodemother.exception.ErrorCode;
import com.ye.yeaicodemother.model.enums.CodeGenTypeEnum;
import com.ye.yeaicodemother.service.ChatHistoryService;
import dev.langchain4j.community.store.memory.chat.redis.RedisChatMemoryStore;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * AI 服务创建工厂
 */
@Configuration
@Slf4j
public class AiCodeGeneratorServiceFactory {

    /// 普通对答模型
    @Resource
    private ChatModel chatModel;

    /// 模型流式输出
    @Resource
    private StreamingChatModel openAiStreamingChatModel;

    @Resource
    private StreamingChatModel reasoningStreamingChatModel;

    @Autowired
    private RedisChatMemoryStore redisChatMemoryStore;

    @Resource
    private ChatHistoryService chatHistoryService;

    /**
     * AI 服务实例缓存
     * 缓存策略
     * - 最大缓存1000个实例
     * - 写入后30分钟过期
     * - 访问后10分钟过期
     */
    private final Cache<String,AiCodeGeneratorService> serviceCache = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(Duration.ofMinutes(30))
            .expireAfterAccess(Duration.ofMinutes(10))
            .removalListener(((key, value, cause) ->{
                log.debug("AI 应用服务实例移除，缓存键：{}， 原因：{}",key,cause);
            }))
            .build();




    /**
     * 根据 appid 获取服务
     * 兼容老代码逻辑
     * @param appId 项目编号
     * @return
     */
    public AiCodeGeneratorService getAiCodeGeneratorService(long appId) {
        return getAiCodeGeneratorService(appId,CodeGenTypeEnum.MULTI_FILE);

    }

    /**
     * 根据appId和代码生成类型获取服务(带缓存)
     * @param appId 项目编号
     * @param codeGenType 生成代码类型
     * @return
     */
    public AiCodeGeneratorService getAiCodeGeneratorService(long appId,
                                                            CodeGenTypeEnum codeGenType) {
        String cacheKey = buildCacheKey(appId, codeGenType);
        return serviceCache.get(cacheKey, key -> createAiCodeGeneratorService(appId,
                codeGenType));
    }

    /**
     * 构建缓存键
     * @param appId 项目编号
     * @param codeGenType 生成代码类型
     * @return
     */
    private String buildCacheKey(long appId, CodeGenTypeEnum codeGenType) {
        return appId + "_" + codeGenType.getValue();
    }


    /**
     * 创建新的 AI 服务实例
     * @param appId
     * @param codeGenType
     * @return
     */
    private AiCodeGeneratorService createAiCodeGeneratorService(long appId,
                                                                CodeGenTypeEnum codeGenType) {
        // 根据appid，创建独立的对话记忆
        MessageWindowChatMemory chatmemory = MessageWindowChatMemory
                .builder()
                .id(appId)
                .chatMemoryStore(redisChatMemoryStore)
                .maxMessages(20)
                .build();
        // 加载数据库中的对话历史记忆到内存中
        chatHistoryService.loadChatHistoryToMemory(appId,chatmemory,20);

        // 根据代码生成类型选择不同的模型配置
        return switch (codeGenType){
            // Vue 项目生成使用推理模型
            case VUE_PROJECT -> AiServices.builder(AiCodeGeneratorService.class)
                    .streamingChatModel(openAiStreamingChatModel)
                    .chatMemoryProvider(memoryId -> chatmemory)
                    .tools(new FileWriteTool())
                    // ai出现幻觉，的调用工具错误处理，告诉ai没有工具叫这个-------处理工具调用幻觉问题
                    .hallucinatedToolNameStrategy(toolExecutionRequest ->
                            ToolExecutionResultMessage.from(
                                    toolExecutionRequest, "Error: thereis" +
                                            "notool called" + toolExecutionRequest.name()
                            ))
                    .build();
            // html和多文件生成代码，直接调用对话模型
            case HTML,MULTI_FILE -> AiServices.builder(AiCodeGeneratorService.class)
                    .chatModel(chatModel)
                    .streamingChatModel(openAiStreamingChatModel)
                    .chatMemory(chatmemory)
                    .build();
            default -> throw new
                    BusinessException(ErrorCode.SYSTEM_ERROR,
                    "不支持的代码生成类型: " + codeGenType.getValue());
        };
    }

    /**
     * 创建AI代码生产服务
     * @return
     */
    /**
     * 整理一下这个运行逻辑
     * 1、是@Resource这个AiCodeGeneratorService的类
     * 2、调用这个资源的时候调用它的抽象方法
     * 3、调用这个抽象方法的时候会经过这个Factory类
     * 4、在这个Factory类里定义了这个抽象类
     * 5、这个LangChain4j的框架会根据我这个写入的class去扫描接口
     * 6、然后就到接口看看是怎么实现的
     */
    @Bean
    public AiCodeGeneratorService aiCodeGeneratorService(){
        return getAiCodeGeneratorService(0);
    }
}
