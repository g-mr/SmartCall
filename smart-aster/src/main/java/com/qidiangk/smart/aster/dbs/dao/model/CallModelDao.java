package com.qidiangk.smart.aster.dbs.dao.model;

import cn.hutool.core.util.StrUtil;
import com.qidiangk.smart.aster.dbs.dao.model.mapper.ModelMapper;
import com.qidiangk.smart.aster.dbs.entity.model.ModelDO;
import com.qidiangk.smart.aster.pojo.vo.SelectCodeVo;
import com.qidiangk.smart.aster.pojo.vo.model.CallModelListVO;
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

import static com.qidiangk.smart.aster.dbs.entity.model.table.ModelDOTableDef.MODEL_DO;

/**
 * 模型 Dao
 *
 * @author mr.g
 */
@Repository
public class CallModelDao extends JpowerServiceImpl<ModelMapper, ModelDO> implements BaseDaoWrapper<ModelDO> {

    /**
     * 填充创建人姓名
     *
     * @author mr.g
     * @param vo 模型列表VO
     **/
    private void build(CallModelListVO vo) {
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
     * 模型分页列表（仅核心字段，含创建人姓名填充）
     *
     * @author mr.g
     * @param map 查询条件
     * @return 分页列表
     **/
    public Pg<CallModelListVO> pageListVO(Map<String, Object> map) {
        Pg<CallModelListVO> pg = getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper(map)
                        .select(MODEL_DO.ID.as(CallModelListVO::getId),
                                MODEL_DO.NAME.as(CallModelListVO::getName),
                                MODEL_DO.PROVIDER.as(CallModelListVO::getProvider),
                                MODEL_DO.TYPE.as(CallModelListVO::getType),
                                MODEL_DO.MODEL.as(CallModelListVO::getModel),
                                MODEL_DO.URL.as(CallModelListVO::getUrl),
                                MODEL_DO.CREATE_TIME.as(CallModelListVO::getCreateTime),
                                MODEL_DO.CREATE_USER.as(CallModelListVO::getCreateUser))
                        .orderBy(ModelDO::getCreateTime).desc(), CallModelListVO.class);
        return pageConvert(pg, this::build);
    }

    public List<SelectCodeVo> dropdown(Map<String, Object> map) {
        return super.listAs(Wrappers.getQueryWrapper(map)
                .select(MODEL_DO.ID, MODEL_DO.NAME, MODEL_DO.MODEL.as(SelectCodeVo::getCode))
                .orderBy(ModelDO::getCreateTime).desc(), SelectCodeVo.class);
    }
}
