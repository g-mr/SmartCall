package com.qidiangk.smart.aster.dbs.dao.ivr;

import com.mybatisflex.core.update.UpdateWrapper;
import com.qidiangk.smart.aster.constants.OutCallStatusEnum;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import com.qidiangk.smart.aster.dbs.dao.ivr.mapper.OutTaskCallMapper;
import com.qidiangk.smart.aster.dbs.entity.ivr.OutTaskCallDO;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.utils.Fc;

/**
 * @author mr.g
 */
@Repository
public class OutTaskCallDao extends JpowerServiceImpl<OutTaskCallMapper, OutTaskCallDO> {

    /**
     * 占用待呼号码记录：仅当状态不是「拨打中」时置为「拨打中」，
     * 由数据库单行更新的原子性保证同一记录只会被一个调度占用。
     *
     * @param id 号码记录ID
     * @return true=占用成功；false=记录已处于拨打中
     */
    public boolean markPlaying(Long id) {
        return getMapper().updateByQuery(UpdateWrapper.of(OutTaskCallDO.class)
                        .set(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYING.getValue()).toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(OutTaskCallDO::getId, id)
                        .ne(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYING.getValue())) > 0;
    }

    /**
     * 回滚占用状态：仅当记录仍处于「拨打中」时还原为占用前的状态，避免覆盖呼叫结束后写入的结果。
     *
     * @param id     号码记录ID
     * @param status 占用前的状态，为空时兜底还原为「未拨打」
     */
    public void restoreStatus(Long id, Integer status) {
        getMapper().updateByQuery(UpdateWrapper.of(OutTaskCallDO.class)
                        .set(OutTaskCallDO::getStatus, Fc.toInt(status, OutCallStatusEnum.UN_PLAYING.getValue())).toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(OutTaskCallDO::getId, id)
                        .eq(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYING.getValue()));
    }
}
