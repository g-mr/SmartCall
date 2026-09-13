package com.qidiangk.smart.aster.dbs.dao.agent;

import com.mybatisflex.core.update.UpdateWrapper;
import com.qidiangk.smart.aster.constants.SkillActionTypeEnum;
import com.qidiangk.smart.aster.dbs.dao.agent.mapper.AgentSkillMapper;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentSkillDO;
import com.qidiangk.smart.aster.realtime.skill.dto.ActionDTO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.BaseDaoWrapper;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.utils.Fc;

import java.util.List;

import static com.qidiangk.smart.aster.dbs.entity.agent.table.AgentSkillDOTableDef.AGENT_SKILL_DO;

/**
 * 智能体对话机器人 Dao
 *
 * @author mr.g
 */
@Repository
public class AgentSkillDao extends JpowerServiceImpl<AgentSkillMapper, AgentSkillDO> implements BaseDaoWrapper<AgentSkillDO> {

    /**
     * 查询启用的智能体技能列表
     */
    public List<AgentSkillDO> listByAgentId(String agentId) {
        return super.list(Wrappers.getQueryWrapper().eq(AgentSkillDO::getAgentId, agentId).eq(AgentSkillDO::getEnabled, true));
    }

    /**
     * 启用停用
     */
    public Boolean enable(Long id, Boolean enable) {
        return super.update(UpdateWrapper.of(AgentSkillDO.class).set(AgentSkillDO::getEnabled, enable).toEntity(),
                Wrappers.getQueryWrapper().eq(AgentSkillDO::getId, id));
    }

    /**
     * CODE是否存在
     *
     * @param agentId
     * @param code
     * @return
     */
    public Boolean codeExist(Long agentId, String code) {
        return super.exists(Wrappers.getQueryWrapper().eq(AgentSkillDO::getAgentId, agentId).eq(AgentSkillDO::getSkillCode, code));
    }

    /**
     * 执行动作列表
     */
    public List<ActionDTO> variables(Long agentId, Long skillId) {
        return super.list(Wrappers.getQueryWrapper()
                .select(AgentSkillDO::getActionJson)
                .eq(AgentSkillDO::getAgentId, agentId)
                .and(AGENT_SKILL_DO.ACTION_JSON.like(SkillActionTypeEnum.HTTP.getValue()).or(AGENT_SKILL_DO.ACTION_JSON.like(SkillActionTypeEnum.VARIABLE.getValue())))
                .ne(AgentSkillDO::getId, skillId, Fc.notNull(skillId)))
                .stream()
                .map(AgentSkillDO::getActionJson)
                .filter(Fc::notNull)
                .toList();
    }
}
