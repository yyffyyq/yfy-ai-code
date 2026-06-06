package com.ye.yeaicodemother.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.ye.yeaicodemother.constant.AppConstant;
import com.ye.yeaicodemother.core.AiCodeGeneratorFacade;
import com.ye.yeaicodemother.core.parser.CodeParserExecutor;
import com.ye.yeaicodemother.core.saver.CodeFileSaverExecutor;
import com.ye.yeaicodemother.exception.BusinessException;
import com.ye.yeaicodemother.exception.ErrorCode;
import com.ye.yeaicodemother.exception.ThrowUtils;
import com.ye.yeaicodemother.mapper.AppMapper;
import com.ye.yeaicodemother.model.dto.app.AppQueryRequest;
import com.ye.yeaicodemother.model.entity.App;
import com.ye.yeaicodemother.model.entity.User;
import com.ye.yeaicodemother.model.enums.ChatHistoryMessageTypeEnum;
import com.ye.yeaicodemother.model.enums.CodeGenTypeEnum;
import com.ye.yeaicodemother.model.vo.AppVO;
import com.ye.yeaicodemother.model.vo.UserVO;
import com.ye.yeaicodemother.service.AppService;
import com.ye.yeaicodemother.service.ChatHistoryService;
import com.ye.yeaicodemother.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.View;
import reactor.core.publisher.Flux;

import java.io.File;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static reactor.netty.http.HttpConnectionLiveness.log;

/**
 * 应用 服务实现层。
 *
 * @author <a href="https://github.com/yyffyyq">代码制造者yfy</a>
 */
@Service
@Slf4j
public class AppServiceImpl extends ServiceImpl<AppMapper, App> implements AppService {

    @Resource
    private UserService userService;


    @Resource
    private AiCodeGeneratorFacade aiCodeGeneratorFacade;
    @Autowired
    private ChatHistoryService chatHistoryService;
    @Autowired
    private View error;

    @Override
    public void validApp(App app, boolean add) {
        if (app == null) {
            ThrowUtils.throwIf(true, ErrorCode.PARAMS_ERROR);
        }
        String appName = app.getAppName();
        String initPrompt = app.getInitPrompt();
        
        // 创建时，必须指定名称和初始prompt
        if (add) {
            ThrowUtils.throwIf(StringUtils.isAnyBlank(appName, initPrompt), ErrorCode.PARAMS_ERROR, "名称或初始条件不能为空");
        }
        // 不能包含非法字符等简单校验，或者是名称过长校验可以放在这里
        if (StringUtils.isNotBlank(appName) && appName.length() > 80) {
            ThrowUtils.throwIf(true, ErrorCode.PARAMS_ERROR, "应用名称过长");
        }
    }

    @Override
    public QueryWrapper getQueryWrapper(AppQueryRequest appQueryRequest) {
        if (appQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请求参数为空");
        }
        Long id = appQueryRequest.getId();
        String appName = appQueryRequest.getAppName();
        String cover = appQueryRequest.getCover();
        String initPrompt = appQueryRequest.getInitPrompt();
        String codeGenType = appQueryRequest.getCodeGenType();
        String deployKey = appQueryRequest.getDeployKey();
        Integer priority = appQueryRequest.getPriority();
        Long userId = appQueryRequest.getUserId();
        String sortField = appQueryRequest.getSortField();
        String sortOrder = appQueryRequest.getSortOrder();
        return QueryWrapper.create()
                // 只有当 id > 0 时才拼接 id 条件
                .eq("id", id, id != null && id > 0)
                // 只有当 appName 不为空字符串时才拼接
                .like( "appName", appName,StringUtils.isNotBlank(appName))
                .like( "cover", cover,StringUtils.isNotBlank(cover))
                .like( "initPrompt", initPrompt,StringUtils.isNotBlank(initPrompt))
                .eq( "codeGenType", codeGenType,StringUtils.isNotBlank(codeGenType))
                .eq("deployKey", deployKey,StringUtils.isNotBlank(deployKey))
                // 只有 priority 不为 null 且不是默认值 0 时才拼接
                .eq( "priority", priority,priority != null && priority > 0)
                // 只有 userId 有效时才拼接
                .eq( "userId", userId,userId != null && userId > 0);
                // 只有 sortField 不为空时才排序，防止 SQL 语法错误
                // todo 这个排序后面再修复
//               .orderBy(StringUtils.isNotBlank(sortField),sortField, "ascend".equals(sortOrder));
    }


    @Override
    public AppVO getAppVO(App app, HttpServletRequest request) {
        /// 静态封装
        AppVO appVO = AppVO.objToVo(app);
        // 关联查询用户信息
        Long userId = app.getUserId();
        User user = null;
        if (userId != null) {
            user = userService.getById(userId);
            UserVO userVO = userService.getUserVo(user);
            appVO.setUser(userVO);
        }
        return appVO;
    }

    @Override
    public Page<AppVO> getAppVOPage(Page<App> appPage, HttpServletRequest request) {
        List<App> appList = appPage.getRecords();
        Page<AppVO> appVOPage = new Page<>(appPage.getPageNumber(), appPage.getPageSize(), appPage.getTotalRow());
        if (CollUtil.isEmpty(appList)) {
            return appVOPage;
        }
        // 关联查询用户信息
        Set<Long> userIdSet = appList.stream().map(App::getUserId).collect(Collectors.toSet());
        Map<Long, List<User>> userIdUserListMap = userService.queryChain()
                .in("id", userIdSet).list().stream()
                .collect(Collectors.groupingBy(User::getId));

        List<AppVO> appVOList = appList.stream().map(app -> {
            AppVO appVO = AppVO.objToVo(app);
            Long userId = app.getUserId();
            User user = null;
            if (userIdUserListMap.containsKey(userId)) {
                user = userIdUserListMap.get(userId).get(0);
            }
            appVO.setUser(userService.getUserVo(user));
            return appVO;
        }).collect(Collectors.toList());
        appVOPage.setRecords(appVOList);
        return appVOPage;
    }

    /**
     * 分页查询获取封装用户列表信息
     * @param appLIst
     * @return 分页封装用户信息列表
     */
    @Override
    public List<AppVO> getAppVOList(List<App> appLIst) {
        if(CollUtil.isEmpty(appLIst)) {
            return new ArrayList<>();
        }
        // 获取并收集用户id成用户id列表
        Set<Long> userIds = appLIst.stream()
                .map(App::getUserId)
                .collect(Collectors.toSet());
        // 这里创建地图map类型，这里放入用户id对应的用户信息，避免了同一个用户id多次查询数据库
        Map<Long,UserVO> userVOMap = userService.listByIds(userIds).stream()
                // todo下面这个代码蛮常见的，需要学会
                .collect(Collectors.toMap(User::getId,userService::getUserVo));

        return appLIst.stream().map(app ->{
            AppVO appVO = AppVO.objToVo(app);
            UserVO userVO = userVOMap.get(app.getUserId());
            appVO.setUser(userVO);
            return appVO;
        }).collect(Collectors.toList());
    }

    /**
     * 调用门面使用模型生成代码
     * @param appId 应用id
     * @param message 提示词prompt
     * @param loginUser 登录用户信息
     * @return
     */
    @Override
    public Flux<String> chatToGenCode(Long appId, String message, User loginUser) {
        // 1.先判断应用id、提示词、用户信息是否为空
        ThrowUtils.throwIf(appId==null||appId<=0,ErrorCode.PARAMS_ERROR,"应用Id为空");
        ThrowUtils.throwIf(message==null,ErrorCode.PARAMS_ERROR,"提示词空的，你问啥呢？");
        ThrowUtils.throwIf(loginUser==null,ErrorCode.PARAMS_ERROR,"没有用户在用你怎么进来的？");
        App app =  this.getById(appId);
        ThrowUtils.throwIf(app==null,ErrorCode.PARAMS_ERROR,"回去看看应用是否存在吧");

        // 2.验证生成代码者是不是这个应用的创造者
        if(!loginUser.getId().equals(app.getUserId())){
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 3.拿到代码类型
        String codeGenType = app.getCodeGenType();
        // 4.通过获取到的类型拿到枚举类里
        CodeGenTypeEnum codeGenTypeEnum = CodeGenTypeEnum.getEnumByValue(codeGenType);
        if(codeGenTypeEnum==null){
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 5.调用模型生成代码前，先存入用户消息在数据库中
        chatHistoryService.addChatMessage(appId,message,ChatHistoryMessageTypeEnum.USER.getValue(), loginUser.getId());

        // 6.调用模型生成代码,收集生成的代码
        Flux<String> contentFlux =  aiCodeGeneratorFacade.generatorAndSaveCodeStream(message, codeGenTypeEnum,appId);

        // 7. 收集AI生成响应内容，并且在完成保存记录到对话历史中
        //定义一个字符串拼接器，用于当流式传输返回所有的代码之后，再保存
        StringBuilder aiResponseBuilder = new StringBuilder();
        return contentFlux.map(chunk -> {
            //实时收集代码片段
            aiResponseBuilder.append(chunk);
            return chunk;
        }).doOnComplete(()->{
            // 收集完整ai生成响应内容后存入数据库中
            String aiResponse = aiResponseBuilder.toString();
            chatHistoryService.addChatMessage(appId,aiResponse, ChatHistoryMessageTypeEnum.AI.getValue(),loginUser.getId());
        }).doOnError(error ->{
            // 即使回复失败，也需要把失败内容存入数据库中，保持对话的完整性
            String errorResponse = "AI回复失败，失败回复内容："+error.getMessage();
            chatHistoryService.addChatMessage(appId,errorResponse, ChatHistoryMessageTypeEnum.AI.getValue(),loginUser.getId());

        });
    }

    /**
     * 应用部署
     * @param appId 应用id
     * @param loginUser 用户id
     * @return
     */
    @Override
    public String deloyApp(Long appId, User loginUser) {

        // 1. 判断传入的值是否为空
        ThrowUtils.throwIf(appId == null || appId<=0,ErrorCode.PARAMS_ERROR,"应用id为空");
        ThrowUtils.throwIf(loginUser == null ,ErrorCode.PARAMS_ERROR,"请求用户id为空");

        // 2. 查询应用信息
        App app = this.getById(appId);
        ThrowUtils.throwIf(app == null,ErrorCode.NOT_FOUND_ERROR,"没有这个应用信息");

        // 3. 查询用户权限
        if(!app.getUserId().equals(loginUser.getId())){
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR,"无权限部署该应用");
        }

        // 4. 检查deloyKey看看是否已经部署过了
        String deloyKey = app.getDeployKey();
        // 如果没有查询到deloyKey就生成一个6位的Key（大小写字母+数字）
        if(StrUtil.isBlank(deloyKey)){
            deloyKey = RandomUtil.randomString(6);
        }

        // 5. 获取生成代码类型，构造原本的访问的路径(原本路径访问的url组成为：codeGenType+应用id)
        String codeGenType = app.getCodeGenType();
        String sourceDirName = codeGenType + "_" + appId;
        String sourceDirPath = AppConstant.CODE_OUTPUT_ROOT_DIR + File.separator + sourceDirName;

        // 6. 检查原目录下文件是否存在,或者是不是文件类型
        File sourceDir = new File(sourceDirPath);
        if(!sourceDir.exists() || !sourceDir.isDirectory()){
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,"应用不存在，请先生成代码");
        }

        // 7. 创建部署应用路径，并将原本的应用移动复制到部署目录下
        String deloyDirPath = AppConstant.CODE_DEPLOY_ROOT_DIR + File.separator + deloyKey;
        try{
            FileUtil.copyContent(sourceDir,new File(deloyDirPath),true);
        }catch (Exception e){
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,"部署失败，报错信息为："+e.getMessage());
        }

        // 8. 更新数据库信息，更新部署路径和部署时间还有deloyKey
        App updateApp = new App();
        updateApp.setId(appId);
        updateApp.setDeployKey(deloyKey);
        updateApp.setUpdateTime(LocalDateTime.now());
        boolean updateResult = this.updateById(updateApp);
        ThrowUtils.throwIf(!updateResult,ErrorCode.OPERATION_ERROR,"更新应用部署数据库信息失败");

        // 9. 返回可以访问的url
        return String.format("%s/%s",AppConstant.CODE_DEPLOY_HOST,deloyKey);
    }

    /**
     * 删除应用是关联删除对话历史
     * @param id
     * @return
     */
    // 这里是对已有方法覆盖，在但是在方法内也是可以调用父类方法
    @Override
    public boolean removeById(Serializable id) {
        if (id == null) {
            return false;
        }
        long appId = Long.parseLong(id.toString());
        if (appId <= 0) {
            return false;
        }
        // 先删除关联对话历史
        try {
            chatHistoryService.deleteByAppId(appId);
        } catch (Exception e) {
            log.error("删除应用关联对话历史失败："+e.getMessage());
        }
        // 删除应用
        // 调用父类删除removeById
        return super.removeById(id);
    }
}
