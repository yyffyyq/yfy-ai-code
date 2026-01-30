package com.ye.yeaicodemother.core;

import com.ye.yeaicodemother.ai.AiCodeGeneratorService;
import com.ye.yeaicodemother.ai.model.HtmlCodeResult;
import com.ye.yeaicodemother.ai.model.MultiFileCodeResult;
import com.ye.yeaicodemother.exception.BusinessException;
import com.ye.yeaicodemother.exception.ErrorCode;
import com.ye.yeaicodemother.model.enums.CodeGenTypeEnum;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.io.File;

/**
 * 代码生成门面类，组合代码生成和保持功能
 */
@Service
public class AiCodeGeneratorFacade {

    @Resource
    private AiCodeGeneratorService aiCodeGeneratorService;


    /**
     * 统一入口：根据类型生成并保存代码
     * @param userMessage 用户提示词
     * @param codeGenTypeEnum 生成代码类型
     * @return
     */
    public File generatorAndSaveCode(String userMessage, CodeGenTypeEnum codeGenTypeEnum){
        if(codeGenTypeEnum == null){
            //报错，生成类型种类缺失
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        return switch (codeGenTypeEnum){
            case HTML -> generateAndSaveHtmlCode(userMessage);
            case MULTI_FILE -> generateAndSaveMultiFileCode(userMessage);
            default ->{
                String errorMessage = "不支持的生成类型："+codeGenTypeEnum.getValue();
                    throw new BusinessException(ErrorCode.PARAMS_ERROR,errorMessage);
                }
            };
    }

    /**
     * 统一入口：根据类型生成并保存代码(流式)
     * @param userMessage 用户提示词
     * @param codeGenTypeEnum 生成代码类型
     * @return
     */
    public Flux<String> generatorAndSaveCodeStream(String userMessage, CodeGenTypeEnum codeGenTypeEnum){
        if(codeGenTypeEnum == null){
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        return switch (codeGenTypeEnum){
            case HTML -> generateAndSaveHtmlCodeStream(userMessage);
            case MULTI_FILE -> generateAndSaveMultiFileCodeStream(userMessage);
            default ->{
                String errorMessage = "不支持的生成类型："+codeGenTypeEnum.getValue();
                throw new BusinessException(ErrorCode.PARAMS_ERROR,errorMessage);
            }
        };
    }

    /**
     * 生成多文件模式的代码保存（流式）
     * @param userMessage 用户提示词
     * @return 返回目录
     */
    private Flux<String> generateAndSaveMultiFileCodeStream(String userMessage) {
    }
    /**
     * 生成HTML模式的代码保存（流式）
     * @param userMessage 用户提示词
     * @return 返回目录
     */
    private Flux<String> generateAndSaveHtmlCodeStream(String userMessage) {
    }


    /**
     * 生成HTML 模式的代码并保存
     * @param userMessage 用户提示词
     * @return 返回的目录
     */
    private File generateAndSaveHtmlCode(String userMessage) {
        HtmlCodeResult htmlCodeResult = aiCodeGeneratorService.generateHtmlCode(userMessage);
        return CodeFileSaver.saveHtmlCodeResult(htmlCodeResult);
    }

    /**
     * 生成多文件模式的代码并保存
     * @param userMessage 用户提示词
     * @return 保存目录
     */
    private File generateAndSaveMultiFileCode(String userMessage) {
        MultiFileCodeResult result = aiCodeGeneratorService.generateSystemCode(userMessage);
        return CodeFileSaver.saveMultiFileCodeResult(result);
    }

}
