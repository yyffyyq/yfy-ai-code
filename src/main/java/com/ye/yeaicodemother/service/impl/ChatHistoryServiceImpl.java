package com.ye.yeaicodemother.service.impl;

import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.ye.yeaicodemother.model.entity.ChatHistory;
import com.ye.yeaicodemother.mapper.ChatHistoryMapper;
import com.ye.yeaicodemother.service.ChatHistoryService;
import org.springframework.stereotype.Service;

/**
 *  服务层实现。
 *
 * @author <a href="https://github.com/yyffyyq">代码制造者yfy</a>
 */
@Service
public class ChatHistoryServiceImpl extends ServiceImpl<ChatHistoryMapper, ChatHistory>  implements ChatHistoryService{

}
