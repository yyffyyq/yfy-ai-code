package com.ye.yeaicodemother.model.dto.app;

import lombok.Data;

import java.io.Serializable;

/**
 * APP应用部署请求
 */
@Data
public class AppDeployRequest implements Serializable {
    /**
     * 应用id
     */
    private Long appId;

    private static final long serialVersionUID = 1L;
}
