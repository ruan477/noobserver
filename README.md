# No Observer 1.1.1 / Minecraft 1.21.11

纯服务端区域侦测器禁用模组，mod id：noobserver。客户端不安装。MC 1.21.11 / Fabric Loader >=0.19.3 / Java >=21 / Fabric API 0.141.5+1.21.11（使用 fabric-command-api-v2）。

## 配置

服务器工作目录下 config/noobserver.json；不存在时自动生成：

```json
{"enabled":true,"regions":[]}
```

区域示例（此示例不自动安装）：

```json
{"enabled":true,"regions":[{"name":"bedrock","world":"minecraft:overworld","minX":0,"minY":-64,"minZ":0,"maxX":10,"maxY":100,"maxZ":10}]}
```

维度必须匹配；长方体包含边界；多个区域取并集。读取时规范化两角坐标，每次写盘输出规范化的 min/max。空列表不禁用任何侦测器。enabled 缺失或非法按 true；非法区域跳过并告警，重复名称保留最后一项。JSON 整体错误时，启动使用默认配置，reload 保留上一次有效配置并报错，不覆盖错误文件。

区域表常驻内存，Mixin 不读文件。仅启动和 reload 读取文件；add/remove/on/off 先写盘，成功才更新内存。enabled=false 时所有 Mixin 均不介入。

## 命令（权限等级至少 2）

```
/noobserver pos1
/noobserver pos2
/noobserver add <name>
/noobserver remove <name>
/noobserver list
/noobserver reload
/noobserver on
/noobserver off
```

pos1、pos2 记录玩家当前位置，按方块坐标向下取整。选点按玩家 UUID 分开保存在内存中，重启清空；选点时记录维度，add 要求两点与执行者当前维度一致，避免跨维度误选。pos1/pos2/add 只能由玩家执行，其余命令可由符合权限的控制台或玩家执行。

add 同名替换，名称全维度唯一；创建、替换、删除、on/off 立即保存生效，每次写盘自动规范化 min/max。reload 不改磁盘。启动记录开关和区域数量；增删改、on/off、reload 各记录一条 LOGGER。

## 版本变更

### 1.1.1

- 新增、更新、移除区域成功后向全服广播一条摘要，包含动作、区域名、维度与规范化后的 X/Y/Z 范围（不含彩色样式，控制台与客户端都能读）。
- 广播只在写盘成功（返回 1）后发出；写盘失败不广播。
- 命令、配置格式、拦截逻辑与 1.1.0 完全一致，可直接替换 jar。

### 1.1.0

- 移除 disablePulse 字段及旧 dimension/min/max 配置格式；改为按维度名匹配的规范化区域表。

## 行为和副作用

在匹配区域内，ObserverBlock 的邻居状态更新 HEAD 直接返回原 state；scheduledTick 与 onBlockAdded HEAD 取消；getPlacementState 返回时保证 POWERED=false。另对弱/强红石输出 HEAD 返回 0，覆盖已存在的 POWERED=true。区域外、enabled=false 保持原版。

启用后区域内侦测器将持续不输出信号，直至取消区域、关闭开关或卸载模组。依赖侦测器的机器（含破基岩机时序部分）会失效。模组不扫描或加载区块，不主动重写存档、不修改注册、不联网。正常方块放置仍由原版保存。

新增区域不主动通知红石邻居，机器缓存电平可能保持至下一次原版更新；不批量清理 POWERED，不清空已有 tick 队列；恢复开关不回放已取消的脉冲。正在运行的服务器不会热加载 jar，下一次管理员重启后生效。

## 构建与安装

Yarn 1.21.11+build.6 / Loom 1.14.10 / Gradle 9.2.1。JDK 25.0.3 构建，release 21。工程自带 Wrapper：

```bat
cd path\to\noobserver
set "JAVA_HOME=C:\Program Files\Java\jdk-25.0.3"
set "PATH=%JAVA_HOME%\bin;%PATH%"
gradlew.bat --no-daemon --console=plain clean build
```

依赖完整缓存后可用 --offline。Wrapper 使用 Gradle 9.2.1；首次构建需要联网下载 Gradle 与依赖。也可用已安装的 Gradle 9.2.1 构建。

构建产物 build/libs/noobserver-1.1.1+mc1.21.11.jar。只替换 mods 中 mod id 为 noobserver 的旧 jar，安装到 fabric_server/mods；只生成/迁移自身 config/noobserver.json，不碰无关配置、不重启服务器。无需客户端安装。

归档包含完整 Java 源码、资源、构建文件、Gradle Wrapper 与已构建好的 1.1.1 jar。Mixin AP 生成 refmap，defaultRequire=1。1.1.0 与 1.1.1 均用 Gradle 9.2.1 / JDK 25.0.3 离线 clean build 成功验证（release 21）。未连接生产服做运行验收。
