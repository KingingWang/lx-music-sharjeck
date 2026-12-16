# LX Music Sharjeck Bridge（洛雪夏杰桥）

一个独立、无账号、无网络权限的 Android 桥接应用：接收夏杰语音的音乐技能指令，再调用 ZL-Music TV / 洛雪音乐公开的 `lxmusic://` Scheme URL。

本项目是第三方适配器，不属于夏杰语音或洛雪音乐官方，也不修改、提取或重新分发它们的 APK。

## 工作原理

```text
夏杰语音
  -> com.peasun.aispeech.action.music
  -> 本应用的 MusicBridgeService
  -> 指令解析与白名单映射
  -> 显式指定 cn.toside.music.mobile 的 lxmusic:// Intent
  -> ZL-Music TV / 兼容的洛雪音乐
```

适配器使用夏杰的音乐技能类别（`0x20`）注册，不使用“当前前台 App 透传”。它不需要 VoicePlus，也不处理唤醒、录音或语音识别。

## 支持范围

| 夏杰指令 | 洛雪调用 |
| --- | --- |
| `common=search`，携带 `songName` / `singerName` | `music/searchPlay?data=...` |
| `common=search`，仅携带 `singerName` | `singer/radio?data=...`：歌手电台，随机播放该歌手热门歌曲（需 ZL-Music ≥ 1.9.36） |
| `common=search`，仅携带 `keyword` | 同上，按关键词搜索并播放第一条结果 |
| `control` + `Play` | `player/play` |
| `control` + `Pause` | `player/pause` |
| `control` + `ToNext` | `player/skipNext` |
| `control` + `AddToFavorites` | `player/collect` |

另外兼容 `ToPrevious`、`Previous`、`Prev`、`play_pause` 等别名。其他动作只有在能够映射到洛雪现有公开接口时才会转发。

只有歌名和只有歌手的指令通过夏杰提供的不同字段区分，不根据文本猜测。

歌手-only（“我想听刀郎的歌”）优先走 ZL-Music 1.9.36 新增的 `lxmusic://singer/radio`：洛雪自己解析歌手、拉取该歌手热门歌曲、洗牌后写入临时播放列表并打开播放页，桥接器不需要无障碍点击。检测到设备上的洛雪版本低于 1.9.36（versionCode 281001）时，自动回退到原有的 `music/searchPlay`（空白 `name` 占位 + 结构化 `singer`，只播放第一条匹配结果）。

排行榜、热门歌曲、按搜索结果序号播放、播放我的收藏、播放我的歌单、重唱、原伴唱、调音、翻页等没有等价公开 Scheme 的功能不会伪造支持。搜索播放与歌手电台都依赖洛雪配置的音源。

## 使用条件

- Android 5.1 或更高版本；应用是纯 Java，无 ABI 限制。
- 夏杰语音大陆版，包名 `com.peasun.aispeech`。
- ZL-Music TV，或其他保留 `cn.toside.music.mobile` 包名和 `lxmusic://` 接口的洛雪版本。
- 首次安装后手动打开一次“洛雪夏杰桥”，确认页面提示已发送注册请求。
- 如需从其他 App 点歌后自动显示播放与歌词页，点击“设置自动进入播放页”，在系统无障碍设置中启用“洛雪夏杰桥”。不需要安装第二个应用，也不修改或替换洛雪。

如果设备上同时注册了多个夏杰音乐技能提供方，具体选择行为由夏杰版本决定。

## 验证状态

- 离线：22 个单元测试、Android Lint 和 Debug APK 构建。
- 歌手电台：已在 Android 9 / API 28、ZL-Music TV 1.9.36 上验证 `singer/radio` 链路；洛雪版本低于 1.9.36 时回退到 `searchPlay`，回退路径由单元测试覆盖版本门槛，真机未做降级验证。
- 真机协议：已在 Android 9 / API 28、夏杰语音 4.6.1.0、ZL-Music TV 1.9.35 上验证结构化搜歌、播放、暂停、上一首、下一首、收藏，以及桥接进程被杀后的重新拉起。
- 冷启动与后台：洛雪未运行时，桥接器先启动洛雪，待初始化完成后只发送一次搜索；洛雪已在运行时立即搜索。两种场景均已验证单次指令即可播放。
- 可选播放页：已验证洛雪内不额外跳转、从外部首页或非首页单次进入播放页、手动返回不重复跳转，以及系统浮层事件不会造成前台误判。
- 真实语音：已在上述版本上验证“我想听＋歌手＋歌名”的识别、夏杰路由和洛雪搜歌链路。
- 已验证夏杰重新注册请求和应用更新后的注册代码路径；物理重启后的完整链路仍需在目标设备上验收。

真机验证只覆盖上述版本和公开协议，不代表所有夏杰或洛雪修改版都兼容。

夏杰语音 4.6.1.0 可能把“播放＋歌手＋歌名”退化为不带歌名的纯 `Play` 控制指令。遇到这种情况请改用“我想听＋歌手＋歌名”；桥接器无法从纯 `Play` 指令中恢复歌名。

“播放＋歌手＋的歌”和“播放我的收藏”也可能退化为纯 `Play`。请分别使用“我想听＋歌手＋的歌”和明确的搜歌句式；桥接器无法从纯 `Play` 恢复歌手或列表意图，不会把继续当前播放冒充为收藏播放。

### 可选：自动进入播放页

ZL-Music TV 1.9.35 的 `searchPlay` 只触发播放，现有公开 Scheme 没有“打开播放页”动作。本应用提供可选的受限无障碍服务，不修改洛雪：

- 收到点歌指令时洛雪已在台前：只播放，不点击“进入播放页”。
- 从桌面或其他 App 点歌：播放后一次性点击洛雪首页的“进入播放页”；其他页面使用顶部当前歌曲入口。
- 点击成功或 15 秒超时后请求立即失效；手动返回首页不会被重新拉回，新指令会取消尚未执行的旧请求。
- 服务用窗口切换事件记录前台包名，并忽略夏杰语音浮层；只在有点歌请求时临时识别洛雪目标控件。不保存或上传屏幕内容，不执行手势或点击其他 App。

该功能依赖洛雪 1.9.35 的“进入播放页”和顶部导航控件结构；升级后如控件变化，可以关闭此选项，基础点歌不受影响。歌手-only使用 `singer/radio` 时洛雪自己打开播放页，桥接器不再请求无障碍点击；回退到 `searchPlay` 时行为与之前一致。

## 构建

准备 JDK 17、Android SDK 35。不需要任何私有 SDK、密钥或音源。

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

测试 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。`assembleRelease` 默认生成未签名 APK，正式发布请使用仓库外的签名配置，切勿提交密钥。

## 安装

以下地址只是占位符：

```bash
export TVBOX_ADB="DEVICE_ADDRESS:5555"
adb connect "$TVBOX_ADB"
adb -s "$TVBOX_ADB" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$TVBOX_ADB" shell monkey -p app.lxmusic.sharjeck -c android.intent.category.LAUNCHER 1
```

打开后点击“重新注册音乐技能”。应用也会在开机和自身更新后尝试重新注册。

自动进入播放页是独立可选功能，在应用内点击“设置自动进入播放页”完成授权；关闭对应无障碍服务即可撤销。

## 文档

- [架构与协议](docs/ARCHITECTURE.md)
- [测试方法](docs/TESTING.md)
- [隐私与公开发布](docs/PRIVACY.md)
- [第三方声明](THIRD_PARTY_NOTICES.md)

## 许可证

项目代码使用 [MIT License](LICENSE)。第三方项目名称和接口归各自作者所有。
