# 深廊 · 符文回响

第一人称遗迹迷宫游戏 · Windows x64 · Godot 4.8 + Java 21

**v13.1 · 深廊重绘**

Godot 4.8 Forward+ 实时渲染，保留 Java 迷宫生成、四印解谜和战斗逻辑。原始 GLB、岩面细节、动态壁灯、天空环境及六组地面。F8 浏览图鉴，F3 查看显卡与帧率。

[完整游戏](https://github.com/YNight-yexing/RuneEchoes/releases/download/v13.1/RuneEchoes-13.1-Win64.zip) · [版本记录](CHANGELOG.md) · [操作说明](开始游戏.txt)

解压后运行 RuneEchoes.exe。主启动器使用 Vulkan，兼容启动器请求 D3D12。游戏不需要另装 Godot 或 Java。

## 项目结构

world/main.tscn 通过 main.gd 从本机 Java 进程接收地图与机关状态。Bridge.java 负责输入、计时、HUD 和状态同步，Weave.java 负责关卡。Java 的原生 OpenGL 路径仅用于旧版测试。三维场景按迷宫坐标在运行时生成，六组地面按行分区。ModelAsset 和 PlaneAsset 可独立放入场景，支持锚点、镜像、缩放与自动碰撞。

GitHub 源码不含大型资产及二进制依赖。使用同版本发行包内的 RuneEchoes 目录构建，保留 world/art、world/rock.bin、engine、runtime 和 app。src/build.ps1 重新编译 Java、测试用原生库及启动器。修改场景后以 Godot 4.8 重新导入。
