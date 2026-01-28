package com.ye.yeaicodemother.core;

import com.ye.yeaicodemother.model.enums.CodeGenTypeEnum;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.File;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest

class AiCodeGeneratorFacadeTest {

    @Resource
    private AiCodeGeneratorFacade aiCodeGeneratorFacade;

    @Test
    void generatorAndSaveCode(){
        File file = aiCodeGeneratorFacade.generatorAndSaveCode("生成一个登录页面,一共不超过20行代码", CodeGenTypeEnum.MULTI_FILE);
        Assertions.assertNotNull((file));
    }
}