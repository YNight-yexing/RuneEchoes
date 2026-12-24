# 深廊：符文回响 v14.0

Windows x64 · Java 21 · Unreal Engine 5.9 · DirectX 12

从 GitHub Releases 下载完整压缩包，解压后启动 RuneEchoes.exe。游戏通过本机回环端口 39414 同步 Java 和 UE。请只开一个实例。初次启动需要等待 UE 初始化。

WASD 移动，鼠标转向，左键挥剑或探钟，Shift 冲刺，F 操作机关，M 地图，H 提示，R 重置机关，Esc 暂停。困难要求集齐四印。

## 工程

- src/Stage.java 负责场景布局与动画姿态。MazeGame.java、Weave.java 负责玩法和判定，Bridge.java 连接 UE 并绘制透明界面。
- Source/Echo 负责输入、实例化、相机、灯光和界面合成。程序化关卡使用引擎 Entry 地图。旧 world 目录为历史实现，不参与运行。
- Windows 构建使用 JDK 21、UE 5.9、MSVC 14.50 和 .NET Framework SDK 4.8。运行 build14.ps1 时指定 UE 引擎 Engine 目录和 JDK 根目录。
- 发布包的 Sources/Meshes 目录含 Blender 整理后的模型。将它复制到源码根目录后运行构建脚本。prepare.py 用于从最初的编号 GLB 目录重新导出。
- Java 测试覆盖三档难度各 24 组种子与解谜顺序，关闭怪物。未覆盖实时渲染、碰撞边界及实战平衡。
- 第一人称和敌人使用刚性组件动画。界面沿用 1280×720 透明图层，场景独立渲染。旧版部分天空、特效及图鉴内容仍有差异。
