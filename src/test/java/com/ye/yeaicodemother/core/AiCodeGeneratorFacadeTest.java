package com.ye.yeaicodemother.core;

import com.ye.yeaicodemother.model.enums.CodeGenTypeEnum;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import reactor.core.publisher.Flux;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest

@Disabled
class AiCodeGeneratorFacadeTest {

    @Resource
    private AiCodeGeneratorFacade aiCodeGeneratorFacade;

    @Test
    void generatorAndSaveCode(){
        Long appId = 1L;
        File file = aiCodeGeneratorFacade.generatorAndSaveCode("生成一个登录页面,一共不超过20行代码", CodeGenTypeEnum.MULTI_FILE,appId);
        Assertions.assertNotNull((file));
    }


    @Test
    void generatorAndSaveCodeStream() {
        Long appId = 2L;
        Flux<String> codeSteam =  aiCodeGeneratorFacade.generatorAndSaveCodeStream("生成一个登录页面,一共不超过30行代码,并且给我做一个简单的登录测试，用户admin，密码123456", CodeGenTypeEnum.MULTI_FILE,2L);
        //阻塞等待所有数据收集完成
        List<String> result = codeSteam.collectList().block();
        //验证结果
        Assertions.assertNotNull(result);
        //拼接字符串，实现完整内容
        String completeContent = String.join("",result);
        Assertions.assertNotNull(completeContent);
    }

    @Test
    void generateVueProjectCodeStream() {
        Flux<String> codesteam = aiCodeGeneratorFacade.generatorAndSaveCodeStream(
                "给我生成一个个人博客，内容主要为对langchain4j的语法介绍，控制代码在50行内",
                CodeGenTypeEnum.VUE_PROJECT, 2L
        );

        // 阻塞等待所有数据收集完成
        List<String> result = codesteam.collectList().block();
        // 验收结果
        Assertions.assertNotNull(result);
        String completeContent = String.join("",result);
        Assertions.assertNotNull(completeContent);

    }
}