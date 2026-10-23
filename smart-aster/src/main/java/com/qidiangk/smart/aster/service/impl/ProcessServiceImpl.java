package com.qidiangk.smart.aster.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.util.PhoneUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSON;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qidiangk.smart.aster.constants.CallMessageTypeEnum;
import com.qidiangk.smart.aster.constants.CallRouteProcessEnum;
import com.qidiangk.smart.aster.constants.StatusEnum;
import com.qidiangk.smart.aster.dbs.dao.PhonePlaceDao;
import com.qidiangk.smart.aster.dbs.dao.agent.AgentKnowledgeDao;
import com.qidiangk.smart.aster.dbs.dao.agent.AgentProfileDao;
import com.qidiangk.smart.aster.dbs.dao.agent.AgentSkillDao;
import com.qidiangk.smart.aster.dbs.dao.agent.CallAgentDao;
import com.qidiangk.smart.aster.dbs.dao.asterisk.EndpointsDao;
import com.qidiangk.smart.aster.dbs.dao.asterisk.QueueMembersDao;
import com.qidiangk.smart.aster.dbs.dao.cdr.CallInfoDao;
import com.qidiangk.smart.aster.dbs.dao.cdr.CallInfoDetailDao;
import com.qidiangk.smart.aster.dbs.dao.cdr.CallInfoProfileDao;
import com.qidiangk.smart.aster.dbs.dao.cdr.CallTransferInfoDao;
import com.qidiangk.smart.aster.dbs.dao.ivr.CallRouteDao;
import com.qidiangk.smart.aster.dbs.dao.model.CallModelDao;
import com.qidiangk.smart.aster.dbs.entity.PhonePlaceDO;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentDO;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentProfileDO;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentSkillDO;
import com.qidiangk.smart.aster.dbs.entity.asterisk.EndpointsDO;
import com.qidiangk.smart.aster.dbs.entity.asterisk.QueueMembersDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoProfileDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.qidiangk.smart.aster.dbs.entity.ivr.CallRouteDO;
import com.qidiangk.smart.aster.pojo.UserIntent;
import com.qidiangk.smart.aster.realtime.RealtimeCallSession;
import com.qidiangk.smart.aster.realtime.RealtimeSessionRunner;
import com.qidiangk.smart.aster.realtime.function.FunctionCallHandler;
import com.qidiangk.smart.aster.realtime.intercept.RealtimeTurnInterceptor;
import com.qidiangk.smart.aster.realtime.knowledge.KbBundle;
import com.qidiangk.smart.aster.realtime.knowledge.KnowledgeBaseRegistry;
import com.qidiangk.smart.aster.realtime.media.RealtimeMediaPipeline;
import com.qidiangk.smart.aster.realtime.model.RealtimeModelAdapter;
import com.qidiangk.smart.aster.realtime.model.RealtimeModelAdapterFactory;
import com.qidiangk.smart.aster.realtime.model.RealtimeModelSession;
import com.qidiangk.smart.aster.realtime.model.RealtimeSessionConfig;
import com.qidiangk.smart.aster.realtime.skill.SkillRegistry;
import com.qidiangk.smart.aster.service.IProcessService;
import com.qidiangk.smart.aster.service.IVariableService;
import com.qidiangk.smart.aster.utils.RecordUtil;
import com.qidiangk.smart.aster.utils.VariableUtil;
import com.qidiangk.smart.resource.api.feign.FileClient;
import com.qidiangk.smart.system.api.dto.CityDTO;
import com.qidiangk.smart.system.api.feign.SystemClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.text.StringSubstitutor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import top.jpower.core.asterisk.agi.fastagi.support.AgiSupport;
import top.jpower.core.asterisk.media.MediaStreamSession;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.rsp.R;
import top.jpower.core.util.utils.Fc;
import top.jpower.core.util.utils.MapUtil;
import top.jpower.core.util.utils.StringUtil;
import top.jpower.core.util.utils.WavUtil;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author mr.g
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessServiceImpl implements IProcessService {

    private final CallInfoDao callInfoDao;
    private final CallTransferInfoDao callTransferInfoDao;
    private final CallInfoDetailDao callInfoDetailDao;
    private final CallInfoProfileDao callInfoProfileDao;
    private final CallModelDao callModelDao;
    private final FileClient fileClient;
    private final CallRouteDao callRouteDao;
    private final ObjectMapper objectMapper;
    private final SystemClient systemClient;
    private final PhonePlaceDao phonePlaceDao;
    private final EndpointsDao endpointsDao;
    private final QueueMembersDao queueMembersDao;
    private final CallAgentDao callAgentDao;
    private final AgentSkillDao agentSkillDao;
    private final AgentKnowledgeDao agentKnowledgeDao;
    private final IVariableService variableService;
    private final AgentProfileDao agentProfileDao;

    private final RealtimeModelAdapterFactory adapterFactory;
    /** 技能注册表（拦截器链 + 工具处理器 + 工具定义，无实现时均为空） */
    private final SkillRegistry skillRegistry;
    /** 知识库装配器（通道 I 拦截器 + 通道 T 工具，与 skill 平行解耦，无配置时为空） */
    private final KnowledgeBaseRegistry knowledgeBaseRegistry;
    /** 会话调度器（启动播放链路 + 单入口信号主循环 + 资源释放，阻塞至通话结束） */
    private final RealtimeSessionRunner sessionRunner;

    @Async
    @Override
    public void saveMessage(String uniqueId, String content, String recordId, CallMessageTypeEnum typeEnum) {
        saveMessage(uniqueId, content, null, RecordUtil.waitRecordFileId(recordId), typeEnum);
    }

    @Async
    @Override
    public void saveMessage(String uniqueId, String content, byte[] pcm, CallMessageTypeEnum typeEnum) {
        saveMessage(uniqueId, content, pcm, null, typeEnum);
    }

    public void saveMessage(String uniqueId, String content, byte[] pcm, Long fileId, CallMessageTypeEnum typeEnum) {
        CallInfoDO callInfoDO = callInfoDao.getByLinkedId(uniqueId);
        // 正常走到都能查到
        if (callInfoDO != null && Fc.isNotBlank(content)) {
            CallInfoDetailDO callInfoDetailDO = new CallInfoDetailDO();
            callInfoDetailDO.setCallId(callInfoDO.getId());

            if (typeEnum == CallMessageTypeEnum.TRANSFER) {
                CallTransferInfoDO callTransferInfoDO = callTransferInfoDao.getNewByCallId(callInfoDO.getId());
                if (callTransferInfoDO != null) {
                    callInfoDetailDO.setTransferId(callTransferInfoDO.getId());
                }
            }
            callInfoDetailDO.setType(typeEnum.toValue());

            if (Fc.notNull(fileId)) {
                callInfoDetailDO.setFileId(fileId);
            } else if (Fc.isNotEmpty(pcm)) {
                String prefix = typeEnum == CallMessageTypeEnum.USER ? "user_" : (typeEnum == CallMessageTypeEnum.KF ? "bot_" : "transfer_");
                byte[] wav = WavUtil.isWav(pcm) ? pcm : WavUtil.wrapPcm(pcm, 8000);
                try {
                    R<Long> fileR = fileClient.uploadByte(wav, prefix+uniqueId + "_" + RandomUtil.randomString(8) + ".wav");
                    if (fileR.isStatus()) {
                        callInfoDetailDO.setFileId(fileR.getData());
                    } else {
                        log.error("上传文件失败：{}", JSON.toJSONString(fileR));
                    }
                } catch (Exception e) {
                    log.error("上传文件失败：{}", e.getMessage());
                }
            }
            callInfoDetailDO.setMessage(content);
            callInfoDetailDao.save(callInfoDetailDO);
        }
    }

    @Override
    public boolean existsFlowById(Long routId, CallRouteProcessEnum processEnum) {
        return callRouteDao.exists(Wrappers.getQueryWrapper()
                .eq(CallRouteDO::getId, routId)
                .eq(CallRouteDO::getProcess, processEnum.getValue())
                .eq(CallRouteDO::getStatus, StatusEnum.DISABLE.getStatus())
                .isNotNull(CallRouteDO::getFlow)
                .isNotNull(CallRouteDO::getType));
    }

    /**
     * 获取完整的路由流程
     *
     * @param id 路由ID
     * @return 完整流程
     */
    @Override
    public List<? extends UserIntent.Node> findCompleteFlow(Long id) {
        Optional<Object> optionalFlow = callRouteDao.getObjOpt(Wrappers.getQueryWrapper()
                .select(CallRouteDO::getFlow)
                .eq(CallRouteDO::getId, id));
        return optionalFlow.map(flow -> {
            return parseArray(flow.toString());
        }).orElse(null);
    }

    private List<? extends UserIntent.Node> parseArray(String text) {
        if (StrUtil.isEmpty(text)) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(text, objectMapper.getTypeFactory().constructCollectionType(List.class, UserIntent.Node.class));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public boolean isPhoneZero(String phone, EndpointsDO endpointsDO){
        if (Fc.isNull(endpointsDO) || !endpointsDO.getAddZero()) {
            return false;
        }

        String name = "";
        if (Fc.isNotEmpty(endpointsDO.getOwnership())) {
            if (endpointsDO.getOwnership().size() > 1) {
                String lastName = endpointsDO.getOwnership().get(1);
                if (StringUtil.equalsAnyIgnoreCase(lastName, "市辖区", "县")) {
                    name = endpointsDO.getOwnership().get(0);
                } else {
                    name = lastName;
                }
            } else {
                name = endpointsDO.getOwnership().get(0);
            }
        }

        if (Fc.isNotBlank(name)) {
            if (PhoneUtil.isTel(endpointsDO.getCallerid())) {
                String code = StrUtil.subPre(endpointsDO.getCallerid(), 4);
                R<CityDTO> city = systemClient.getCityByCode(code);
                if (city.isStatus() && Fc.notNull(city.getData())) {
                    name = city.getData().getName();
                }
            } else {
                PhonePlaceDO phonePlaceDo = phonePlaceDao.getOneByField(PhonePlaceDO::getPhone, StrUtil.subPre(endpointsDO.getCallerid(), 7)+"0000");
                if (Fc.notNull(phonePlaceDo)) {
                    name = phonePlaceDo.getCity();
                }
            }
        }

        PhonePlaceDO phonePlaceDo = phonePlaceDao.getOneByField(PhonePlaceDO::getPhone, StrUtil.subPre(phone, 7)+"0000");
        return Fc.notNull(phonePlaceDo) && Fc.notEqualsValue(phonePlaceDo.getCity(), name);
    }

    @Override
    public String getLimit1Line() {
        return endpointsDao.getLimit1Line();
    }

    /**
     * 是否暂停
     * @param queueName
     * @param memberName
     * @return true:暂停 false:不暂停, 没查到就是暂停（代表是别的租户的数据）
     */
    @Override
    public boolean isPaused(String queueName, String memberName) {
        QueueMembersDO queueMembersDO = queueMembersDao.getOne(Wrappers.getQueryWrapper()
                .select(QueueMembersDO::getPaused)
                .eq(QueueMembersDO::getInterfaceName, memberName)
                .eq(QueueMembersDO::getQueueName, queueName));
        return queueMembersDO != null ? queueMembersDO.getPaused() : true;
    }

    /**
     * 实时对话
     *
     * @param agentId   智能体ID
     * @param support
     * @param outParams
     * @author mr.g
     **/
    @Override
    public void realtime(String agentId, AgiSupport support, Map<String, Object> outParams) {
        // ── 1. 加载智能体配置 ──
        AgentDO agent = callAgentDao.getById(agentId);
        if (agent == null) {
            log.error("[Realtime] 智能体不存在, 挂断通话, agentId={}", agentId);
            support.hangup();
            return;
        }

        // ── 1.0 变量 ──
        Optional<AgentProfileDO> usedProfile = applyProfilePlaceholders(agent);
        Map<String, Object> dynamicVars = variableService.resolve(agent, support);
        // 把外呼参数合并到变量中
        if (Fc.isNotEmpty(outParams)) {
            // 冗余存储结构化参数
            dynamicVars.put("out_call_params", outParams);
            // 扁平化存储
            outParams.forEach((k, v) -> {
                if (k != null && v != null) {
                    dynamicVars.put("out_call_params." + k, v);
                }
            });
        }
        usedProfile.ifPresent(profile -> persistCallInfoProfiles(profile, dynamicVars, support));

        List<AgentSkillDO> agentSkillDOList = agentSkillDao.listByAgentId(agentId);
        // 一次性加载 KB 列表（会话装配用，运行期不再查库）
        List<AgentKnowledgeDO> agentKbList = agentKnowledgeDao.listByAgentId(agentId);

        // ── 1.2 路由适配策略 ──
        RealtimeSessionConfig config = RealtimeSessionConfig.from(agent, callModelDao.getById(agent.getModelId()), dynamicVars);
        // ── 1.3 技能装配（处理器/拦截器运行期统一从 TurnContext 属性取值） ──
        SkillRegistry.Bundle skillBundle = skillRegistry.sessionSkills(agentSkillDOList);
        // ── 1.4 知识库装配（与 skill 平行解耦）+ 合并 interceptors（合并后必须按 order 重排）/handlers ──
        KbBundle kbBundle = knowledgeBaseRegistry.sessionKnowledge(agentKbList);

        List<RealtimeTurnInterceptor> interceptors = CollUtil.unionAll(skillBundle.interceptors(), kbBundle.interceptors());
        interceptors.sort(Comparator.comparingInt(RealtimeTurnInterceptor::order));

        List<FunctionCallHandler> handlers = CollUtil.unionAll(skillBundle.handlers(), kbBundle.handlers());
        config.setTools(SkillRegistry.toolDefinitions(handlers));

        RealtimeModelAdapter adapter = adapterFactory.resolve(config);

        // ── 2. 建立实时媒体流会话（AudioSocket 全双工音频流，无文件中转） ──
        MediaStreamSession streamSession = support.streamSession();
        if (Fc.isNull(streamSession)) {
            log.error("[Realtime] 媒体流会话建立失败, 挂断通话, channel={}", support.getName());
            support.hangup();
            return;
        }

        // ── 3. 组装媒体管道与通话会话，建立模型连接（会话变量随构造器注入 TurnContext） ──
        RealtimeMediaPipeline pipeline = new RealtimeMediaPipeline(streamSession, adapter.getOutputSampleRate(config));
        RealtimeCallSession session = new RealtimeCallSession(adapter, config, support, pipeline,
                interceptors, handlers,
                dynamicVars);
        try {
            RealtimeModelSession modelSession = adapter.createSession(config, session);
            modelSession.connect();
            session.bindModelSession(modelSession);
        } catch (Exception e) {
            log.error("[Realtime] 建立端对端实时对话失败==>>{}", ExceptionUtil.stacktraceToString(e));
            support.hangup();
            return;
        }

        // ── 4. 会话调度：启动播放链路 → 单入口信号主循环 → 释放资源（阻塞至通话结束，须在 AGI 线程） ──
        sessionRunner.run(support, session, pipeline, config);
    }

    /**
     * 解析并渲染提示词中的用户画像占位符 ${用户画像.<ID>.<名称>}，就地更新 {@link AgentDO#getInstructions()}。
     * <p>
     * 按职责拆分为三个独立步骤，任一步骤失败均不阻塞通话流程：
     * <ol>
     *   <li><b>占位符提取与解析</b>：{@link VariableUtil#queryProfileIdFirst} 抽取主体 → Stream 去重 →
     *       {@link VariableUtil#parseId} 转 {@code Long}，非法 ID 立即 warn；</li>
     *   <li><b>数据库批量查询</b>：仅当存在合法 ID 时调用 {@code listByIds}，避免无效 IO；未命中的 ID 汇总 warn；</li>
     *   <li><b>结果替换与映射</b>：{@link VariableUtil#resolveProfilePlaceholders} 无条件渲染 instructions，
     *       缺失记录/空 template 统一替换为空串，防止占位符被 TTS 原样播报。</li>
     * </ol>
     *
     * @param agent 智能体（就地更新其 instructions）
     * @return 命中且 template 非空的首个画像（用于落库 call_info_profile）；无占位符/全部未命中时返回 {@link Optional#empty()}
     */
    public Optional<AgentProfileDO> applyProfilePlaceholders(AgentDO agent) {
        // ── Step 1: 占位符提取与解析 ──
        List<String> bodies = VariableUtil.queryProfileIdFirst(agent.getInstructions());
        if (Fc.isEmpty(bodies)) {
            return Optional.empty();
        }
        List<String> distinctBodies = bodies.stream().distinct().toList();
        Set<Long> profileIds = distinctBodies.stream()
                .map(VariableUtil::parseId)
                .filter(Fc::notNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (profileIds.size() < distinctBodies.size()) {
            List<String> invalidBodies = distinctBodies.stream()
                    .filter(body -> Fc.isNull(VariableUtil.parseId(body)))
                    .toList();
            log.warn("[Realtime] 用户画像占位符 ID 非法, agentId={}, bodies={}", agent.getId(), invalidBodies);
        }

        // ── Step 2: 数据库批量查询（空 ID 集合直接跳过 IO） ──
        List<AgentProfileDO> profiles = profileIds.isEmpty()
                ? List.of()
                : agentProfileDao.listTemplateByIds(profileIds);

        // ── Step 3: 结果替换与映射（无条件渲染，防止占位符原样播报） ──
        VariableUtil.resolveProfilePlaceholders(profiles, agent, distinctBodies);
        if (profiles.size() < profileIds.size()) {
            Set<Long> hitIds = profiles.stream().map(AgentProfileDO::getId).collect(Collectors.toSet());
            Set<Long> missingIds = profileIds.stream()
                    .filter(id -> !hitIds.contains(id))
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            log.warn("[Realtime] 用户画像记录缺失, agentId={}, missingIds={}", agent.getId(), missingIds);
        }

        // 只返回 template 非空的首个画像，避免落库空串脏数据
        return profiles.stream()
                .filter(p -> Fc.isNotBlank(p.getTemplate()))
                .findFirst();
    }


    /**
     * 将本次通话命中的用户画像模版落库到 call_info_profile,只保存一个
     *
     * @param profile    本次命中的画像模版列表（为空时直接返回）
     * @param dynamicVars 动态变量映射（变量ID.label → 实际值）
     * @param support     AGI 上下文，提供通话 uniqueId
     */
    private void persistCallInfoProfiles(AgentProfileDO profile, Map<String, Object> dynamicVars, AgiSupport support) {
        if (Fc.isNull(profile)) {
            return;
        }
        String uniqueId = Fc.isNull(support) ? null : support.getUniqueId();
        CallInfoDO callInfo = Fc.isBlank(uniqueId) ? null : callInfoDao.getByLinkedId(uniqueId);
        if (Fc.notNull(callInfo)) {
            String namePlaceholderKey = VariableUtil.getNamePlaceholderKey(profile.getName());
            String nameValue = Fc.isBlank(namePlaceholderKey) ? "" : MapUtil.getStr(dynamicVars, namePlaceholderKey);
            String profileInfo = Fc.isBlank(profile.getTemplate()) ? "" : StringSubstitutor.replace(profile.getTemplate(), dynamicVars);

            callInfoProfileDao.save(new CallInfoProfileDO()
                    .setCallInfoId(callInfo.getId())
                    .setName(nameValue)
                    .setProfileInfo(profileInfo));

        }
    }

}
