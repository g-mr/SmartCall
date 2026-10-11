package com.qidiangk.smart.aster.service.impl;

import cn.hutool.core.thread.ThreadUtil;
import com.qidiangk.smart.aster.dbs.dao.cdr.CallInfoDao;
import com.qidiangk.smart.aster.dbs.dao.cdr.CallTransferInfoDao;
import com.qidiangk.smart.aster.dbs.dao.cdr.mapper.CallInfoMapper;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.qidiangk.smart.aster.service.ICallInfoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionHolder;
import org.redisson.api.RedissonClient;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.tenant.TenantBroker;
import top.jpower.core.util.utils.Fc;

import java.util.concurrent.TimeUnit;

import static com.qidiangk.smart.common.constants.CacheNames.RECORD_ID_KEY;

@Slf4j
@Service
@RequiredArgsConstructor
public class CallInfoServiceImpl extends BaseServiceImpl<CallInfoMapper, CallInfoDO> implements ICallInfoService {

    private final CallInfoDao callInfoDao;
    private final CallTransferInfoDao callTransferInfoDao;
    private final RedissonClient redissonClient;
    private final SqlSessionFactory sqlSessionFactory;

    /** 等待录音关联记录出现的轮询间隔（ms） */
    private static final long FILE_ASSOCIATE_POLL_MS = 250L;
    /** 等待录音关联记录出现的总超时（ms）：转接录音上传与 TRANSFER_RECORD_ID 变量回写存在竞态，此为兜底上限 */
    private static final long FILE_ASSOCIATE_WAIT_MS = 5_000L;

    @Async
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void saveFile(Long fileId, String recordId) {
        if (Fc.isNull(fileId)) {
            return;
        }

        redissonClient.getMapCache(RECORD_ID_KEY).put(recordId, fileId, 1, TimeUnit.HOURS);

        long deadline = System.currentTimeMillis() + FILE_ASSOCIATE_WAIT_MS;
        while (true) {
            // 每轮查询前清空一级缓存，确保重新打库读到 varSetEvent 稍后写入的占位记录
            SqlSessionHolder holder = (SqlSessionHolder) TransactionSynchronizationManager.getResource(sqlSessionFactory);
            if (holder != null) {
                holder.getSqlSession().clearCache();
            }

            Boolean associated = TenantBroker.noneAs(() -> {
                CallInfoDO callInfo = callInfoDao.getOneByField(CallInfoDO::getFileId, recordId);
                if (Fc.notNull(callInfo)) {
                    callInfo.setFileId(Fc.toStr(fileId));
                    callInfoDao.updateById(callInfo);
                    return Boolean.TRUE;
                }


                CallTransferInfoDO transfer = callTransferInfoDao.getOneByField(CallTransferInfoDO::getFileId, recordId);
                if (Fc.notNull(transfer)) {
                    transfer.setFileId(Fc.toStr(fileId));
                    callTransferInfoDao.updateById(transfer);
                    return Boolean.TRUE;
                }
                return Boolean.FALSE;
            });
            if (Boolean.TRUE.equals(associated)) {
                return;
            }
            if (System.currentTimeMillis() >= deadline) {
                log.warn("录音回写超时，未找到关联记录==recordId={}, fileId={}", recordId, fileId);
                return;
            }
            ThreadUtil.sleep(FILE_ASSOCIATE_POLL_MS);
        }
    }

}
