# 来源、署名与许可 / Sources & Licenses

本夜景包不包含白昼、晨昏或云海底片。四套天空的全部最终像素均由本地 Blender / Cycles 重新渲染。天文底图与月面反照率来自 NASA 公开科学可视化资源；月相、地照、月晕、极光与夜雾是本地 Blender 原创程序化层。

## 1. 星野与银河底图 — NASA SVS *Deep Star Maps 2020*

- 资源页：https://science.nasa.gov/svs/deep-star-maps-2020/
- 使用的源文件：`starmap_2020_8k.exr`（恒星 + 本银河系全天空）、`milkyway_2020_8k.exr`（04 的极弱银河强调层）。
- 制作：NASA's Scientific Visualization Studio；星图由 Gaia DR2、Hipparcos-2、Tycho-2、UCAC3、XHIP、Yale Bright Star Catalog 等公开星表与银河背景数据构建。Gaia DR2 数据团队：ESA / Gaia / DPAC。
- 使用方式：作为 360° 天球底图；本包对其做了世界旋转、整体压暗、冷靛蓝染色、饱和/对比调色，并在接近地平线处叠加消光；原始星图不随包分发。
- NASA 内容通常不受美国版权保护（NASA 标志、徽记等除外）；NASA 不背书本项目。请遵守 NASA Media Usage Guidelines：https://www.nasa.gov/nasa-brand-center/images-and-media/ 。

## 2. 月面反照率贴图 — NASA SVS *CGI Moon Kit*

- 资源页：https://svs.gsfc.nasa.gov/4720
- 使用的源文件：`lroc_color_2k.jpg`（CGI Moon Kit 的 LROC WAC 彩色反照率等距柱状贴图）。
- 制作/署名：NASA Scientific Visualization Studio / CGI Moon Kit（Ernie Wright 等），基于 NASA LRO / LROC WAC 观测。
- 使用方式：仅作为程序化球形月面反照率纹理；月轮位置、角直径、球面法线、太阳相位照明、地照、边缘柔化、光晕全部由本地 Blender World 节点原创生成，不是 NASA 成品月相图片。

## 3. 本包原创部分与输出

- 原创程序化内容：全部四张的极光帘幕（多层 3D 噪声折叠、垂直射线、氧绿-青蓝-电离紫高度色阶、柔和暗角）、月相/地照/月晕、低空夜雾、暗靛蓝大气渐变、暗色下半球渐变、调色与最终布光。
- 源天文底图并未直接随包分发。本包 EXR/HDR 与预览是为 Rune Echoes 在本地 Blender 中重新渲染的作品；项目专用脚本与艺术指导未另行声明独立许可。NASA 未背书本包。
- 复现所需 NASA 文件可用 `Nocturne_Source/fetch_nasa_sources.py` 下载；渲染依赖 Blender 5.1 自带 Cycles / NumPy / Python 标准库。Pillow 仅用于文档、总览拼图与校验。
