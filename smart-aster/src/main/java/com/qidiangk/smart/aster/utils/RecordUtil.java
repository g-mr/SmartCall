package com.qidiangk.smart.aster.utils;

import cn.hutool.core.thread.ThreadUtil;
import com.qidiangk.smart.common.constants.AppConstant;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RMapCache;
import org.redisson.api.RedissonClient;
import top.jpower.core.asterisk.properties.AsteriskMediaProperties;
import top.jpower.core.deploy.property.JpowerProperties;
import top.jpower.core.util.utils.Fc;
import top.jpower.core.util.utils.SpringUtil;

import static com.qidiangk.smart.common.constants.CacheNames.RECORD_ID_KEY;

/**
 * @author mr.g
 */
@Slf4j
@UtilityClass
public class RecordUtil {

    private final JpowerProperties jpowerProperties;
    private final AsteriskMediaProperties mediaProperties;
    private final RedissonClient redissonClient;

    /** 等待录音文件ID回写的轮询间隔（ms） */
    private static final long RECORD_ID_POLL_MS = 500L;
    /** 等待录音文件ID回写的总超时（ms），即兜底上限 */
    private static final long RECORD_ID_WAIT_MS = 60_000L;

    static {
        jpowerProperties = SpringUtil.getBean(JpowerProperties.class);
        mediaProperties = SpringUtil.getBean(AsteriskMediaProperties.class);
        redissonClient = SpringUtil.getBean(RedissonClient.class);
    }

    public String getServerAddress() {
        return "http://"+mediaProperties.getStream().getHost()+":"+jpowerProperties.getPort();
    }

    public String getServerRecord() {
        String prefix = "";
        if (Fc.equalsValue(jpowerProperties.getServer(), JpowerProperties.SERVER.BOOT)) {
            prefix = "/" + AppConstant.JPOWER_SMART_ASTER;
        }
        return getServerAddress() + prefix + "/record/upload";
    }

    /**
     * 轮询等待录音文件ID：录音在 Asterisk 侧结束后由 curl 异步上传并回写 redis，可能晚于本方法执行，
     * 故在 {@link #RECORD_ID_WAIT_MS} 内轮询直到取到值再落库。
     * <p>兜底：recordId 为空、或超时仍未取到（上传失败/未发生）时返回 null，消息文本照常落库，不因录音缺失而丢失。
     * <p>本方法经 {@code @Async} 线程调用，阻塞轮询不占用 AGI 通道线程。
     */
    public Long waitRecordFileId(String recordId) {
        if (Fc.isBlank(recordId)) {
            return null;
        }
        RMapCache<String, Long> cache = redissonClient.getMapCache(RECORD_ID_KEY);
        long deadline = System.currentTimeMillis() + RECORD_ID_WAIT_MS;
        Long fileId;
        // ponytail: 轮询最多占用一个 @Async 线程 60s；若异步池吃紧，改用 Redisson RTopic 由 saveFile 发布 fileId 事件、此处订阅等待
        while ((fileId = cache.get(recordId)) == null && System.currentTimeMillis() < deadline) {
            ThreadUtil.sleep(RECORD_ID_POLL_MS);
        }
        if (fileId == null) {
            log.warn("等待录音文件ID超时，消息按无录音落库==recordId={}", recordId);
        }
        return fileId;
    }
}
