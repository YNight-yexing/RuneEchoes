# 从源码构建

以下步骤适用于 main 分支。v15.1 下载包内的 Sources 保留了发布时的目录结构。

## Java 测试

在 Windows 的仓库根目录打开 PowerShell 7。用本机 JDK 21 路径替换示例路径。

```powershell
$jdk = 'C:\Program Files\Java\jdk-21'
.\tools\build.ps1 -JavaHome $jdk -JavaOnly
```

此步骤编译 game/src 和 game/tests，打包 assets/UI/art，运行 ReleaseTest、UITest 和 WeaveTest。测试使用单独的用户设置目录。三档难度各测试 24 组种子与解谜顺序，通关模拟关闭怪物。

## Windows 完整构建

需要 JDK 21、UE 5.9、MSVC 14.50 和 .NET Framework SDK 4.8。建议使用较短的仓库路径。请关闭正在使用同一工程的 UE 编辑器。

从 [v15.1 Windows 包](https://github.com/YNight-yexing/RuneEchoes/releases/tag/v15.1) 解压 RuneEchoes/Sources。只需将下列三个资源目录放进 assets。首次配置时可运行以下命令。

```powershell
$source = 'D:\RuneEchoes\Sources'
foreach ($folder in 'Originals','Meshes','UE5_Nocturne_Forge_Pack') {
    Copy-Item -LiteralPath (Join-Path $source $folder) -Destination .\assets -Recurse
}
.\tools\build.ps1 -JavaHome $jdk -ue 'D:\UE_5.9\Engine'
```

每次构建的日志和产物分别存放在 `Build/<时间戳>/` 下。完成后运行 `Release/RuneEchoes/RuneEchoes.exe`，保留同目录的 UE、app 和 runtime。启动器通过本机端口 39414 连接 UE。

## 构建流程

- game/src/MazeGame.java 与 Weave.java 负责玩法，Stage.java 生成场景与动画姿态，Bridge.java 负责进程通信和界面。
- unreal/Forge.uproject 用于导入。tools/unreal/originals.py 读取原始 GLB，编号 58–68 使用组合网格。upgrade.py 导入守卫并调整纹理。nocturne.py 使用 8192×4096 夜空。look142.py 和 tide.py 生成机关、光路、远山及水面材质。
- assets/Body28.glb 已完成蒙皮。如需重新绑定，可用 Blender 运行 tools/blender/rig.py，输出会覆盖此文件。
- unreal/Echo.uproject 是运行时工程。unreal/Source/Echo 负责相机、输入、实例化、灯光与 2560×1440 界面合成。新剑保留在 unreal/Content/RelicSword，维持 UE 资源引用。
