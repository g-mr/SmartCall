# 贡献指南

SmartCall 采用 Apache-2.0 许可，欢迎通过 Issue、Pull Request 和文档修订参与共建。

## 反馈问题

在 [Gitee Issues](https://gitee.com/gdzWork/SmartCall/issues) 或 [GitHub Issues](https://github.com/g-mr/SmartCall/issues) 提交，尽量包含：

- 使用的版本或提交号、分支
- 运行环境：JDK、Spring Boot、Asterisk、LiveKit、Docker 版本
- 复现步骤、期望结果和实际结果
- 相关日志；涉及电话号码、密钥、客户资料和录音时先脱敏

## 提交代码

1. 先开 Issue 说明要解决的问题和方案，避免大改动没有对齐方向。
2. Fork 仓库，从 `master` 创建功能分支。
3. 保持小步提交，一次 PR 只做一件事。
4. PR 描述写清楚：改动目的、影响范围、验证方式。
5. 提交前本地验证：

```bash
mvn -pl smart-voice-realtime -am test
```

涉及示例服务时，再按 README 的快速开始跑通一通呼入或外呼。

## 代码风格

- Java 21、Spring Boot 3，沿用现有模块分层和命名。
- 不引入与现有技术栈冲突的依赖；新增依赖在 PR 中说明用途。
- 配置项写进示例配置或文档，不把密钥、号码和客户数据写进代码。
- 面向业务的扩展点优先通过接口和配置实现，不硬编码场景。

## 文档贡献

部署步骤缺失、命令过期、错别字、截图失效都欢迎直接提 PR。文档改动请说明影响页面和验证方式。

## 不接收的内容

- 商业版源码、客户数据、录音或未授权的第三方代码
- 把 `script/.env`、日志、密钥文件带进提交
- 与项目方向无关的大型重构或依赖替换
- 刷 Star、刷 Issue、攻击性对比或虚假宣传

## 安全问题

发现安全漏洞时，不要公开提交 Issue，先发邮件到 [ding931226@yeah.net](mailto:ding931226@yeah.net) 说明影响范围和复现方式。
