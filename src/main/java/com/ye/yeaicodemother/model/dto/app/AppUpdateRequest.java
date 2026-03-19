package com.ye.yeaicodemother.model.dto.app;

import lombok.Data;

import java.io.Serializable;

/**
 * 更新应用请求（管理员）
 *
 * @author <a href="https://github.com/yyffyyq">代码制造者yfy</a>
 */
@Data
public class AppUpdateRequest implements Serializable {

    /// 用户更新应用信息，需要校验用户权限，确保只有只能修改自己的应用
    /**
     * id
     */
    private Long id;

    /**
     * 应用名称
     */
    private String appName;

    private static final long serialVersionUID = 1L;
}
