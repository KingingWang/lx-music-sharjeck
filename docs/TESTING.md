# 测试

## 离线测试

```bash
./gradlew testDebugUnitTest lintDebug
```

单元测试覆盖歌名、歌手、关键词参数及其语义区别、空指令、官方控制值、兼容别名、URL/JSON 转义、一次性页面请求和不支持的功能。它们不需要连接设备。

## 真机前置检查

```bash
export TVBOX_ADB="DEVICE_ADDRESS:5555"
adb connect "$TVBOX_ADB"
adb -s "$TVBOX_ADB" shell getprop ro.build.version.sdk
adb -s "$TVBOX_ADB" shell pm path com.peasun.aispeech
adb -s "$TVBOX_ADB" shell pm path cn.toside.music.mobile
```

先在洛雪中配置可用音源，并确认用遥控器可以正常搜索和播放。

## 不经过麦克风的协议测试

搜索并播放：

```bash
adb -s "$TVBOX_ADB" shell am start-foreground-service \
  -n app.lxmusic.sharjeck/.MusicBridgeService \
  -a com.peasun.aispeech.action.music \
  --es common search --es songName "晴天" --es singerName "周杰伦"
```

冷启动回归需要先停止洛雪，再发送一次上面的搜索命令。停止应用不会清除其数据：

```bash
adb -s "$TVBOX_ADB" shell am force-stop cn.toside.music.mobile
```

预期桥接器先启动洛雪，并在初始化后自动搜索播放，不需要发送第二次命令。再分别测试洛雪已经打开和按 Home 退到桌面的情况，确认热启动不会增加固定等待或重复搜索。

只有歌手、没有歌名：

```bash
adb -s "$TVBOX_ADB" shell am start-foreground-service \
  -n app.lxmusic.sharjeck/.MusicBridgeService \
  -a com.peasun.aispeech.action.music \
  --es common search --es singerName "刀郎"
```

ZL-Music ≥ 1.9.36 时预期发送 `lxmusic://singer/radio?data={"name":"刀郎","openPlayer":true}`，洛雪随机播放该歌手热门歌曲并打开播放页，日志为 `Forwarded music command type SEARCH via singer radio, requestPlaybackPage=false`。

洛雪低于 1.9.36 时预期回退为 `{"name":" ","singer":"刀郎"}`，由洛雪播放该歌手的第一条匹配结果。只有歌名时则把 `singerName` 替换为 `songName`，两种字段不得互换。

暂停：

```bash
adb -s "$TVBOX_ADB" shell am start-foreground-service \
  -n app.lxmusic.sharjeck/.MusicBridgeService \
  -a com.peasun.aispeech.action.music \
  --es common control --es action Pause
```

继续、切歌和收藏只需将上面命令中的 `--es action Pause` 替换为：

| 功能 | 替换参数 |
| --- | --- |
| 继续播放 | `--es action Play` |
| 下一首 | `--es action ToNext` |
| 上一首 | `--es action ToPrevious` |
| 收藏当前歌曲 | `--es action AddToFavorites` |

`AddToFavorites` 会修改洛雪收藏，真机测试前应知晓这一副作用。

检查桥接日志和当前前台应用：

```bash
adb -s "$TVBOX_ADB" logcat -d -s MusicBridgeService:V SharjeckRegistrar:V
adb -s "$TVBOX_ADB" shell dumpsys activity activities
```

## 可选自动进入播放页

在桥接应用中点击“设置自动进入播放页”并启用无障碍服务，然后验证：

1. 洛雪已在首页时发送一次搜歌指令：正常播放，不出现 `Opened LX Music playback page`，页面不被额外切换。
2. 按 Home 返回桌面，确认洛雪进程仍存活，再发送搜歌指令：出现一次页面打开日志，屏幕进入播放与歌词页。
3. 从桌面或其他 App 发起搜歌，且洛雪停留在非首页：通过顶部当前歌曲入口进入播放页，不依赖“进入播放页”按钮。
4. 从播放页返回首页：保持首页，日志没有第二次自动点击。
5. 在系统无障碍设置中关闭桥接服务：基础搜歌仍正常，不再自动进入播放页。

```bash
adb -s "$TVBOX_ADB" logcat -d -s MusicBridgeService:V PlaybackPageService:V
```

测试目标版本的控件描述为“进入播放页”。如果上游控件改名，应更新兼容性说明，不扩展成任意坐标点击或多步搜索自动化。

## 验收

1. 打开桥接应用后，夏杰注册请求没有异常。
2. 协议测试能搜索并播放，随后能暂停、继续和切歌。
3. 再用真实夏杰语音完成歌名、歌手+歌名和仅歌手操作，区分“适配器可用”和“夏杰路由可用”。
4. 重启后检查自动注册；若夏杰或固件限制后台服务，记录具体版本和错误，不承诺绝对保活。

真实点歌建议使用“我想听＋歌手＋歌名”。部分夏杰版本会把“播放＋歌手＋歌名”错误地回退成不含歌名的 `Play`，这不是洛雪 Scheme 搜索失败。

“播放我的收藏/我的歌单”在当前公开接口下不属于已支持功能。若夏杰只发送纯 `Play`，桥接器只能继续当前播放，不能恢复列表意图，也不能保证歌手-only之后的“下一首”仍属于同一歌手。

公开提交测试结果时，删除真实 IP、设备序列号、账号、歌单、语音原文和截图中的私人信息。
