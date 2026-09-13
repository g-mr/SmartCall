package com.qidiangk.smart.aster.service;

import com.qidiangk.smart.aster.dbs.entity.agent.AgentDO;
import com.qidiangk.smart.aster.dbs.entity.variable.VariableDO;
import com.qidiangk.smart.aster.pojo.dto.VariableInfoDTO;
import com.qidiangk.smart.aster.pojo.vo.variable.VariableListVO;
import com.qidiangk.smart.aster.pojo.vo.variable.VariableSelectVO;
import top.jpower.core.asterisk.agi.fastagi.support.AgiSupport;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

import java.util.List;
import java.util.Map;

/**
 * 智能体变量 Service
 *
 * @author mr.g
 */
public interface IVariableService extends BaseService<VariableDO> {


    /**
     * 解析智能体绑定的全部变量：并发调用第三方接口，按 variable_info 定义的 JSON 路径提取变量值，
     * 返回占位符替换 Map（内置占位符 + 变量 label），取不到的值统一替换为“无”
     *
     * @param agent 智能体
     * @param support AGI 支持类（提供电话号码/呼叫类型/通话ID等内置变量）
     * @return 占位符替换 Map（label -> 值）
     */
    Map<String, Object> resolve(AgentDO agent, AgiSupport support);

    Map<String, Object> getBaseVariables(AgiSupport support);
}
