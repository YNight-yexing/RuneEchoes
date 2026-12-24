# 深廊 · 符文回响

第一人称遗迹迷宫游戏 · Windows x64 · Java

**13.0 · 遗迹新貌**　新版遗迹、守卫、武器、解谜机关和天空。主菜单按 F8 浏览 91 项遗迹图鉴。两个启动器均优先请求独立显卡。

[下载完整游戏](https://github.com/YNight-yexing/RuneEchoes/releases/download/v13.0/RuneEchoes-13.0-Win64.zip) · [版本记录](CHANGELOG.md) · [操作说明](开始游戏.txt)

完整解压后运行 RuneEchoes.exe，保留旁边的 app 与 runtime 文件夹。无需单独安装 Java。

## 源码与资源

src 保留此版本的源文件。运行环境、原生库及含美术资源的 JAR 随发行包提供。重新编译时，请在同版本发行包的 RuneEchoes 目录中使用 src，具体步骤见操作说明。GitHub 自动生成的 Source code 压缩包仅用于查看源码。
<br>发行包的 app/Relics.gz 包含转换后的模型和材质。独立 GLB 原始库不随源码分发。重新转换需用 Python、NumPy 与 Pillow 运行 src/pack.py，参数依次为原始库路径、输出文件路径。
