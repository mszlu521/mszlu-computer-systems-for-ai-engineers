# TCP 长度帧实验

此目录提供 Python、Node.js、Go、Java 四种实现，共用一个只绑定 `127.0.0.1` 的 TCP echo 协议：每条连接按约定交换一帧，前 4 字节是无符号大端长度，后续是 UTF-8 正文，长度为 1 到 1024 字节。从受理连接开始，读取完整帧的总时限为2秒，零星新字节不重新计时。协议和服务仅供本机教学，不提供 TLS、认证、并发限流或生产保护。

TCP 是字节流。发送方的多次写入可能被合并，接收方的一次读取也可能只拿到部分数据。Python 测试用 socketpair，Go 用内存 pipe，Java 和 Node.js 用回环连接检查分段输入；它们覆盖的传输环境不同。客户端逐字节调用发送操作也不保证线上分段。协议规定每连接一帧，当前服务只处理一帧；不要把不同实现对额外字节的行为当作统一拒绝保证。

下载ZIP根目录直接有tcp-lab，没有examples外层。先进入本README所在目录，只选下面一种服务启动；不要把整个命令块一次粘贴。Python3.10+、JDK21、Go1.25.7或Node.js24.15.0按自己轨道准备。

```powershell
# Windows PowerShell
py -3 python/tcp_server.py 18766
node node/tcp-server.mjs 18766
go -C go run . 18766
java java/TcpFrameServer.java 18766
```

```sh
# macOS / Linux
python3 python/tcp_server.py 18766
node node/tcp-server.mjs 18766
go -C go run . 18766
java java/TcpFrameServer.java 18766
```

在另一终端运行所选语言的测试：

```powershell
# Windows PowerShell
# Run only the command for your selected language.
# Python
py -3 -m unittest discover -s python -v
# Node.js
node --test node/tcp-server.test.mjs
# Go
go -C go test ./...
# Java
New-Item -ItemType Directory -Force .build/java | Out-Null
javac -encoding UTF-8 -d .build/java java/TcpFrameServer.java java/TcpFrameServerTest.java
java -cp .build/java TcpFrameServerTest
```

```sh
# macOS / Linux
# Run only the command for your selected language.
# Python
python3 -m unittest discover -s python -v
# Node.js
node --test node/tcp-server.test.mjs
# Go
go -C go test ./...
# Java
mkdir -p .build/java
javac -encoding UTF-8 -d .build/java java/TcpFrameServer.java java/TcpFrameServerTest.java
java -cp .build/java TcpFrameServerTest
```

以下是额外互通实验，需要 Python；没有安装 Python 的其他语言学习者可跳过，直接运行自己语言的测试。保持服务运行，使用同一客户端检查中文和 emoji 的回显。要比较不同实现，可依次启动四种服务并对每一种重复同一组请求：

```powershell
# Windows PowerShell
py -3 python/tcp_client.py 18766 "售后工单 T-001 😀"
```

```sh
# macOS / Linux
python3 python/tcp_client.py 18766 '售后工单 T-001 😀'
```

客户端发送并验证中文与 emoji 回显。若本机没有 Java source-file launcher，请使用上一段 `javac` 命令编译后再启动；实验命令不代表 macOS/Linux 已原生验证。端口冲突时改用自己确认空闲的高位端口，并同步修改客户端端口。

Go 若要练习停止和重启，先构建再运行独立进程。在本目录执行：

```powershell
# Windows PowerShell
New-Item -ItemType Directory -Force .build | Out-Null
go -C go build -o ../.build/tcp-lab.exe .
./.build/tcp-lab.exe 18766
```

```sh
# macOS / Linux
mkdir -p .build
go -C go build -o ../.build/tcp-lab .
./.build/tcp-lab 18766
```

`-o` 相对 `-C` 切换后的 `go/` 目录解释，所以输出位置使用 `../.build/`。停止自己启动的程序后，客户端应无法建立新连接；同端口重启后再检查回显。


## 沿长度字段读源码

Python先recv_exact收齐4字节，再用大端无符号整数解析长度；Go用io.ReadFull；Java用readExact并把int转成无符号long。Node.js沿data事件累计字节，长度足够才解码。中文与emoji先转UTF-8字节，再计算长度；字符数量不能代替线上长度。

总读帧时限和空闲超时不同：总时限只从开始算一次，每个字节都在到达也不能无限续期。Python每次读取都用单调时钟算剩余时间，Java用nanoTime重算SO_TIMEOUT，Node.js用一次性定时器，Go用连接绝对deadline。Go的deadline还覆盖本实验写回；其他版本的写回路径不同，不声称生产写超时完全一致。Python顺序处理连接，Go/Java为连接启动并发执行，Node.js用事件循环；它们没有统一的生产容量或公平性保证。

向正常服务发送零长度、1025长度、无效UTF-8或截断帧，应没有完整回显；之后再发送正常帧，服务仍应可用。保持一条连接每0.4秒送一点而始终不完成，也应在总时限附近关闭，不应每次收字节后重新获得2秒。实际调度会有误差，记录持续时间范围，不拿毫秒精确值当协议保证。自动测试结果和你的运行记录要分开填写；测试代码不能替代自己的命令和观察。

失败的客户端连接不能让整个服务退出。停止服务后新连接失败，重启后正常帧恢复。1024字节是合法上界；1025必须先拒绝，不按声明长度分配任意大内存。这里每个连接只读一帧，不提供幂等、身份、加密或多帧会话。
