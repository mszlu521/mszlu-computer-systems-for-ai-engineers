# 本机 HTTP 网络观察实验

下载ZIP根目录直接有network-lab，没有examples外层。先进入本README所在目录，只准备所选语言（Python3.10+、JDK21、Go1.25.7或Node.js24.15.0）。

此实验用所选主语言启动同一份最小本机 HTTP 服务。所有版本只绑定 `127.0.0.1`，`GET /health` 返回 `200 local-ok`，`GET /slow` 等待 500 毫秒后返回 `200 slow-finished`，其他路径返回 HTTP `404`。它用于识别 TCP 连接、HTTP 响应和客户端等待超时的差别，不是生产服务，也不涉及外网、账号或真实业务数据。

## 启动服务

从课程包解压后进入本 README 所在目录，再按所选主语言启动。端口默认使用 `18765`；若已占用，确认一个自己可用的高位端口并作为参数传入。

Windows PowerShell：

```powershell
py -3 python/server.py 18765
node node/server.mjs 18765
go -C go run . 18765
java java/LocalHttpServer.java 18765
```

如果没有 Windows Python 启动器，可将 `py -3` 替换成 `python`。

macOS / Linux：

```sh
python3 python/server.py 18765
node node/server.mjs 18765
go -C go run . 18765
java java/LocalHttpServer.java 18765
```

每次只启动所选语言的一种服务。保持服务终端运行，再打开第二个终端检查：

```powershell
# Windows PowerShell
curl.exe --max-time 3 -i http://127.0.0.1:18765/health
curl.exe --max-time 3 -i http://127.0.0.1:18765/missing
```

```sh
# macOS / Linux
curl --max-time 3 -i http://127.0.0.1:18765/health
curl --max-time 3 -i http://127.0.0.1:18765/missing
```

第一条应出现 HTTP `200` 和正文 `local-ok`；第二条应出现 HTTP `404` 和正文 `not found`。随后观察客户端超时：

```powershell
# Windows PowerShell
curl.exe --max-time 0.1 -i http://127.0.0.1:18765/slow
Start-Sleep -Milliseconds 600
curl.exe --max-time 3 -i http://127.0.0.1:18765/health
```

```sh
# macOS / Linux
curl --max-time 0.1 -i http://127.0.0.1:18765/slow
sleep 0.6
curl --max-time 3 -i http://127.0.0.1:18765/health
```

第一条通常以 curl 退出码 28 结束，客户端没有收到 HTTP 状态行；稍等后，服务日志仍会记录 `slow stage=response-attempt`，第二条健康检查应成功。这里的 handler 没有检查取消信号，所以它会继续执行。四种语言的自动化测试不会只固定睡眠后猜测，而是等待服务端明确发出“慢处理代码已走到响应阶段”的测试信号，再检查服务可继续处理健康请求。客户端超时只说明客户端停止等待，不能推出服务端操作已取消；真实写操作必须设计取消传播、幂等键或结果核对，不能看到超时就盲目重试。不同服务端框架对断连和写响应的日志表现可能不同，以实际记录为准。然后在服务终端按 `Ctrl+C` 再请求 `/health`。此时应没有 HTTP 状态行，curl 应返回非零退出码；具体是“连接被拒绝”还是“连接超时”取决于操作系统和本机网络策略。不要把非零退出码写成 HTTP 状态码。

## 自动化检查

Node.js：

```sh
node --test node/server.test.mjs
```

Go：

```sh
go -C go test ./...
```

Python（Windows将python3换成py -3或python）：

```sh
python3 -m unittest discover -s python -p "*_test.py"
```

Java 自动化检查：

```powershell
# Windows PowerShell
New-Item -ItemType Directory -Force .build/java | Out-Null
javac -encoding UTF-8 -d .build/java java/LocalHttpServer.java java/LocalHttpServerTest.java
java -ea -cp .build/java LocalHttpServerTest
```

```sh
# macOS / Linux
mkdir -p .build/java
javac -encoding UTF-8 -d .build/java java/LocalHttpServer.java java/LocalHttpServerTest.java
java -ea -cp .build/java LocalHttpServerTest
```

Java 测试在临时 loopback 端口验证 200、404、客户端超时和超时后健康检查；不需要第三方依赖。

## 实验边界

这四份程序都没有 TLS、DNS、身份认证或数据库。`/slow` 只模拟一个不响应取消的 500 毫秒工作，不代表 Provider 或框架的真实取消语义。公网 DNS/TLS 按课程正文使用系统工具观察；本实验不能证明公网证书链、代理或生产网络行为。课程只声明命令提供了平台写法，不据此声称四种语言已在所有操作系统上原生验收。


## 先构建Go服务，再观察独立进程

Windows PowerShell：

```powershell
New-Item -ItemType Directory -Force .build | Out-Null
go -C go build -o ../.build/network-lab.exe .
./.build/network-lab.exe 18765
```

macOS/Linux：

```sh
mkdir -p .build
go -C go build -o ../.build/network-lab .
./.build/network-lab 18765
```

-o路径按-C切换后的go目录解释，所以用../.build。二进制只针对当前操作系统，不能把Windows exe拿到Linux运行。Ctrl+C停止后再curl同端口；若仍返回内容，核对自己启动的PID和端口，不停止陌生进程。其他语言按前文的直接启动命令即可。

## 一次完整的失败与恢复

先请求/health得到200，/missing得到404；两次传输退出码都通常为0。再请求/slow，让curl在0.1秒退出28。查看服务终端稍后出现slow stage=response-attempt，再请求/health恢复200。这说明服务端慢路径已继续到响应阶段，不证明客户端收到过慢响应，也不证明真实写操作可以重试。最后停止自己的服务，请求同端口应没有HTTP状态行且退出非零；重启同一服务后再得到200。

PowerShell用$LASTEXITCODE紧接着读取curl.exe退出码；bash/zsh用$?，不要在读取前先执行echo或其他命令。命令失败后的健康复测是恢复证据，不是撤销副作用的证据。

## 累计计时怎样算

下面是教学构造，不是实测日志：dns=0.010、connect=0.050、tls=0.150、first_byte=0.230、total=0.240秒。按相邻累计值相减，名称解析10ms，连接增量40ms，TLS增量100ms，首字节等待80ms，首字节后10ms。五项相加回到240ms。

只有同一次成功且阶段齐全的请求才能这样拆；TLS失败后tls=0不能算出“负的握手耗时”。HEAD、代理CONNECT和连接复用会影响解释，不能把80ms直接写成应用CPU耗时。按PLATFORM_COMMANDS.md保存原累计值、curl版本、证书校验结果、HTTP状态及退出码，再算自己的差值。不清缓存，不关闭代理或TLS验证。
