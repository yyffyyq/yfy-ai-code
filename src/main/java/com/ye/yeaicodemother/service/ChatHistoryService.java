package com.ye.yeaicodemother.service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.service.IService;
import com.ye.yeaicodemother.model.dto.chathistory.ChatHistoryQueryRequest;
import com.ye.yeaicodemother.model.entity.ChatHistory;
import com.ye.yeaicodemother.model.entity.User;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;

import java.time.LocalDateTime;

/**
 *  服务层。
 *
 * @author <a href="https://github.com/yyffyyq">代码制造者yfy</a>
 */
public interface ChatHistoryService extends IService<ChatHistory> {

    /**
     * 分页查询某app的对话记录
     * @param appId
     * @param pageSize
     * @param lastCreateTime
     * @param loginUser
     * @return
     */
    Page<ChatHistory> listAppChatHistoryByPage(Long appId, int pageSize,
                                               LocalDateTime lastCreateTime,
                                               User loginUser);

    /**
     * 添加聊天记录
     * @param appId 应用id
     * @param message 对话记录
     * @param messageType 对话类型
     * @param userId 用户id
     * @return 是否成功
     */
    boolean addChatMessage(Long appId, String message, String messageType, Long userId);

    /**
     * 根据应用Id删除聊天记录
     * @param appId 应用id
     * @return 是否成功
     */
    boolean deleteByAppId(Long appId);

    /**
     *  构造查询条件
     *  @param chatHistoryQueryRequest
     *  @return
     */
    QueryWrapper getQueryWrapper(ChatHistoryQueryRequest chatHistoryQueryRequest);

    /**
     * 加载对话历史到内存中
     * @param appid 应用id
     * @param chatmemory 记忆容器
     * @param maxCount 最大整数加载多少项
     * @return 记忆加载成功数量
     */
    int loadChatHistoryToMemory(Long appid, MessageWindowChatMemory chatmemory, int maxCount);
}
