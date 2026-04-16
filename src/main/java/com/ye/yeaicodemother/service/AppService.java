package com.ye.yeaicodemother.service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.service.IService;
import com.ye.yeaicodemother.model.dto.app.AppQueryRequest;
import com.ye.yeaicodemother.model.entity.App;
import com.ye.yeaicodemother.model.entity.User;
import com.ye.yeaicodemother.model.vo.AppVO;
import jakarta.servlet.http.HttpServletRequest;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 应用 服务层。
 *
 * @author <a href="https://github.com/yyffyyq">代码制造者yfy</a>
 */
public interface AppService extends IService<App> {


    /**
     * 校验数据
     *
     * @param app
     * @param add
     */
    void validApp(App app, boolean add);

    /**
     * 根据查询条件构造数据查询参数
     *
     * @param appQueryRequest
     * @return
     */
    QueryWrapper getQueryWrapper(AppQueryRequest appQueryRequest);

    /**
     * 获取应用封装
     *
     * @param app
     * @param request
     * @return
     */
    AppVO getAppVO(App app, HttpServletRequest request);

    /**
     * 分页获取应用封装
     *
     * @param appPage
     * @param request
     * @return
     */
    Page<AppVO> getAppVOPage(Page<App> appPage, HttpServletRequest request);

    /**
     * 封装应用信息作为返回值
     * @param appList
     * @return
     */
    List<AppVO> getAppVOList(List<App> appList);

    /// ===================================模型生成相关代码部分

    /**
     * 模型生成代码部分
     * 函数实现部分，用的是去调用门面让模型生成代码
     * @param appId 应用id
     * @param message 提示词prompt
     * @param loginUser 登录用户信息
     * @return 流式返回
     */
    Flux<String> chatToGenCode(Long appId, String message, User loginUser);

    /**
     * 应用部署
     * @param appId 应用id
     * @param loginUser 用户id
     * @return String
     */
    public String deloyApp(Long appId, User loginUser);




}
