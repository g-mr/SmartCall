package com.qidiangk.smart.aster.dbs.dao.asterisk;

import com.mybatisflex.core.update.UpdateWrapper;
import com.qidiangk.smart.aster.pojo.vo.attend.GroupAttendStatusVO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import com.qidiangk.smart.aster.dbs.dao.asterisk.mapper.QueueMembersMapper;
import com.qidiangk.smart.aster.dbs.entity.asterisk.QueueMembersDO;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.utils.Fc;

@Repository
public class QueueMembersDao extends JpowerServiceImpl<QueueMembersMapper, QueueMembersDO> {

    /**
     * 更新队列成员暂停状态
     *
     * @param groupAttendStatusVO
     * @return
     */
    public Boolean updatePaused(GroupAttendStatusVO groupAttendStatusVO) {
        return super.update(UpdateWrapper.of(QueueMembersDO.class).set(QueueMembersDO::getPaused, groupAttendStatusVO.getPaused()).toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(QueueMembersDO::getQueueName, groupAttendStatusVO.getGroupName(), Fc.isNotBlank(groupAttendStatusVO.getGroupName()))
                        .eq(QueueMembersDO::getMembername, groupAttendStatusVO.getMembername()));
    }
}
