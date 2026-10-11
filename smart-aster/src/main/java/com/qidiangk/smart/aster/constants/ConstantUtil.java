package com.qidiangk.smart.aster.constants;

public interface ConstantUtil {

    /**
     * ASTERISK 数据库名称
     */
    String ASTERISK_DATASOURCE = "asterisk";
    /**
     * 坐席登录标识缓存名称
     */
    String ONLINE_AGENT = "ONLINE_AGENT";
    /**
     * 最后返回信息
     */
    String IVR_LAST_RESULT = "last_result";
    /**
     * 最后播放信息
     */
    String IVR_LAST_MSG = "last_msg";
    /**
     * 提问问题
     */
    String IVR_ISSUE = "issue";

    /**
     * 播放音乐
     */
    String MUSIC = "httpMusic";

    /**
     * 坐席接听模式缓存名称（RMap: memberName -> EXTENSION|MOBILE）
     */
    String AGENT_ANSWER_MODE = "AGENT_ANSWER_MODE";
    /**
     * 坐席接口串重写成员级锁前缀（模式/线路切换并发互斥）
     */
    String AGENT_IFACE_LOCK = "AGENT_IFACE_LOCK:";
    /**
     * 手机坐席忙闲锁前缀（通话中置位，防并发二次路由）
     */
    String AGENT_BUSY = "AGENT_BUSY:";
    /**
     * 手机坐席成员腿关联前缀（成员腿 uniqueid -> agentId/callInfoId）
     */
    String MOBILE_LEG = "MOBILE_LEG:";

}
