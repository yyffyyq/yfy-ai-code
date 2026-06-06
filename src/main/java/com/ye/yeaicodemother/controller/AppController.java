package com.ye.yeaicodemother.controller;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.ye.yeaicodemother.annotation.AuthCheck;
import com.ye.yeaicodemother.common.BaseResponse;
import com.ye.yeaicodemother.common.DeleteRequest;
import com.ye.yeaicodemother.constant.AppConstant;
import com.ye.yeaicodemother.exception.ErrorCode;
import com.ye.yeaicodemother.common.ResultUtils;
import com.ye.yeaicodemother.constant.UserConstant;
import com.ye.yeaicodemother.exception.BusinessException;
import com.ye.yeaicodemother.exception.ThrowUtils;
import com.ye.yeaicodemother.model.dto.app.*;
import com.ye.yeaicodemother.model.entity.App;
import com.ye.yeaicodemother.model.entity.User;
import com.ye.yeaicodemother.model.enums.CodeGenTypeEnum;
import com.ye.yeaicodemother.model.vo.AppVO;
import com.ye.yeaicodemother.service.AppService;
import com.ye.yeaicodemother.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;

import org.springframework.http.MediaType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Random;

/**
 * 应用 接口（Controller）
 *
 * @author <a href="https://github.com/yyffyyq">代码制造者yfy</a>
 */
@RestController
@RequestMapping("/app")
@Slf4j
public class AppController {

    @Resource
    private AppService appService;

    @Resource
    private UserService userService;

    /**
     * 应用部署接口
     * @param appDeployRequest 应用部署请求
     * @param request http请求
     * @return 返回部署后的URL
     */
    @PostMapping("/deploy")
    @Operation(summary = "应用部署接口", description = "用于生成后的应用进行部署")
    public BaseResponse<String> deloyApp(@RequestBody AppDeployRequest appDeployRequest, HttpServletRequest request) {
        // 1. 判断输入请求是否为空
        ThrowUtils.throwIf(appDeployRequest == null || request == null,ErrorCode.PARAMS_ERROR,"部署应用请求参数为空");

        // 2. 获取appId
        Long appId = appDeployRequest.getAppId();

        // 3. 获取当前登录对象信息
        User user = userService.getLoginUser(request);

        // 4. 调用服务进行部署
        String deployUrl = appService.deloyApp(appId, user);

        // 5. 返回请求结果
        return ResultUtils.success(deployUrl);
    }

    /**
     * 调用模型对应用进行生成
     * @param appId 应用id
     * @param usermessage 应用生成提示词
     * @param request http请求
     * @return 流式返回
     */
    @GetMapping(value = "/chat/generate/code",
         produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "应用生成接口请求", description = "创建应用之后使用该接口调用模型生成应用")
    public Flux<ServerSentEvent<String>> chatToGenerate(@RequestParam Long appId,
                                           @RequestParam String usermessage,
                                           HttpServletRequest request) {
        // 校验输入数据
        ThrowUtils.throwIf(appId == null || appId < 0 , ErrorCode.PARAMS_ERROR,"应用Id不合规");
        ThrowUtils.throwIf(usermessage==null,ErrorCode.PARAMS_ERROR,"提示词内容不可为空");

        // 获取用户登录id
        User loginUser = userService.getLoginUser(request);

        // 调用模型并返回数据 （SSE 流式返回）
        //todo 这一块有问题，调用返回的是单文件html的格式返回的
        // 回答: 这里的值传入是对的，在生成代码的时候，模型产生了幻觉，导致了没有生成三个文件(html、css、js)，已经通过修改提示词的方法实现正确效果了
        Flux<String> contentFlux = appService.chatToGenCode(appId, usermessage, loginUser);
        // 使用map对每一个数据进行包装
        return contentFlux.map(
                chunck ->{
                    Map<String,String> warpper = Map.of("d",chunck);
                    String jsonDate = JSONUtil.toJsonStr(warpper);
                    System.out.println(jsonDate);
                    return ServerSentEvent
                            .<String>builder()
                            .data(jsonDate)
                            .build();
                })
                .concatWith(Mono.just(
                        // 发送结束事件
                        ServerSentEvent.<String>builder()
                                .event("done")
                                .data("")
                                .build()
                ));
    }



    // region 用户操作

    /**
     * 创建应用
     *
     * @param appAddRequest
     * 这个传入的值为，用户初始提示词
     * @param request
     * @return
     */
    @PostMapping("/add")
    @Operation(summary = "用户创建应用",description = "用于用户创建应用")
    public BaseResponse<Long> addApp(@RequestBody AppAddRequest appAddRequest, HttpServletRequest request) {
        /// 校验传入请求是否为空
        ThrowUtils.throwIf(appAddRequest == null,ErrorCode.PARAMS_ERROR);
        /// 校验用户输入提示词
        String initPrompt = appAddRequest.getInitPrompt();
        ThrowUtils.throwIf(StrUtil.isBlank(initPrompt),ErrorCode.PARAMS_ERROR,"初始化prompt不可为空");

        /// 构造入库对象
        App app = new App();
        /// 将请求中初始提示词赋值给app对象
        BeanUtil.copyProperties(appAddRequest, app);
        
        /// 获取当前登录用户，并传入创建者userid
        app.setUserId(userService.getLoginUser(request).getId());
        /// 设置应用名字初始为提示词前12个字
        app.setAppName(initPrompt.substring(0,Math.min(initPrompt.length(),12)));
        /// todo 后续需要修改成多文件或者单文件
        /// 先暂时设置为多文件存储
        app.setCodeGenType(CodeGenTypeEnum.MULTI_FILE.getValue());
        app.setCover("https://picsum.photos/"+ RandomUtil.randomInt(200,500) + "/"+RandomUtil.randomInt(200,500));
        /// 插入数据库
        boolean result = appService.save(app);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        
        return ResultUtils.success(app.getId());
    }
    /**
     * 更新应用（用户只能修改更新自己的应用名字）
     *
     * @param appUpdateRequest 更新请求
     * @return  返回更新结果
     */
    @PostMapping("/update")
    @Operation(summary = "用户更新应用",description = "用于用户更新应用")
    public BaseResponse<Boolean> updateApp(@RequestBody AppUpdateRequest appUpdateRequest ,HttpServletRequest request) {
        if (appUpdateRequest == null || appUpdateRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        /// 获取用户登录信息
        User loginUser = userService.getLoginUser(request);
        /// 获取修改应用id
        long id = appUpdateRequest.getId();
        /// 判断应用是否存在
        App oldApp = appService.getById(id);
        /// 判断
        ThrowUtils.throwIf(oldApp == null, ErrorCode.NOT_FOUND_ERROR);
        /// 判断仅本人可以更新
        if(!oldApp.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        App app = new App();
        BeanUtil.copyProperties(appUpdateRequest, app);
        app.setId(id);
        app.setAppName(appUpdateRequest.getAppName());
        /// 设置更新时间
        app.setEditTime(LocalDateTime.now());
        boolean result = appService.updateById(app);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);

        return ResultUtils.success(true);
    }
    /**
     * 删除我的应用（或管理员可删除任意应用）
     *
     * @param deleteRequest
     * @param request
     * @return
     */
    @PostMapping("/delete")
    @Operation(summary = "用户删除应用",description = "用于用户删除应用，只能删除自己创建的")
    public BaseResponse<Boolean> deleteApp(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User user = userService.getLoginUser(request);
        long id = deleteRequest.getId();
        
        // 判断是否存在
        App oldApp = appService.getById(id);
        ThrowUtils.throwIf(oldApp == null, ErrorCode.NOT_FOUND_ERROR);
        
        // 仅本人或管理员可删除
        if (!oldApp.getUserId().equals(user.getId()) && !userService.getLoginUserVO(user).getUserRole().equals(UserConstant.ADMIN_ROLE)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        
        boolean b = appService.removeById(id);
        return ResultUtils.success(b);
    }

    /**
     * 用户编辑（修改自己的应用，只支持修改应用名称等部分字段在参数中体现）
     *
     * @param appEditRequest
     * @param request
     * @return
     */
    @PostMapping("/edit")
    @Operation(summary = "编辑（没用）",description = "用于用户创建应用")
    public BaseResponse<Boolean> editApp(@RequestBody AppEditRequest appEditRequest, HttpServletRequest request) {
        if (appEditRequest == null || appEditRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        App app = new App();
        BeanUtil.copyProperties(appEditRequest, app);
        // 参数校验
        appService.validApp(app, false);

        User loginUser = userService.getLoginUser(request);
        long id = appEditRequest.getId();
        
        // 判断是否存在
        App oldApp = appService.getById(id);
        ThrowUtils.throwIf(oldApp == null, ErrorCode.NOT_FOUND_ERROR);
        
        // 仅本人可编辑
        if (!oldApp.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        
        boolean result = appService.updateById(app);
        return ResultUtils.success(result);
    }

    /**
     * 【用户】根据 id 获取应用详情包装类
     *
     * @param id
     * @param request
     * @return
     */
    @GetMapping("/get/vo")
    @Operation(summary = "查询应用详情",description = "用于用户查询应用详情")
    public BaseResponse<AppVO> getAppVOById(long id, HttpServletRequest request) {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        /// 获取并判断通过应用id
        App app = appService.getById(id);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR);
        /// 获取返回封装类（抱愧用户信息）
        return ResultUtils.success(appService.getAppVO(app, request));
    }

    /**
     * 分页获取精选的应用列表
     *
     * @param appQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/good/list/page/vo")
    @Operation(summary = "用户分页查询精选应用",description = "用于用户分页查询精选应用")
    public BaseResponse<Page<AppVO>> listAppVOByPage(@RequestBody AppQueryRequest appQueryRequest,
            HttpServletRequest request) {
        ThrowUtils.throwIf(appQueryRequest == null, ErrorCode.PARAMS_ERROR);
        long pageCurrent = appQueryRequest.getPageNum();
        long pageSize = appQueryRequest.getPageSize();
        // 限制爬虫或随意查询大量数据（每页最多 20 个）
        ThrowUtils.throwIf(pageSize > 20, ErrorCode.PARAMS_ERROR);
        /// 查询精品应用
        appQueryRequest.setPriority(AppConstant.GOOD_APP_PRIORITY);
        QueryWrapper queryWrapper = appService.getQueryWrapper(appQueryRequest);
        /// 分页查询
        Page<App> appPage = appService.page(Page.of(pageCurrent,pageSize),queryWrapper);
        /// 数据封装
        Page<AppVO> appVOPage = new Page<>(pageCurrent,pageSize,appPage.getTotalRow());
        List<AppVO> appVOList = appService.getAppVOList(appPage.getRecords());

        appVOPage.setRecords(appVOList);

        return ResultUtils.success(appVOPage);
    }

    /**
     * 分页获取自己的应用的封装列表
     *
     * @param appQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/my/list/page/vo")
    @Operation(summary = "用户分页查询自己应用",description = "用于用户分页查询自己应用")
    public BaseResponse<Page<AppVO>> listMyAppVOByPage(@RequestBody AppQueryRequest appQueryRequest,
            HttpServletRequest request) {
        if (appQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User loginUser = userService.getLoginUser(request);
        long Pagesize = appQueryRequest.getPageSize();
        // 限制数量，每页最多 20 个
        ThrowUtils.throwIf(Pagesize > 20, ErrorCode.PARAMS_ERROR,"最大查询20个应用");
        appQueryRequest.setUserId(loginUser.getId());
        long currentPageNum = appQueryRequest.getPageNum();
        /// appService.getQueryWrapper(appQueryRequest)只查询当前用户的应用
        Page<App> appPage = appService.page(new Page<>(currentPageNum, Pagesize),
                appService.getQueryWrapper(appQueryRequest));
        /// 数据封装
        Page<AppVO> appVOPage = new Page<>(currentPageNum, Pagesize,appPage.getTotalRow());
        // todo 看一下getRecords里面的内容是什么
        List<AppVO> appVOList = appService.getAppVOList(appPage.getRecords());
        appVOPage.setRecords(appVOList);
        return ResultUtils.success(appVOPage);
    }

    // endregion
/// ==================================管理员操作===========================
    // region 管理员操作

    /**
     * 【管理员】根据 id 删除任意应用 (兼容在前面的 /delete 中实现了，为了单独提供可只留一个，或复用统一逻辑。)
     * 前面的 /delete 已经支持管理员删除。这里为显式标记管理员专用接口演示。
     *
     * @param deleteRequest
     * @return
     */
    @PostMapping("/admin/delete")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @Operation(summary = "管理员删除应用",description = "管理员通过应用id删除应用")
    public BaseResponse<Boolean> adminDeleteApp(@RequestBody DeleteRequest deleteRequest) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        long id = deleteRequest.getId();
        // 判断是否存在
        App app = appService.getById(id);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR);
        boolean b = appService.removeById(id);
        return ResultUtils.success(b);
    }


    @PostMapping("/admin/update")
    @AuthCheck(mustRole =  UserConstant.ADMIN_ROLE)
    @Operation(summary = "管理员修改应用",description = "管理员修改应用")
    public BaseResponse<Boolean> adminUpdateApp(@RequestBody AppEditRequest appEditRequest,
                                                HttpServletRequest request) {
        if(appEditRequest == null || appEditRequest.getId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        long id = appEditRequest.getId();
        /// 判断是否存在这个id
        App oldApp=appService.getById(id);
        ThrowUtils.throwIf(oldApp == null, ErrorCode.NOT_FOUND_ERROR);
        App app = new App();
        BeanUtil.copyProperties(appEditRequest, app);
        /// 设置编辑时间
        app.setEditTime(LocalDateTime.now());
        boolean result = appService.updateById(app);
        ThrowUtils.throwIf(result==false, ErrorCode.OPERATION_ERROR);
        return  ResultUtils.success(result);
    }


    /**
     * 【管理员】根据 id 获取完整的应用详情
     *
     * @param id
     * @return
     */
    @GetMapping("/admin/get/vo")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @Operation(summary = "管理员查询应用",description = "管理员查询完整应用信息")
    public BaseResponse<AppVO> getAppById(long id,HttpServletRequest request) {
        if (id <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        App app = appService.getById(id);
        if (app == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR);
        }
        return ResultUtils.success(appService.getAppVO(app,request));
    }

    /**
     * 分页获取应用列表（仅管理员可查询所有数据，且每页数量不限）
     *
     * @param appQueryRequest
     * @return
     */
    @PostMapping("/admin/list/page/vo")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @Operation(summary = "管理员分页查询应用",description = "管理员分页查询应用，不限制20个大小")
    public BaseResponse<Page<App>> listAppByPage(@RequestBody AppQueryRequest appQueryRequest) {
        /// 空值判断
        ThrowUtils.throwIf(appQueryRequest == null, ErrorCode.PARAMS_ERROR);
        long pageCurrent = appQueryRequest.getPageNum();
        long pageSize = appQueryRequest.getPageSize();
        /// 创建查询
        QueryWrapper queryWrapper = appService.getQueryWrapper(appQueryRequest);
        Page<App> appPage = appService.page(Page.of(pageCurrent, pageSize), queryWrapper);
        /// 数据封装
        Page<AppVO> appVOPage = new Page<>(pageCurrent,pageSize,appPage.getTotalRow());
        List<AppVO> appVOList = appService.getAppVOList(appPage.getRecords());
        appVOPage.setRecords(appVOList);
        return ResultUtils.success(appPage);
    }

    // endregion
}
