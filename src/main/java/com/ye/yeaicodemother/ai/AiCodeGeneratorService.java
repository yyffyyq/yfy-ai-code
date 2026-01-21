package com.ye.yeaicodemother.ai;

import dev.langchain4j.service.SystemMessage;

public interface AiCodeGeneratorService {

    /**
     * 生成代码
     * @param userMessage 用户提示词
     * @return AI的输出结果
     */
    @SystemMessage(value = "prompt/codegen-multi-file-system-prompt.txt")
    String generateHtmlCode(String userMessage);

    /**
     * 生成多文件代码
     * @param userMessage 用户提示词
     * @return AI的输出结果
     */
    @SystemMessage(value = "prompt/codegen-html-system-prompt.txt")
    String generateSystemCode(String userMessage);

}
