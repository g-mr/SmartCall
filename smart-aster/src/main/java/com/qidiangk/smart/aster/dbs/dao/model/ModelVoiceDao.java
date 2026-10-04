package com.qidiangk.smart.aster.dbs.dao.model;

import com.qidiangk.smart.aster.dbs.dao.model.mapper.ModelVoiceMapper;
import com.qidiangk.smart.aster.dbs.entity.model.ModelVoiceDO;
import com.qidiangk.smart.aster.pojo.vo.voice.SelectVoiceVO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.BaseDaoWrapper;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import top.jpower.core.dbs.support.Wrappers;

import java.util.List;
import java.util.Map;

import static com.qidiangk.smart.aster.dbs.entity.model.table.ModelVoiceDOTableDef.MODEL_VOICE_DO;

/**
 * 音色 Dao
 *
 * @author mr.g
 */
@Repository
public class ModelVoiceDao extends JpowerServiceImpl<ModelVoiceMapper, ModelVoiceDO> implements BaseDaoWrapper<ModelVoiceDO> {


    public List<SelectVoiceVO> dropdown(Map<String, Object> map) {
        return super.listAs(Wrappers.getQueryWrapper(map)
                .select(MODEL_VOICE_DO.VOICE_ID.as(SelectVoiceVO::getId), MODEL_VOICE_DO.NAME.as(SelectVoiceVO::getName))
                .orderBy(ModelVoiceDO::getCreateTime).desc(), SelectVoiceVO.class);
    }

    public boolean removeByModelId(Long id) {
        return super.remove(Wrappers.getQueryWrapper().eq(ModelVoiceDO::getModelId, id));
    }
}
