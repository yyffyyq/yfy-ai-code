package com.ye.yeaicodemother.core.saver;

import cn.hutool.core.util.StrUtil;
import com.ye.yeaicodemother.ai.model.MultiFileCodeResult;
import com.ye.yeaicodemother.exception.BusinessException;
import com.ye.yeaicodemother.exception.ErrorCode;
import com.ye.yeaicodemother.model.enums.CodeGenTypeEnum;

public class MultiFileCodeFileSaverTemplate extends CodeFileSaverTemplate<MultiFileCodeResult>{

    @Override
    protected CodeGenTypeEnum getCodeType() {
        return CodeGenTypeEnum.MULTI_FILE;
    }

    @Override
    protected void saveFiles(MultiFileCodeResult result, String baseDirPath) {
        // 保存HTML文件名
        writeToFile(baseDirPath,"index.html",result.getHtmlCode());
        // 保存CSS文件
        writeToFile(baseDirPath,"style.css",result.getCssCode());
        // 保存JavaScript文件
        writeToFile(baseDirPath,"script.js",result.getJsCode());
    }

    @Override
    protected void validateInput(MultiFileCodeResult result){
        super.validateInput(result);
        // 至少要有HTML代码，CSS和JS可以为空
        if(StrUtil.isBlank(result.getHtmlCode())){
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,"HTML代码内容不能为空");
        }

    }
}
