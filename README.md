# 深廊 · 符文回响 v15.2

## 项目简介

《深廊 · 符文回响》是一款第一人称迷宫解谜游戏。玩家在随机生成的迷宫中探索，避开或击退守卫，破解织星、潮汐、折光和寻钟四类机关，最终返回中央星门。

## 运行说明

### 直接游玩

[下载 Windows 免安装版](https://github.com/YNight-yexing/RuneEchoes/releases/download/v15.2/RuneEchoes-15.2-Win64-Portable.zip)。完整解压后，双击 RuneEchoes 文件夹内的 `RuneEchoes.exe`。请保留同目录的 app、runtime 和 UE 文件夹。无需安装 Java 或虚幻引擎。

### 从源码编译

[下载包含全部资源的源码包](https://github.com/YNight-yexing/RuneEchoes/releases/download/v15.2/RuneEchoes-15.2-BuildAndPlay.zip)。如果已克隆本仓库，请将完整源码包中 assets 下的 Originals、Meshes 和 UE5_Nocturne_Forge_Pack 三个目录复制到仓库的 assets 目录。

#### 编译环境

- Windows 10 或 11（64 位），显卡支持 DirectX 12。
- PowerShell 7，确保可以运行 `pwsh`。
- 完整的 JDK 21，将 `JAVA_HOME` 设为 JDK 安装目录。
- Unreal Engine 5.9，安装 Win64 构建平台和引擎自带的 Python 编辑器插件。
- Visual Studio 的 C++ 游戏开发工具、MSVC 14.50、Windows SDK 和 .NET Framework SDK 4.8。

#### 编译并启动

1. 将压缩包完整解压到较短的英文路径，例如 `D:\Games\RuneEchoes-15.2`。所需美术资源已包含在包内。
2. 双击 `BuildAndPlay.cmd`。如果脚本未找到引擎，请将环境变量 `UE_ENGINE` 设为引擎的 Engine 目录，例如 `D:\Epic Games\UE_5.9\Engine`，再重新运行。
3. 等待编译和打包完成，游戏会自动启动。首次运行需要编译着色器，请耐心等待。若构建失败，请查看 `Build\时间戳\` 下的日志。

#### 再次运行

直接打开 `Build\时间戳\Release\RuneEchoes\RuneEchoes.exe`。如需在其他电脑上游玩，请复制整个 `Release\RuneEchoes` 文件夹。
