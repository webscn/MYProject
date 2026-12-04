# Final_Project 功能与艺术参数汇总

> 审阅日期：2026-11-24　·　当前分支：`做着玩分支`
> 范围：`src/`（当前构建版本，54 个 Java 文件）与 `src_new/`（未纳入 git 的架构重写实验，56 个 Java 文件）
> 配套文档：`docs/code-structure-report.html`（逐文件功能与关联）、`docs/class-ownership-map.html`、`docs/call-paths.html`

---

## 0. 版本说明

| 版本 | 状态 | 入口 | 构建方式 |
|---|---|---|---|
| `src/` | **当前生效版本** | `app.Main` | `build.ps1` 全量编译到 `bin/`，`java -cp bin app.Main` |
| `src_new/` | 架构重写实验（`git status` 中为 `?? src_new/`） | `main.app.Main` | 未接入 `build.ps1`；仅有 `bin_new_check/` 编译产物 |

两版实现的功能集合基本相同（中国象棋对局、登录注册、存档读档、动画、音效、调试面板），差异主要在架构与视觉实现细节。本文逐一列出**功能**与**艺术参数**，并标注两版差异。`src_new/element/_Node.java` 是语法不完整的草稿，会阻塞 `src_new` 全量编译，不属于已实现功能。

---

## 1. 项目实现的全部功能

### 1.1 功能总表

| 功能域 | 具体功能 | `src` 实现位置 | `src_new` 实现位置 |
|---|---|---|---|
| 应用框架 | 主窗口「中国象棋」、自绘画布、双缓冲 | `ui.Window` | `main.app.Window` |
| 应用框架 | 60 FPS 固定步长帧循环、卡顿最多追 5 帧 | `app.Main.Ticker` | `main.app.Main.tick()/frame()` |
| 应用框架 | 独立调试窗口：帧号、FPS、场景/元素数、周期日志 | `ui.DebugWindow` | `main.app.DebugWindow` |
| 场景 | 主菜单：开始游戏 / 读取存档 / 登录 | `runtime.MenuScene` | `main.app.Scenes.MENU` |
| 场景 | 带遮罩的异步切屏（盖屏→切换→揭开） | `runtime.RuntimeCore.show()/doShow()` | `main.app.Main.swap()/reveal()` |
| 场景 | 四个场景预构建、切换只换引用 | —（每屏 `rebuild()` 重建） | `main.app.Scenes`（MENU/GAME/SAVE/LOGIN 静态装配） |
| 对局 | 10×9 棋盘、32 枚棋子、红先黑后 | `runtime.GameScene` + `runtime.Board` | `main.BoardState` + `main.elements.BoardElement` |
| 对局 | 选子 / 取消 / 换选 / 落子 / 吃子 | `runtime.Rules.click()` + `GameScene.onCell()` | `main.BoardState.click()` + `BoardElement.tap()` |
| 对局 | 单步悔棋（保存一步快照） | `GameScene.onUndo()` + `Board.snapshot/restore` | `BoardState.undo()` + `BoardElement.undo()` |
| 对局 | 退出并保存 | `GameScene.exitGame()` | `main.app.Main.exitGame()` |
| 对局 | 落点提示点：可走 / 可吃两种样式，按距离延迟出现 | `runtime.HintControl` + `GameScene.rebuildHints()` | `main.elements.HintElement` + `BoardElement.rebuildHints()` |
| 规则 | 车、马、象/相、士/仕、将/帅、炮、兵/卒七种走法 | `control/pieces/` 七个 `canReach()` 子类 | `main.Rules` 纯函数 |
| 规则 | 炮架计数、塞象眼、蹩马腿、九宫限制、过河限制 | 同上 | `main.Rules.canReach()` 内 |
| 规则 | 选中结果建模（忽略/取消选中/选中/移动+吃子） | `runtime.Rules.ClickResult`（4 个 record） | `main.BoardState.ClickResult`（4 个 record） |
| 登录 | 用户名 / 密码输入框（占位提示、密码掩码） | `control.TextBoxControl` | `main.elements.TextBoxElement` |
| 登录 | 注册并登录 / 密码校验 / 已登录态 | `runtime.LoginScene.checkAccount()` | `main.app.Scenes.checkAccount()` |
| 登录 | 保存并返回菜单 | `LoginScene.saveLogin()` | `Scenes.saveLogin()` |
| 存档 | 开局加载（`init.board`，失败回退内置开局） | `runtime.SaveManager.loadOpening()` | `main.SaveManager.loadOpening()` |
| 存档 | 对局保存（`saved.board`）、摘要（子数 / 轮次 / 修改时间） | `SaveManager.saveBoard()/readSaved()` | 同名方法 |
| 存档 | 读档页：无存档提示、读取按钮可用性、恢复对局 | `runtime.SaveScene` | `main.app.Scenes.prepareSave()/loadSaved()` |
| 账号 | `accounts.txt` 读写，用户名=密码明文校验 | `SaveManager.accounts()/saveAccounts()` | 同名方法 |
| 输入 | 鼠标悬停 / 按下 / 松开 / 点击，逆 z 序命中，禁用按钮穿透 | `interaction.InputManager` + `InteractionRouter` | `main.app.InteractionRouter`（命中路径 + 事件冒泡） |
| 输入 | 键盘退格、可打印字符、中文输入法提交 | `interaction.InputManager` | `main.app.Window` → `InteractionRouter` |
| 输入 | 输入框焦点、点空白失焦 | `InputManager.focusOn()` | `InteractionRouter.setFocus()`（≈ `document.activeElement`） |
| 动画 | 按钮悬停涟漪（铺开→收回） | `animation.Ripple` / `CancelRipple` | `main.animation.Ripple` / `CancelRipple` |
| 动画 | 按下缩小 / 松开回弹 | `animation.Press` / `CancelPress` | `main.animation.Press`（含枢轴补偿） |
| 动画 | 棋子选中环弹出 / 淡出 | `animation.SelectionPop` / `SelectionDisappear` | `main.animation.SelectionRing`（焦点反向过渡） |
| 动画 | 走子位移、被吃子淡出 | `animation.MoveTo` / `FadeTo` | `main.animation.MoveTo` / `FadeTo` |
| 动画 | 提示点延迟（Wait）后弹出 | `HintControl.delay` 逐帧递减 | `main.animation.Wait` + `Pop` |
| 动画 | 切屏幕布淡入淡出 | `DecorationControl.fadeTo()` | `main.app.Main` 对 `CURTAIN` 挂 `FadeTo` |
| 动画 | 动画集中调度、按目标/类型撤销、取消落终值 | 动画列表挂在 `Control` 上 | `main.animation.Animator`（静态注册表 + `onCancel`） |
| 音效 | 点击 / 走子 / 吃子三类提示音，队列限长 5，无设备自动静默 | `runtime.SoundManager` + `Sound` | `main.SoundManager` + `Sound` |
| 视觉体系 | 全局配色/字体常量、字体可用性探测与回退 | `render.RenderStyle` | `main.render.Palette` |
| 视觉体系 | 样式查表（款式键 → 主题双表）、换肤=换表 | —（样式随图元自带） | `main.render.Theme` / `RenderStyleKey` / `ThemeInstaller` |
| 视觉体系 | 脏标记：元素变更向根传播，根脏才重绘 | —（每帧固定 `repaint()`） | `element.Element.invalidate/isDirty` + `Main.frame()` |
| 生命周期 | 节点摘除时自动取消自身动画 | — | `Element.onAttach/onDetach` + `Animator.cancel(this)` |
| 资源 | 棋子汉字按阵营/兵种派生 | `PieceControl.text()` 模式匹配 | `PieceId.Type` ordinal → `Palette.PIECE_CHARS_*` |
| 资源 | 楚河 / 汉界文字、棋盘九宫点与炮兵位标记 | `control.BoardControl` | `main.elements.BoardShapes` |

### 1.2 交互与流程要点

- **一次完整对局流程**：菜单「开始游戏」→ `GameScene.startGame()` / `BoardState.startNew()` 载入 `init.board` → 点击己方棋子（选中环 + 提示点）→ 点击提示点（走子位移 / 吃子淡出 + 音效）→ 点击「悔棋」回滚一步 → 点击「退出并保存」写入 `saved.board` 并返回菜单。
- **读档流程**：菜单「读取存档」→ 读 `saved.board` 摘要（无存档显示「暂无存档」，读取按钮禁用）→ 点击「读取」恢复局面与轮次 → 进入对局。
- **登录流程**：菜单「登录」→ 输入用户名/密码 → 未注册则按钮显示「注册并登录」并写入账号表，已注册则校验密码 → 按钮显示「已登录」，可「保存并返回」。
- **切屏流程**：旧场景遮罩淡入（14 帧）→ 场景切换与输入状态复位 → 遮罩淡出（18 帧）；`switching` 标志防止重入。
- **规则范围**：两版均只校验单步走法合法性与占位，**未实现**将军、将帅照面、长将等全局局面合法性判定；悔棋仅保存一步快照。

### 1.3 数据格式

| 数据 | 格式 |
|---|---|
| 棋盘文件（`init.board` / `saved.board`） | 首行 `red` 或 `black` 表示轮次；随后 10 行、每行 9 项，以空格分隔；棋子 id 1–32，`0`/`.` 表示空位 |
| 开局摆法 | 红 1–9 底线、炮 10/11、兵 12–16；黑 17–25 底线、炮 26/27、卒 28–32 |
| 账号文件（`accounts.txt`） | 每行 `用户名=密码`，UTF-8；**明文存储**，用户名=密码 |
| 棋子 id | 红 1–16、黑 17–32；`slot = (id - 1) % 16`（`src_new` 由 `PieceId` 解析） |
| 兵种槽位顺序 | 车、马、象/相、士/仕、将/帅、炮/砲、兵/卒 |

---

## 2. 艺术参数汇总

### 2.1 设计语言

- 整体风格：**韩系极简（Korean Minimal）**，五色令牌——石板蓝 `slate` / 暖白 `warm-white` / 胭脂 `blush` / 鼠尾草 `sage` / 沙 `sand`。
- 高饱和色几乎不用；阴影一律用石板蓝 + 低 alpha，靠细边与留白建立层次。
- 字体策略：棋子用楷体候选族，界面用等线/黑体候选族；运行时探测本机字体，找不到回退 `Font.SERIF`。
- 视觉参数集中在两处：`src/runtime/Config.java` + `src/render/RenderStyle.java`；`src_new/main/Config.java` + `src_new/main/render/Palette.java` + `ThemeInstaller.java`。全项目无其他内联 `new Color(...)`。

### 2.2 配色令牌（src / RenderStyle）

| 令牌 | 用途 | 值 | Alpha |
|---|---|---|---|
| `PAGE_BG` | 页面底色（暖白） | `#FAF9F7` | 不透明 |
| `CARD_BG` | 卡片底色（比页面亮一档） | `#FDFCFA` | 不透明 |
| `CARD_EDGE` | 卡片描边（石板蓝） | `#3D4A5C` | 26/255 ≈ 10% |
| `CARD_SHADOW` | 卡片投影 | `#1E2429` | 10/255 ≈ 4% |
| `GRID_LINE` | 棋盘线（近墨色，不当 UI 卡片） | `#2B3035` | 不透明 |
| `DOT` | 九宫点 | `#3D4A5C` | 70/255 ≈ 27% |
| `RIVER_TEXT` | 河界文字 | `#3D4A5C` | 90/255 ≈ 35% |
| `BUTTON_TEXT` | 按钮/正文主色 | `#3D4A5C` | 不透明 |
| `BUTTON_BG_DISABLED` | 按钮禁用底色 | `#F3F1EE` | 不透明 |
| `MIN_WHITE` | 按钮常态底（暖白） | `#FAF9F7` | 不透明 |
| `MIN_TEXT` | 按钮文字（同石板蓝） | `#3D4A5C` | 不透明 |
| `MIN_EDGE` | 按钮超细边框 | `#3D4A5C` | 26/255 ≈ 10% |
| `MIN_SHADOW` | 按钮极浅投影 | `#3D4A5C` | 10/255 ≈ 4% |
| `RED_PIECE` | 红方棋子面 | `#C0392B` | 不透明 |
| `BLACK_PIECE` | 黑方棋子面 | `#2C3E50` | 不透明 |
| `PIECE_TEXT` | 棋子上的字 | `#FBFBF8` | 不透明 |
| `PIECE_SHADOW` | 棋子投影 | `#1E2429` | 48/255 ≈ 19% |
| `HIGHLIGHT_RING` | 选中环 | `#743D40` | 不透明 |
| `HINT_FILL` | 可走空格提示点 | `#743D40` | 不透明 |
| `HINT_FILL_CANEAT` | 可吃敌子提示点 | `#743D40` | 140/255 ≈ 55% |
| `TEXT_BOX_BG` | 输入框常态底（暖调凹进） | `#F2F1EC` | 不透明 |
| `TEXT_BOX_EDGE` | 输入框常态描边（= `CARD_EDGE`） | `#3D4A5C` | ≈ 10% |
| `TEXT_BOX_BG_SELECTED` | 输入框焦点底 | `#FFFDFB` | 不透明 |
| `TEXT_BOX_EDGE_SELECTED` | 输入框焦点描边（实色加重） | `#3D4A5C` | 不透明 |
| `TEXT_BOX_TEXT` | 输入文字（= `BUTTON_TEXT`） | `#3D4A5C` | 不透明 |
| `TEXT_BOX_PLACEHOLDER` | 占位提示 | `#AFB4BC` | 不透明 |
| `LABEL_TEXT` | 标签正文（= `BUTTON_TEXT`） | `#3D4A5C` | 不透明 |
| `LABEL_TEXT_WEAK` | 标签次要说明 | `#8E96A3` | 不透明 |
| `RIPPLE_COLOR` | 悬停涟漪 | `#3D4A5C` | 30/255 ≈ 12% |
| `BACKDROP_BLUE` | 菜单背景淡蓝圆 | `#C9D8DC` | 120/255 ≈ 47% |
| `BACKDROP_BLUSH` | 菜单背景淡粉大圆 | `#E8CDC8` | 120/255 ≈ 47% |
| `BACKDROP_PILL_BLUSH` | 左上药丸 | `#E0C0BA` | 140/255 ≈ 55% |
| `BACKDROP_PILL_BLUE` | 右上药丸 | `#C5D4D8` | 140/255 ≈ 55% |
| `BACKDROP_DOT` | 两侧小点 | `#B9C0BE` | 150/255 ≈ 59% |
| `BACKDROP_DOT_ACCENT` | 中间略大的粉点 | `#D8B4B4` | 170/255 ≈ 67% |

### 2.3 配色令牌（src_new / Palette）

| 令牌 | 用途 | 值 | Alpha |
|---|---|---|---|
| `PAGE_BG` / `CARD_BG` | 页面 / 卡片底色 | `#FAF9F7` / `#FDFCFA` | 不透明 |
| `CARD_EDGE` | 卡片描边 slate 8% | `#3D4A5C` | 20/255 ≈ 8% |
| `CARD_SHADOW` | 卡片投影 slate 6% | `#3D4A5C` | 15/255 ≈ 6% |
| `GRID_LINE` | 棋盘线 slate 45% | `#3D4A5C` | 115/255 ≈ 45% |
| `DOT` | 九宫点 slate 22% | `#3D4A5C` | 56/255 ≈ 22% |
| `RIVER_TEXT` | 河界文字 slate 40% | `#3D4A5C` | 102/255 ≈ 40% |
| `MIN_WHITE` | 按钮常态底 | `#FAF9F7` | 不透明 |
| `MIN_WHITE_HOVER` | 悬停底（Muted Whisper） | `#F3F1EE` | 不透明 |
| `MIN_WHITE_PRESSED` | 按下底（Soft Press） | `#E8E5E0` | 不透明 |
| `MIN_TEXT` / `LABEL_TEXT` | 按钮文字 / 标签正文 | `#3D4A5C` | 不透明 |
| `MIN_EDGE` / `MIN_SHADOW` | 按钮描边 / 投影 | `#3D4A5C` | 20/255 ≈ 8% / 15/255 ≈ 6% |
| `RED_PIECE` | 红方棋子（胭脂 blush） | `#775D5E`（rgb 119,93,94） | 不透明 |
| `BLACK_PIECE` | 黑方棋子（石板蓝） | `#3D4A5C` | 不透明 |
| `PIECE_RED_TEXT` / `PIECE_BLACK_TEXT` | 棋子字（暖白） | `#FAF9F7` | 不透明 |
| `PIECE_SHADOW` | 棋子投影 slate 12% | `#3D4A5C` | 31/255 ≈ 12% |
| `HIGHLIGHT_RING` | 选中环 | `#14200F`（rgb 20,32,15） | 不透明 |
| `HINT_FILL` | 可走提示点 | `#14200F`（rgb 20,32,15） | 不透明 |
| `HINT_FILL_CANEAT` | 可吃提示点（sage 55%） | `#A8C5B8` | 140/255 ≈ 55% |
| `RIPPLE_COLOR` | 涟漪 slate 10% | `#3D4A5C` | 26/255 ≈ 10% |
| `CURTAIN_COLOR` | 切屏幕布（暖白不透明） | `#FAF9F7` | 不透明 |
| `TEXT_BOX_BG` | 输入框常态底（沙 sand 压暖白） | `#E8D4B8` | 90/255 ≈ 35% |
| `TEXT_BOX_BG_SELECTED` | 焦点底 | `#FFFDFB` | 不透明 |
| `TEXT_BOX_EDGE_SELECTED` | 焦点描边（唯一加重的线） | `#3D4A5C` | 不透明 |
| `TEXT_BOX_PLACEHOLDER` | 占位提示 slate 45% | `#3D4A5C` | 115/255 ≈ 45% |

> 注：`src_new` 中 `HIGHLIGHT_RING` 与 `HINT_FILL` 的源码注释分别写着 blush / sage，但实际数值同为 `#14200F`（近黑绿）；以数值为准。

### 2.4 主题样式映射（src_new / ThemeInstaller）

启动时 `ThemeInstaller.setup()` 调一次，把配色登记进 `Theme` 的图形表与文字表；键不存在时静默不画（≈ CSS 无效声明）。

| 样式键 | 类型 | 填充 / 文字 | 描边 | 线宽 |
|---|---|---|---|---|
| `BOARD_BACKGROUND` | 图形 | `PAGE_BG` | — | 0 |
| `BOARD_CARD_SHADOW` | 图形 | `CARD_SHADOW` | — | 0 |
| `BOARD_CARD_BG` | 图形 | `CARD_BG` | — | 0 |
| `BOARD_CARD_EDGE` | 图形 | — | `CARD_EDGE` | 1 |
| `BOARD_GRID_LINE` | 图形 | — | `GRID_LINE` | 1 |
| `BOARD_GRID_EDGE` | 图形 | — | `GRID_LINE` | 1.8 |
| `BOARD_DOT` | 图形 | `DOT` | — | 0 |
| `BOARD_RIVER_TEXT` | 文字 | `RIVER_FONT` / `RIVER_TEXT` | — | — |
| `BUTTON_SHADOW` | 图形 | `MIN_SHADOW` | — | 0 |
| `BUTTON_FACE` | 图形 | `MIN_WHITE` | — | 0 |
| `BUTTON_FACE_HOVER` | 图形 | `MIN_WHITE_HOVER` | — | 0 |
| `BUTTON_FACE_PRESSED` | 图形 | `MIN_WHITE_PRESSED` | — | 0 |
| `BUTTON_EDGE` | 图形 | — | `MIN_EDGE` | 1 |
| `BUTTON_TEXT` | 文字 | `MENU_BUTTON_FONT` / `MIN_TEXT` | — | — |
| `GAME_BUTTON_TEXT` | 文字 | `GAME_BUTTON_FONT` / `MIN_TEXT` | — | — |
| `LABEL_TEXT` | 文字 | `LABEL_FONT` / `LABEL_TEXT` | — | — |
| `HINT_NORMAL` | 图形 | — | `HINT_FILL` | `HINT_EDGE_WIDTH` = 2 |
| `HINT_CAN_EAT` | 图形 | `HINT_FILL_CANEAT` | — | 0 |
| `PIECE_SHADOW` | 图形 | `PIECE_SHADOW` | — | 0 |
| `PIECE_RED_FACE` | 图形 | `RED_PIECE` | — | 0 |
| `PIECE_BLACK_FACE` | 图形 | `BLACK_PIECE` | — | 0 |
| `PIECE_RED_TEXT` | 文字 | `PIECE_FONT` / `PIECE_RED_TEXT` | — | — |
| `PIECE_BLACK_TEXT` | 文字 | `PIECE_FONT` / `PIECE_BLACK_TEXT` | — | — |
| `PIECE_RING_HIDDEN` | 图形 | 空（不画） | — | 0 |
| `PIECE_RING_FOCUSED` | 图形 | — | `HIGHLIGHT_RING` | `RING_WIDTH` = 3 |
| `RIPPLE` | 图形 | `RIPPLE_COLOR` | — | 0 |
| `CURTAIN` | 图形 | `CURTAIN_COLOR` | — | 0 |
| `TEXT_BOX_FACE` | 图形 | `TEXT_BOX_BG` | — | 0 |
| `TEXT_BOX_FACE_SELECTED` | 图形 | `TEXT_BOX_BG_SELECTED` | — | 0 |
| `TEXT_BOX_EDGE` | 图形 | — | `CARD_EDGE` | `TEXT_BOX_EDGE_WIDTH` = 1.2 |
| `TEXT_BOX_EDGE_SELECTED` | 图形 | — | `TEXT_BOX_EDGE_SELECTED` | 1.2 |
| `TEXT_BOX_TEXT` | 文字 | `TEXT_BOX_FONT` / `MIN_TEXT` | — | — |
| `TEXT_BOX_PLACEHOLDER` | 文字 | `TEXT_BOX_FONT` / `TEXT_BOX_PLACEHOLDER` | — | — |

### 2.5 字体与字号

| 用途 | 字号 | 字体族候选（按顺序取本机第一个可用） |
|---|---|---|
| 棋子汉字 | 30 | `KaiTi`, `STKaiti`, `Kaiti SC`, `KaiTi_GB2312`, `AR PL UKai CN`, `Noto Serif CJK SC`, `Source Han Serif SC` |
| 河界文字 | 19 | `DengXian Light`, `等线 Light`, `DengXian`, `等线`, `Microsoft YaHei`, `PingFang SC`, `Noto Sans SC`, `Noto Sans CJK SC`, `SimHei`, `WenQuanYi Micro Hei` |
| 菜单按钮 | 22 | 同上（界面默认族） |
| 对局按钮 | 15 | 同上 |
| 文本框 | 15 | 同上 |
| 标题（src） | 22 | 同上 |
| 标签正文 | 14 | 同上 |

- 两版字号一致；`src` 多一个 `TITLE_FONT`（22）。
- 统一回退：`new Font(Font.SERIF, Font.PLAIN, size)`；全部为 `Font.PLAIN`。
- `src_new` 的 `GraphicPainter.textWidth(Font,String)` 是全项目唯一测宽入口，保证布局与绘制同一把尺。

### 2.6 几何与布局参数

**棋盘与画布（两版一致）**

| 参数 | 值 | 说明 / 派生 |
|---|---|---|
| `ROWS` × `COLS` | 10 × 9 | 棋盘行/列 |
| `CELL_SIZE` | 62 px | 一格像素 |
| `MARGIN` | 36 px | 棋盘外沿留白 |
| `CARD_PADDING` | 26 px | 棋盘卡片内边距 |
| `GRID_W` | **568 px** | `62 × (9−1) + 36 × 2` |
| `GRID_H` | **630 px** | `62 × (10−1) + 36 × 2` |
| `SIDE_PADDING` | 168 px | 右侧放对局按钮 |
| `CANVAS_W` | **788 px** | `GRID_W + 26 × 2 + 168` |
| `CANVAS_H` | **682 px** | `GRID_H + 26 × 2` |
| `gridX(col)` / `gridY(row)` | `round(MARGIN + n × 62) + 26` | 格坐标→像素的唯一换算 |
| 棋子半径 | 23 px | 棋子阴影偏移 (+2, +4) |
| 选中环半径 / 线宽 | 31 px / 3 px | — |
| 九宫点半径 | 3 px | 河界中心列：左 2、右 6 |
| 九宫点槽位（src_new） | `(2,1)(2,7)(7,1)(7,7)` + 第 3/6 行各列 0/2/4/6/8 | 共 14 个 |
| 卡片圆角 | 10（src_new 为半径，调用处 ×2 当直径） | `src` 为直径常量 |
| 棋盘卡片阴影偏移（src_new） | 4 px（右下） | — |
| 点击命中半径（src） | 31 px | 提示点命中半径（src_new）28 px，小于半格避免抢邻格 |

**控件尺寸（两版一致，除圆角写法）**

| 控件 | 参数 | 值 |
|---|---|---|
| 菜单按钮 | 宽 × 高 | 240 × 56 px |
| 菜单按钮 | 竖排间距 / 整摞顶端 | 18 px / `MENU_TOP = 239` px（垂直居中） |
| 按钮圆角 | `src` | 直径上限 32，占短边比例 0.57 |
| 按钮圆角 | `src_new` | 半径上限 16，占短边比例 0.285（等价视觉） |
| 按钮描边 / 阴影 | `src` 0.8 px / y 偏移 1.5 px；`src_new` 1 px / y 偏移 1.5 px | — |
| 文本框 | 宽 × 高 | 240 × 44 px，圆角 10，描边 1.2 px，内边距 12 px，最大 20 字符 |
| 登录页 | 整摞顶端 | `LOGIN_TOP = 177` px |
| 存档页 | 标题高 / 卡片 | 40 px / 360 × 110 px，整摞顶端 `SAVE_TOP = 183` px |
| 对局侧边按钮 | 宽 × 高 | 132 × 40 px，距右上 18 px，上下间距 10 px，左端 x = 638 px |
| 提示点 | 作画半径 / 描边 | 11 px / 2 px |
| 涟漪基础半径（src_new） | 1.0（单位圆；真实半径由动画写 scale） | 宿主按钮裁剪 |

### 2.7 动画节奏与缓动

**帧参数（60 FPS 下的近似时长）**

| 参数 | src | src_new | 时长 |
|---|---|---|---|
| 常规动画帧数 / 走子位移 | `ANIMATION_FRAMES = 8` | 同 | ≈ 133 ms |
| 被吃子淡出 | 8 帧 | 8 帧 | ≈ 133 ms |
| 幕布盖住 / 揭开 | 14 / 18 帧 | 同 | ≈ 233 / 300 ms |
| 选中环弹出 | 9 帧 | 9 帧 | ≈ 150 ms |
| 提示点弹出 | 4 帧 | 4 帧 | ≈ 67 ms |
| 提示点逐格延迟 | 2 帧/格 | 同 | ≈ 33 ms/格 |
| 提示点起始尺寸 | 0.0 | 0.0 | 从 0 弹到满 |
| 选中环起始倍率 | 1.15 | 1.15 | 从放大收到 1 |
| 按下目标倍率（按钮 / 棋子） | 0.94 / 0.88 | 同 | — |
| 按下步进 / 松手步进 / 吸附阈值 | 0.75 / 1.35 / 0.002 | 同 | 松手 >1 自带过冲 |
| 涟漪铺开 / 收回步进 / 吸附 | 0.5 / 0.3 / 6.0 px | 同 | 按速度系数，越近越慢 |
| 涟漪基础半径 | 由按钮形状计算 | 1.0 单位圆 | — |
| 帧循环 | `TARGET_FPS = 60`，Ticker 最多追 5 帧 | 同 | — |

**缓动曲线（源码公式）**

| 曲线 | 公式 | 用途 |
|---|---|---|
| `LINEAR`（src） | `t → t` | 线性补间 |
| `EASE_IN_OUT`（两版） | `t < 0.5 ? 2t² : 1 − (−2t+2)² / 2` | 淡入淡出、选中环收起、被吃淡出 |
| `BACK_OUT`（两版） | `1 + 2.70158(t−1)³ + 1.70158(t−1)²` | 选中环展开、提示点弹出 |
| `EASE_OUT_QUAD_FRAMELESS`（src） | `t → 1 − t` | 涟漪铺开的速度系数 |
| `REMAINING_LINEAR`（src_new） | `t → 1 − t` | 涟漪收回的速度系数（不是 progress→progress 曲线） |

**动画职责差异**：`src` 的动画挂在控件自身并由 `Control.update()` 推进；`src_new` 由静态 `Animator` 集中托管，取消时 `onCancel()` 必须落终值（`Press→1.0`、`MoveTo→终点`、`FadeTo→终值但不跑 onDone`、`SelectionRing→焦点已丢则收 0`、`Ripple→scale 0`）。

### 2.8 界面文案

| 场景 / 元素 | 文案 |
|---|---|
| 窗口标题 | 中国象棋 |
| 菜单按钮 | 开始游戏 / 读取存档 / 登录 |
| 登录页 | 用户名 / 密码 / 登录 / 注册并登录 / 已登录 / 保存并返回 |
| 存档页 | 存档 / 暂无存档 / 读取 / 返回 |
| 对局按钮 | 退出并保存 / 悔棋 |
| 棋盘河界 | 楚　河 / 漢　界 |
| 棋子（红） | 車 / 馬 / 相 / 仕 / 帥 / 炮 / 兵 |
| 棋子（黑） | 車 / 馬 / 象 / 士 / 將 / 砲 / 卒 |
| 摘要格式 | `N 子 · 红方走｜黑方走 · 时间未知或文件修改时间` |
| 调试窗口 | 调试 / `当前帧数 %d　FPS %.1f` / `%s　帧 %d　场景 %d　提示 %d`（src）或 `元素 %d`（src_new） |
| 错误/提示 | 棋盘文件不可用,改用内置开局 / 读取棋盘文件失败 / 保存存档失败 / 保存账号失败 / 账号已保存, 共 N 条 / 非法棋子 id 等 |

### 2.9 音效与资源参数

| 参数 | 值 |
|---|---|
| 音效种类 | `CLICK`（按下）、`MOVE`（走子）、`CAPTURE`（吃子） |
| 音频文件 | 两版均只加载 `sound_3.wav`（classpath `/sounds/`，找不到回退 `user.dir` 下源码目录），三种音效共用同一 `Clip` |
| 播放队列 | 最多 5 个，满时丢弃最早一个；上一支播完才播下一支 |
| 总开关 | `SOUND_ENABLED = true`；无音频设备时自动静默 |
| 资源文件 | `sound_1.wav` 13,996 B / `sound_2.wav` 66,894 B / `sound_3.wav` 3,688 B（两版各一份） |

### 2.10 控件 ID 分段

| 版本 | 分段规则 |
|---|---|
| `src` | 固定控件 100–115（`ID_BOARD=100` … `ID_CURTAIN=115`，每屏各占一个遮罩）；提示点从 `HINT_BASE=200` 起动态分配 |
| `src_new` | 棋子 1–32（业务 id）；固定控件 40–56（写死在 `Widget` 枚举，如 `CURTAIN=55`、`ROOT=56`）；提示点 100–199；涟漪 200–299；选中环 300–331（`RING_BASE + 棋子 id`，不二次发号） |

---

## 3. 两版艺术参数差异速查

| 项目 | src | src_new |
|---|---|---|
| 红方棋子 | `#C0392B`（高饱和朱红） | `#775D5E`（低饱和胭脂） |
| 黑方棋子 | `#2C3E50` | `#3D4A5C`（与石板蓝统一） |
| 棋子字 | 单一 `PIECE_TEXT #FBFBF8` | 红子/黑子分别登记，均为 `#FAF9F7` |
| 选中环 / 可走提示点 | `#743D40`（胭脂） | `#14200F`（近黑绿，注释称 sage/blush 与数值不一致） |
| 可吃提示点 | `#743D40` @55% | `#A8C5B8` @55% |
| 棋盘线 | `#2B3035` 不透明 | `#3D4A5C` @45% |
| 卡片描边 / 投影 | slate 10% / `#1E2429` 4% | slate 8% / slate 6% |
| 按钮悬停/按下 | 仅涟漪压色 + 缩放 | 独立底色 `#F3F1EE` / `#E8E5E0` + 缩放 |
| 文本框常态底 | `#F2F1EC` 不透明 | `#E8D4B8` @35%（沙色） |
| 菜单背景装饰 | 淡蓝/淡粉圆与药丸（6 色） | 无（背景由 `PAGE_BG` 单一暖白承担） |
| 圆角单位 | 直径上限 32、比例 0.57 | 半径上限 16、比例 0.285（视觉等价） |
| 样式管理 | 颜色随图元自带（RenderStyle 常量被直接引用） | `StyleKey → Theme` 双表查表，缺键不画 |
| 提示点命中半径 | 共用 `HIT_RADIUS = 31` | 专用 `HINT_HIT_RADIUS = 28` |
| 标题字号 | `TITLE_FONT = 22` | 无独立标题字体（标签 14 / 菜单 22） |

---

## 4. 参数源码索引

| 参数类别 | `src` | `src_new` |
|---|---|---|
| 尺寸 / 帧数 / ID / 动画节奏 | `src/runtime/Config.java` | `src_new/main/Config.java` |
| 配色 / 字体 | `src/render/RenderStyle.java` | `src_new/main/render/Palette.java` |
| 样式表映射 | —（图元自带色） | `src_new/main/render/ThemeInstaller.java` |
| 样式键表 | — | `src_new/main/render/RenderStyleKey.java` |
| 文案 | `src/control/ControlFactory.java`、`src/runtime/*Scene.java` | `src_new/main/Config.java`、`src_new/main/app/Scenes.java` |
| 棋子字形 | `src/control/PieceControl.text()` | `src_new/main/render/Palette.java` + `main/PieceId.java` |
| 缓动曲线 | `src/animation/Easing.java` | `src_new/main/animation/Easing.java` |
| 音效 | `src/runtime/SoundManager.java` | `src_new/main/SoundManager.java` |
| 存档格式 | `src/runtime/SaveManager.java` | `src_new/main/SaveManager.java` |

> 所有数值均直接取自源码常量；`alpha` 百分比为 `alpha / 255` 的近似值（四舍五入到整数）。如源码注释与数值冲突，以数值为准。
