package com.qidiangk.smart.aster.service.impl;

import cn.hutool.core.exceptions.ExceptionUtil;
import com.mybatisflex.core.update.UpdateWrapper;
import com.qidiangk.smart.aster.constants.VariableNameEnum;
import com.qidiangk.smart.aster.dbs.dao.agent.CallAgentDao;
import com.qidiangk.smart.aster.dbs.dao.variable.CallVariableDao;
import com.qidiangk.smart.aster.dbs.dao.variable.mapper.VariableMapper;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentDO;
import com.qidiangk.smart.aster.dbs.entity.variable.VariableDO;
import com.qidiangk.smart.aster.pojo.dto.VariableInfoDTO;
import com.qidiangk.smart.aster.pojo.vo.variable.VariableListVO;
import com.qidiangk.smart.aster.pojo.vo.variable.VariableSelectVO;
import com.qidiangk.smart.aster.service.IVariableService;
import com.qidiangk.smart.aster.utils.VariableUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.asterisk.agi.fastagi.support.AgiSupport;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.constants.StringPool;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.ChainMap;
import top.jpower.core.util.utils.Fc;
import top.jpower.core.util.utils.StringUtil;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import java.util.stream.Stream;


/**
 * 智能体变量 Service 实现
 *
 * @author mr.g
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VariableServiceImpl extends BaseServiceImpl<VariableMapper, VariableDO> implements IVariableService {

    private final CallVariableDao callVariableDao;
    private final CallAgentDao agentDao;

    private static final List<Map<String, String>> BASE_OPTIONS = List.of(
            ChainMap.<String, String>create().put("label", "用户号码").put("value", "phone").map(),
            ChainMap.<String, String>create().put("label", "呼叫类型").put("value", "callType").map(),
            ChainMap.<String, String>create().put("label", "通话ID").put("value", "callId").map(),
            ChainMap.<String, String>create().put("label", "智能体ID").put("value", "agentId").map()
            );

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleStatus(Long id, Boolean enabled) {
        VariableDO variable = getById(id);
        JpowerAssert.notNull(variable, JpowerError.NotFind, "变量");
        return callVariableDao.update(UpdateWrapper.of(VariableDO.class)
                        .set(VariableDO::getStatus, enabled).toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(VariableDO::getId, id));
    }

    @Override
    public Pg<VariableListVO> page(Map<String, Object> map) {
        return callVariableDao.pageListVO(map);
    }

    @Override
    public List<VariableSelectVO> dropdown() {
        return callVariableDao.selectByEnable();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setVariableInfo(Long id, List<VariableInfoDTO> variableInfo) {
        VariableDO variable = getById(id);
        JpowerAssert.notNull(variable, JpowerError.NotFind, "变量");
        return callVariableDao.update(UpdateWrapper.of(VariableDO.class)
                        .set(VariableDO::getVariableInfo, variableInfo).toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(VariableDO::getId, id));
    }

    private Set<String> getAgentVariableIds(AgentDO agent) {
        return Stream.of(StringUtil.subBetweenAll(agent.getInstructions(), "${", "}"),
                        StringUtil.subBetweenAll(agent.getGreeting(), "${", "}"),
                        StringUtil.subBetweenAll(agent.getIdleHangupText(), "${", "}"))
                .flatMap(Stream::of).filter(Fc::isNotBlank).map(placeholder -> {
                    return StringUtil.split(placeholder, StringPool.DOT).get(0);
                }).collect(Collectors.toSet());
    }

    @Override
    public Map<String, Object> getBaseVariables(AgiSupport support) {
        return ChainMap.<String, Object>create()
                .put("phone", support.getPhone())
                .put("callId", support.getUniqueId())
                .put("agentId", support.getVariable(VariableNameEnum.AGENT_ID.getName()))
                .put("callType", Fc.toInt(support.getCallType()))
                .build();
    }

    @Override
    public List<Map<String, String>> getBaseVariablesList() {
        return BASE_OPTIONS;
    }


    @Override
    public Map<String, Object> resolve(AgentDO agent, AgiSupport support) {
        Set<String> variableIds = getAgentVariableIds(agent);

        // 内置占位符仅保留有值的，ConcurrentHashMap 不支持 null
        Map<String, Object> result = new ConcurrentHashMap<>(getBaseVariables(support));

        if (Fc.isEmpty(variableIds)) {
            return result;
        }

        List<VariableDO> variables = callVariableDao.listByIds(variableIds);


        if (Fc.isEmpty(variables)) {
            return result;
        }

        List<CompletableFuture<Map<String, Object>>> futures = variables.stream()
                .map(variable -> CompletableFuture.supplyAsync(() -> VariableUtil.fetchVariable(variable, result))
                        .orTimeout(VariableUtil.HTTP_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                        .exceptionally(ex -> {
                            if (ex instanceof TimeoutException) {
                                log.warn("[Variable] 第三方接口请求超时, 变量={}", variable.getName());
                            } else {
                                log.error("[Variable] 获取变量数据异常, 变量={}, 原因==>>{}", variable.getName(), ExceptionUtil.stacktraceToString(ex));
                            }
                            return Map.of(); // 返回空Map，不影响结果
                        }))
                .toList();

        futures.forEach(f -> f.join().forEach((k, v) -> {
            if (k != null && v != null) {
                result.put(k, v);
            }
        }));

        // 未取到值的变量统一填充为“无”，key 与 fetchVariable 保持一致（变量ID.label），避免占位符被原样播报
        variables.stream()
                .filter(variable -> Fc.isNotEmpty(variable.getVariableInfo()))
                .forEach(variable -> variable.getVariableInfo()
                        .forEach(info -> result.putIfAbsent(variable.getId() + "." + info.getLabel(), VariableUtil.DEFAULT_VALUE)));
        return result;
    }

    @Override
    public List<Map<String, String>> getVarByAgentId(Long agentId) {
        AgentDO agent = agentDao.getById(agentId);
        if (Fc.isNull(agent)) {
            return List.of();
        }

        Set<String> variableIds = getAgentVariableIds(agent);

        if (Fc.isNotEmpty(variableIds)) {
            List<VariableDO> variables = callVariableDao.listByIds(variableIds);

            return variables.stream()
                    .filter(variable -> Fc.isNotEmpty(variable.getVariableInfo()))
                    .flatMap(variable -> variable.getVariableInfo().stream()
                            .map(info -> ChainMap.<String, String>create()
                                    .put("label", variable.getName() + "->" + info.getLabel())
                                    .put("value", variable.getId() + "." + info.getLabel())
                                    .map()))
                    .toList();

        }

        return List.of();
    }

}
