package com.qidiangk.smart.voice.asterisk.agi.annotation;

import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.DefaultAgiSupport;

import java.lang.annotation.*;

@Inherited
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Agi {

    /**
     * Agi服务名称
     */
    String value();

    /**
     * Agi服务名称
     */
    Class<? extends AgiSupport> support() default DefaultAgiSupport.class;

}
