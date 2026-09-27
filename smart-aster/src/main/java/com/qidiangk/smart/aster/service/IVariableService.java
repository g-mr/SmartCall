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
     * 切换变量启用/禁用状态
     *
     * @param id      变量ID
     * @param enabled 是否启用
     * @return 是否更新成功
     */
    boolean toggleStatus(Long id, Boolean enabled);

    /**
     * 变量分页列表（仅核心字段，含创建人姓名翻译）
     *
     * @param map 查询条件
     * @return 分页列表
     */
    Pg<VariableListVO> page(Map<String, Object> map);

    /**
     * 已启用变量下拉列表（不分页，仅 id/name/variable_info 字段）
     *
     * @return 下拉列表
     */
    List<VariableSelectVO> dropdown();

    /**
     * 设置变量信息（仅更新 variable_info 字段）
     *
     * @param id           变量ID
     * @param variableInfo 变量信息
     * @return 是否更新成功
     */
    boolean setVariableInfo(Long id, List<VariableInfoDTO> variableInfo);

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

    List<Map<String, String>> getBaseVariablesList();

    List<Map<String, String>> getVarByAgentId(Long agentId);
}
