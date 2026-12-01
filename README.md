## Minecraft SAST Login
### 使用 SAST 飞书 / SAST Link 登录 MC 服务器（MC 1.14–26.3 Fabric 服务端插件）

SAST Login 插件通过禁止未认证的用户执行放置方块、移动、输入命令或使用物品栏等操作来保护服务器免受恶意用户的破坏，用户登录服务器后使用 SAST 飞书 / SAST Link 账号进行认证。

### Feature
- 支持使用 SAST 飞书 / SAST Link 账号通过 OAuth 认证登录服务器
- 允许正版用户和离线用户共存于服务器
- 正版用户登录成功后无需再次验证，离线用户每次均进行验证
- 认证成功后支持自动通知 MC 服务端通过用户验证请求，若与服务端通信失败则允许用户使用 /bind <token> 命令手动绑定
- 支持正版用户使用 /migrate <离线用户名> 命令将离线账号数据迁移到正版账号上

### 依赖项

- Java 版本随 MC 版本而定，见 [各版本配置](gradle/minecraft-versions.json) 中的 `java_version`
- Minecraft 1.14–26.3 正式版
- Fabric Loader 0.20.1+
- Fabric API（MC 1.19.2 及以上需要安装对应版本）

### 使用说明
1. 从 GitHub Releases 或 GitHub Actions 构建产物中下载文件名覆盖当前 MC 版本的 JAR，放入 MC 服务端的 `mods` 目录下
2. 编辑 `server.properties` 文件，离线服将 `online-mode` 设置为 `false`。正版与离线混合登录时设置为 `true`（MC 1.19.1 起还需设置 `enforce-secure-profile=false`）
3. 在服务端目录下创建 `config/jwt-secret.txt` 文件，填写一个随机的 JWT 密钥
4. 启动 MC 服务端，插件会自动生成 `config/login-info.json` 文件，用于记录正版用户的认证信息
5. 部署认证页面，详见 [xjzsq/mc_sast_login_backend](https://github.com/xjzsq/mc_sast_login_backend) 仓库。回调默认监听 `127.0.0.1:8004`，跨机部署时用 JVM 参数 `-Dsast_login.http.host=<私网地址>` 指定监听地址

推送到 `dev` 后，GitHub Actions 会构建并发布预览版。`dev` 的 PR 合并到 `main` 后，会按 `gradle.properties` 中的 `mod_version` 发布正式版。

### 版权声明
本项目采用 MIT 开源许可证，部分代码参考了 [NikitaCartes/EasyAuth](https://github.com/NikitaCartes/EasyAuth) 项目
