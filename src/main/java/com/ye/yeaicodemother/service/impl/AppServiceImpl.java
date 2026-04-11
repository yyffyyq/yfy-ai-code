package com.ye.yeaicodemother.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.ye.yeaicodemother.core.AiCodeGeneratorFacade;
import com.ye.yeaicodemother.exception.BusinessException;
import com.ye.yeaicodemother.exception.ErrorCode;
import com.ye.yeaicodemother.exception.ThrowUtils;
import com.ye.yeaicodemother.mapper.AppMapper;
import com.ye.yeaicodemother.model.dto.app.AppQueryRequest;
import com.ye.yeaicodemother.model.entity.App;
import com.ye.yeaicodemother.model.entity.User;
import com.ye.yeaicodemother.model.enums.CodeGenTypeEnum;
import com.ye.yeaicodemother.model.vo.AppVO;
import com.ye.yeaicodemother.model.vo.UserVO;
import com.ye.yeaicodemother.service.AppService;
import com.ye.yeaicodemother.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 应用 服务实现层。
 *
 * @author <a href="https://github.com/yyffyyq">代码制造者yfy</a>
 */
@Service
public class AppServiceImpl extends ServiceImpl<AppMapper, App> implements AppService {

    @Resource
    private UserService userService;


    @Resource
    private AiCodeGeneratorFacade aiCodeGeneratorFacade;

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
        /// 先判断应用id、提示词、用户信息是否为空
        ThrowUtils.throwIf(appId==null||appId<=0,ErrorCode.PARAMS_ERROR,"应用Id为空");
        ThrowUtils.throwIf(message==null,ErrorCode.PARAMS_ERROR,"提示词空的，你问啥呢？");
        ThrowUtils.throwIf(loginUser==null,ErrorCode.PARAMS_ERROR,"没有用户在用你怎么进来的？");
        App app =  this.getById(appId);
        ThrowUtils.throwIf(app==null,ErrorCode.PARAMS_ERROR,"回去看看应用是否存在吧");

        /// 验证生成代码者是不是这个应用的创造者
        if(!loginUser.getId().equals(app.getUserId())){
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 拿到代码类型
        String codeGenType = app.getCodeGenType();
        // 通过获取到的类型拿到枚举类里
        CodeGenTypeEnum codeGenTypeEnum = CodeGenTypeEnum.getEnumByValue(codeGenType);
        if(codeGenTypeEnum==null){
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 调用模型生成代码
        //Flux<String> codeSteam =  aiCodeGeneratorFacade.generatorAndSaveCodeStream("生成一个登...", CodeGenTypeEnum.MULTI_FILE,2L);
        Flux<String> codeStream =  aiCodeGeneratorFacade.generatorAndSaveCodeStream(message, codeGenTypeEnum,appId);

        return codeStream;
    }
}
