# 架构与协议

## 注册

`MainActivity`、开机广播和夏杰的重新注册请求都会调用 `SharjeckRegistrar`。注册 Intent 包含：

- Action：`com.peasun.aispeech.action.app.register`
- 目标包：`com.peasun.aispeech`
- `package_name` / `api_package`：本应用包名
- `category`：`0x20`（音乐）

应用不包含夏杰主程序源码，也不假设其内部路由算法。

## 指令边界

`MusicBridgeService` 只接受 `com.peasun.aispeech.action.music`。`MusicCommandParser` 将 Intent extras 转成与 Android 无关的 `MusicCommand`，再交给 `LxMusicSchemes` 构造固定 Scheme。

转发 Intent 显式设置 `cn.toside.music.mobile`，不接收调用方提供的 URI、包名或组件名，因此不能把该桥接器当作任意 Intent 启动器。

搜歌时如果检测不到洛雪进程，服务先发送洛雪启动 Intent，等待 8 秒让 React Native 首页和 deep-link 监听器完成初始化，再发送一次搜索 Scheme。洛雪已经在运行时直接发送 Scheme。新指令会取消尚未执行的旧搜索，避免连续语音操作互相覆盖。

服务只短时运行，在最后一条已调度的指令执行后约两秒停止。是否能在进程未运行时收到新指令由夏杰的显式服务调用和系统策略共同决定。

## 搜索参数

优先使用 `songName` 和 `singerName` 构造 JSON；缺少 `songName` 时使用 `keyword`。桥接器根据夏杰提供的字段区分歌名与歌手，不对文本做猜测。

ZL-Music 1.9.35 的 `searchPlay` 要求 `name` 非空，并把非空的 `name` 作为歌名匹配条件。只有 `singerName` 时发送 `name=" "` 和结构化 `singer`：洛雪会 trim 搜索词，再按歌手筛选结果并播放第一条。只有歌名时仍发送普通 `name`，不会附加歌手条件。

所有文本经过 JSON 转义与 UTF-8 URL 编码，空格使用 `%20`，避免洛雪的 `decodeURIComponent` 把 `+` 当成普通字符。

## 歌手电台

仅携带 `singerName` 的搜歌指令走 ZL-Music 1.9.36 新增的 `lxmusic://singer/radio?data={"name":...,"openPlayer":true}`。洛雪负责解析歌手（含 TX / WY 互为兜底）、拉取热门歌曲、去重洗牌、写入临时列表 `singer_radio__<source>_<id>` 并进入播放页，因此桥接器不再请求无障碍点击。

服务在转发前读取 `cn.toside.music.mobile` 的 versionCode；低于 281001（1.9.36 build 281）或读不到包信息时回退到 `searchPlay`，避免旧版本静默忽略 `singer/radio` 导致点歌无反应。冷启动等待与取消旧指令的逻辑对两条路径一致。

## 可选播放页导航

`PlaybackPageAccessibilityService` 是同一个应用内的可选服务，接收窗口状态与内容变化事件，不请求手势能力。它通过获得焦点的应用窗口判断前台包名，避免把系统浮层误认为用户正在使用的应用。

`PlaybackPageAccessibilityService` 通过窗口切换事件记录前台包名；夏杰语音浮层不改变这个状态，所以在洛雪内唤醒仍被视为洛雪内。尚未观察到窗口时才回退到系统进程前台状态。已经在洛雪内时不请求页面点击。从其他 App 点歌时，Scheme 转发成功后创建最长 15 秒的一次性请求，无障碍服务只识别并点击“进入播放页”；非首页没有该按钮时，使用“设置”旁边的顶部当前歌曲入口。成功、超时、服务销毁或任何新指令都会清除请求。

该路径不用于歌手搜索、文本输入或结果选择，也不保存节点文本。它只弥补公开 Scheme 缺少页面导航动作的问题。

## 不属于本项目的能力

- 唤醒词、录音、AEC、VoicePlus 和云端识别。
- 洛雪音源、版权资源、账号同步和播放内核。
- 夏杰闭源主程序的修改或授权处理。
- 洛雪源码修改、APK 重签或第二个伴奏/搜索应用。
