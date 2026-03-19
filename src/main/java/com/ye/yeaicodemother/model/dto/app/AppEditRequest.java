package com.ye.yeaicodemother.model.dto.app;

import lombok.Data;

import java.io.Serializable;

/**
 * 编辑应用请求（用户）
 *
 * @author <a href="https://github.com/yyffyyq">代码制造者yfy</a>
 */
@Data
public class AppEditRequest implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * 应用名称
     */
    private String appName;

    /**
     * 应用封面
     */
    private String cover;
    /**
     * 优先级
     */
    private Integer priority;

    // 如果后续允许普通用户修改其他信息，可在此添加对应字段

    private static final long serialVersionUID = 1L;
}
