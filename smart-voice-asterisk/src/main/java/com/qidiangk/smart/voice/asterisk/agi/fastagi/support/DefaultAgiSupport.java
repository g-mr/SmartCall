package com.qidiangk.smart.voice.asterisk.agi.fastagi.support;

import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiRequest;

/**
 * 默认实现类
 *
 * @author mr.g
 */
@Slf4j
public class DefaultAgiSupport extends AgiSupport {

    public DefaultAgiSupport(AgiChannel channel, AgiRequest request, Thread thread) {
        super(channel, request, thread);
    }

    @Override
    public void realtimeData(Boolean isBot, byte[] pcm, String content) { }

}
