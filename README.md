# 深廊 · 符文回响

一款第一人称迷宫解谜游戏。循着钟声找到观测台，转动水轮改变桥位，在星线与光路之间寻找回到中心的路。

**[下载 v15.2 · Windows x64](https://github.com/YNight-yexing/RuneEchoes/releases/download/v15.2/RuneEchoes-15.2-Win64.zip)**　[所有版本](https://github.com/YNight-yexing/RuneEchoes/releases)　[更新记录](CHANGELOG.md)　[构建指南](docs/BUILD.md)

## 开始游戏

完整解压后运行 `RuneEchoes.exe`。需要 DirectX 12，包内已包含 Java 运行环境。首次启动请等待引擎初始化，同一时间只运行一个实例。

| 操作 | 按键 |
| --- | --- |
| 移动、冲刺 | WASD、Shift |
| 转向、挥剑或探钟 | 鼠标、左键 |
| 操作机关 | F |
| 打开地图、切换谜题 | M、↑ ↓ 或小键盘 8 / 2 |
| 查看提示 | H |
| 收线或降台 | R |
| 暂停 | Esc |

<details>
<summary>轻松与标准 · 潮汐关卡提示（含解法）</summary>

在地图上选中潮汐。圆圈是水轮，方块是桥。转动水轮会反转关联桥的升降状态。

1. 让 1、2 号桥一升一降，其余桥全部升起。走过升起的主桥，到达对岸。
2. 乘金色电梯上楼，到桥心按 F 转向，沿蓝色通道走到闸台中央。
3. 低头瞄准桥外蓝环，按 F 换潮。回桥心转向，下楼走过另一座主桥。

</details>

## v15.2 · 困难潮汐

按 M 切换到潮汐提示。每局随机 4–6 座桥，地面水轮与桥数量相同。每个水轮反转 1–3 座桥，必定包括同号桥。单桥水轮最多一个，至少半数水轮同时控制三座桥。地图中白色表示升起，蓝色表示沉下。上层大水轮按 F 反转所有桥。

按编号从小到大完整渡过每座桥，再让当前状态与目标状态一致。可以先调好，也可以过完再调。

目标桥态、水轮与桥的数量、水轮关联哪座桥随机生成。

## 工程目录

| 目录 | 内容 |
| --- | --- |
| [game](game/) | Java 迷宫生成、四类解谜、战斗、界面和测试 |
| [unreal](unreal/) | Unreal Engine 5.9 工程、C++ 渲染与输入、剑模型 |
| [assets](assets/) | 界面素材和守卫模型 |
| [tools](tools/) | Windows 构建脚本、UE 资源导入和 Blender 蒙皮工具 |
| [docs](docs/) | 构建说明、操作指南和[素材署名](docs/SOURCES_AND_LICENSES.md) |

历史源码可在 [v13.1 的 Godot 工程](https://github.com/YNight-yexing/RuneEchoes/tree/v13.1/world) 和 [v15.1 发布时的目录](https://github.com/YNight-yexing/RuneEchoes/tree/v15.1) 中查看。
