package com.smart.demo;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import top.jpower.core.deploy.JpowerApplication;

/**
 * 单体版本启动器，运行此模块即可启动整个系统
 *
 * @author mr.g
 **/
@SpringBootApplication
public class BootStartApplication {
    public static void main(String[] args) {
        JpowerApplication.run("smart-demo", BootStartApplication.class, args);
    }
}