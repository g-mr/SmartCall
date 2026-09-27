package com.qidiangk.smart.aster.dbs.dao.agent;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.update.UpdateWrapper;
import com.qidiangk.smart.aster.dbs.dao.agent.mapper.AgentProfileMapper;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentProfileDO;
import com.qidiangk.smart.aster.pojo.SelectVO;
import com.qidiangk.smart.aster.pojo.vo.agent.AgentProfileListVO;
import com.qidiangk.smart.user.api.cache.UserCache;
import com.qidiangk.smart.user.api.dto.CoreUserDTO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.BaseDaoWrapper;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.utils.Fc;

import java.util.List;
import java.util.Set;

import static com.qidiangk.smart.aster.dbs.entity.agent.table.AgentProfileDOTableDef.AGENT_PROFILE_DO;

/**
 * 用户画像模版 Dao
 *
 * @author mr.g
 */
@Repository
public class AgentProfileDao extends JpowerServiceImpl<AgentProfileMapper, AgentProfileDO> implements BaseDaoWrapper<AgentProfileDO> {

    /**
     * 填充创建人姓名
     *
     * @param vo 画像模版列表VO
     * @author mr.g
     **/
    private void build(AgentProfileListVO vo) {
        if (Fc.notNull(vo)) {
            if (Fc.notNull(vo.getCreateUser())) {
                CoreUserDTO user = UserCache.getById(vo.getCreateUser());
                if (Fc.notNull(user)) {
                    vo.setCreateUserName(StrUtil.blankToDefault(user.getNickName(), user.getLoginId()));
                }
            }
        }
    }

    /**
     * 已启用画像模版下拉列表
     *
     * @return 下拉列表
     * @author mr.g
     **/
    public List<SelectVO> selectByEnable(Boolean enabled) {
        return super.listAs(Wrappers.getQueryWrapper()
                        .select(AGENT_PROFILE_DO.ID.as(SelectVO::getId),
                                AGENT_PROFILE_DO.TITLE.as(SelectVO::getName))
                .eq(AgentProfileDO::getEnabled, enabled, Fc.notNull(enabled))
                .orderBy(AGENT_PROFILE_DO.CREATE_TIME.desc()), SelectVO.class);
    }

    /**
     * 启用/停用画像模版
     *
     * @param id      画像模版ID
     * @param enabled 是否启用
     * @return 是否更新成功
     * @author mr.g
     **/
    public Boolean enable(Long id, Boolean enabled) {
        return super.update(UpdateWrapper.of(AgentProfileDO.class)
                        .set(AgentProfileDO::getEnabled, enabled).toEntity(),
                Wrappers.getQueryWrapper().eq(AgentProfileDO::getId, id));
    }

    public List<AgentProfileDO> listTemplateByIds(Set<Long> profileIds) {
        return super.list(Wrappers.getQueryWrapper().select(AgentProfileDO::getId, AgentProfileDO::getName, AgentProfileDO::getTemplate).in(AgentProfileDO::getId, profileIds));
    }
}
