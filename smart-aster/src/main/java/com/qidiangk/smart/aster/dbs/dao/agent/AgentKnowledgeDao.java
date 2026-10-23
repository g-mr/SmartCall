package com.qidiangk.smart.aster.dbs.dao.agent;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.update.UpdateWrapper;
import com.qidiangk.smart.aster.dbs.dao.agent.mapper.AgentKnowledgeMapper;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.qidiangk.smart.aster.pojo.vo.agent.AgentKnowledgeListVO;
import com.qidiangk.smart.user.api.cache.UserCache;
import com.qidiangk.smart.user.api.dto.CoreUserDTO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.BaseDaoWrapper;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import top.jpower.core.dbs.page.PaginationContext;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.List;
import java.util.Map;

import static com.qidiangk.smart.aster.dbs.entity.agent.table.AgentKnowledgeDOTableDef.AGENT_KNOWLEDGE_DO;

/**
 * 智能体知识库 Dao
 *
 * @author mr.g
 */
@Repository
public class AgentKnowledgeDao extends JpowerServiceImpl<AgentKnowledgeMapper, AgentKnowledgeDO> implements BaseDaoWrapper<AgentKnowledgeDO> {

    /**
     * 查询启用的智能体知识库列表（会话装配时一次性加载，运行期不再查库）
     */
    public List<AgentKnowledgeDO> listByAgentId(String agentId) {
        return super.list(Wrappers.getQueryWrapper()
                .eq(AgentKnowledgeDO::getAgentId, agentId)
                .eq(AgentKnowledgeDO::getEnabled, true));
    }

    /**
     * code 唯一性校验（应用层保证 agent 内唯一）
     *
     * @param agentId 智能体ID
     * @param code    知识库编码
     * @return 是否存在
     */
    public Boolean codeExist(Long agentId, String code) {
        return super.exists(Wrappers.getQueryWrapper()
                .eq(AgentKnowledgeDO::getAgentId, agentId)
                .eq(AgentKnowledgeDO::getCode, code));
    }

    /**
     * 知识库分页列表（仅核心字段投影，排除 searchConfig/triggerConfig 两个 JSON 大字段；含创建人姓名填充）
     *
     * @param map 查询条件
     * @return 分页列表
     */
    public Pg<AgentKnowledgeListVO> pageListVO(Map<String, Object> map) {
        Pg<AgentKnowledgeListVO> pg = getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper(map)
                        .select(AGENT_KNOWLEDGE_DO.ID.as(AgentKnowledgeListVO::getId),
                                AGENT_KNOWLEDGE_DO.AGENT_ID.as(AgentKnowledgeListVO::getAgentId),
                                AGENT_KNOWLEDGE_DO.CODE.as(AgentKnowledgeListVO::getCode),
                                AGENT_KNOWLEDGE_DO.NAME.as(AgentKnowledgeListVO::getName),
                                AGENT_KNOWLEDGE_DO.DESCRIPTION.as(AgentKnowledgeListVO::getDescription),
                                AGENT_KNOWLEDGE_DO.TRIGGER_TYPE.as(AgentKnowledgeListVO::getTriggerType),
                                AGENT_KNOWLEDGE_DO.SOURCE.as(AgentKnowledgeListVO::getSource),
                                AGENT_KNOWLEDGE_DO.SEARCH_MODE.as(AgentKnowledgeListVO::getSearchMode),
                                AGENT_KNOWLEDGE_DO.ENABLED.as(AgentKnowledgeListVO::getEnabled),
                                AGENT_KNOWLEDGE_DO.CREATE_TIME.as(AgentKnowledgeListVO::getCreateTime),
                                AGENT_KNOWLEDGE_DO.CREATE_USER.as(AgentKnowledgeListVO::getCreateUser))
                        .orderBy(AGENT_KNOWLEDGE_DO.CREATE_TIME.desc()), AgentKnowledgeListVO.class);
        return pageConvert(pg, this::build);
    }

    /**
     * 启用/停用知识库
     *
     * @param id      知识库ID
     * @param enabled 是否启用
     * @return 是否更新成功
     */
    public Boolean enable(Long id, Boolean enabled) {
        return super.update(UpdateWrapper.of(AgentKnowledgeDO.class)
                        .set(AgentKnowledgeDO::getEnabled, enabled).toEntity(),
                Wrappers.getQueryWrapper().eq(AgentKnowledgeDO::getId, id));
    }

    /**
     * 填充创建人姓名
     *
     * @param vo 知识库列表VO
     */
    private void build(AgentKnowledgeListVO vo) {
        if (Fc.notNull(vo) && Fc.notNull(vo.getCreateUser())) {
            CoreUserDTO user = UserCache.getById(vo.getCreateUser());
            if (Fc.notNull(user)) {
                vo.setCreateUserName(StrUtil.blankToDefault(user.getNickName(), user.getLoginId()));
            }
        }
    }
}
