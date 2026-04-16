package com.ye.yeaicodemother.core.saver;


import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.ye.yeaicodemother.constant.AppConstant;
import com.ye.yeaicodemother.exception.BusinessException;
import com.ye.yeaicodemother.exception.ErrorCode;
import com.ye.yeaicodemother.model.enums.CodeGenTypeEnum;

import java.io.File;
import java.net.HttpCookie;
import java.nio.charset.StandardCharsets;

/**
 * 抽象代码文件保持器 -- 模板的方法模式
 */
public abstract class CodeFileSaverTemplate<T> {
    // 文件保存根目录
    protected static final String FILE_SAVE_ROOT_DIR= AppConstant.CODE_OUTPUT_ROOT_DIR;

    /**
     * 模板方法：保存代码的标准流程
     * @param result 代码结果对象
     * @param appId 应用id
     * @return 保存的目录
     */
    // 设置final，因为要设置模版类不被子类覆写
    public final File saveCode(T result,Long appId){
        // 1.验证输入
        validateInput(result);
        // 2.构建唯一目录
        String baseDirPath = buildUniqueDir(appId);
        // 3.保存文件（具体实现由子类提供）
        saveFiles(result,baseDirPath);
        // 4.返回目录文件对象
        return new File(baseDirPath);
    }


    /**
     * 验证输入参数(可由子类覆盖)
     * @param result 代码返回对象
     */
    protected void validateInput(T result){
        if(result == null){
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,"代码结果不可为空");
        }
    }

    /**
     * 构建唯一目录路径
     * 构建文件的唯一路径（tmp/code_output/bizType_雪花ID）
     * @param appId 用户编号
     * @return 目录路径
     */
    protected final String buildUniqueDir(Long appId){
        if(appId == null){
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"应用id不可为空");
        }
        String codeType = getCodeType().getValue();
        String uniqueDirName = StrUtil.format("{}_{}",codeType,appId);
        String dirPath = FILE_SAVE_ROOT_DIR+File.separator + uniqueDirName;
        FileUtil.mkdir(dirPath);
        return dirPath;
    }

    /**
     * 保存单个文件
     * @param dirPath 保存路径
     * @param filename 保存文件名
     * @param content 保存内容
     */
    protected final void writeToFile(String dirPath,String filename,String content){
        if(StrUtil.isNotBlank(content)){
            String filePath = dirPath + File.separator + filename;
            FileUtil.writeString(content,filePath, StandardCharsets.UTF_8);
        }
    }

    /**
     * 获取代码类型（由子类实现）
     * @return 代码生成类型
     */
    protected abstract CodeGenTypeEnum getCodeType();


    /**
     * 保存文件的具体实现（由子类实现）
     * @param result 代码结果对象
     * @param baseDirPath 基础目标路径
     */
    protected abstract void saveFiles(T result, String baseDirPath);

}
