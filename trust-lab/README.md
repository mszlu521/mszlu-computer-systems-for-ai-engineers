# AI 请求的信任边界实验

练习用两张合成工单检查当前主体能访问哪个对象、可提出什么动作、日志字段如何受限。`authenticated_subject` 是测试传入的前置身份事实；实验不实现登录、令牌、数据库或 HTTP 认证，也不调用模型或执行退款。

下载课程源码 ZIP 并在新目录解压，进入下载包中的 `trust-lab/` 后运行所选主语言。仓库路径才带 `examples/trust-lab/`。只选主语言，不需要安装其他轨道。

版本：Python 3.10+、JDK 21、Go 1.25.7、Node.js 24.15.0。实验不需要外部依赖、API key、网络服务或业务数据。

Windows PowerShell：

```powershell
python -m unittest discover -s python -p "*_test.py" -v
node --test node/trust-lab.test.mjs
go -C go test -count=1 -v ./...
New-Item -ItemType Directory -Force .build/java | Out-Null
javac -d .build/java java/TrustLab.java java/TrustLabTest.java
java -ea -cp .build/java TrustLabTest
```

macOS / Linux：

```sh
python3 -m unittest discover -s python -p '*_test.py' -v
node --test node/trust-lab.test.mjs
go -C go test -count=1 -v ./...
mkdir -p .build/java
javac -d .build/java java/TrustLab.java java/TrustLabTest.java
java -ea -cp .build/java TrustLabTest
```

Python/Node 各有 6 个测试，Go 输出具名测试，Java 成功时输出 `TrustLabTest: all checks passed`。授权函数按单独传入的合成主体检查工单 owner；提案动作只能是 `draft_reply` 或 `prepare_refund`；跨用户工单、直接 `refund` 和 `send_message` 均拒绝。Python 与 Node 的 map/object 函数拒绝额外字段；Go/Java 接收已解析的 `Proposal`，没有读取 raw JSON，不验证解码器对未知字段的策略。真实 HTTP/API 边界必须另外测试。`prepare_refund` 是待审核建议，不执行退款；`reason` 是未校验的惰性内容，不会授权或执行动作。日志函数只返回格式和值校验后的请求 ID、阶段、结果和耗时，不负责生成 ID、写日志平台或实施访问/保留策略。

Windows 上 Python 若没有 `python` 命令，可将它替换成 `py -3`。如果相对路径报错，检查当前目录是否含 `python/`、`node/`、`go/`、`java/`。

可选查看固定合成记录：

```text
node node/trust-lab.mjs
go -C go run .
```

Node 输出 JSON，Go 输出相同的四个字段；Python/Java 通过测试验证返回值，没有独立输出入口。

要验证权限测试能抓到错误，可在新解压副本把所有权函数临时改为始终允许。测试应因非本人和未知工单断言而失败。恢复原文件并重跑应通过。Node 还可暂时给 UUID 正则增加多行标志（`/i` 改为 `/im`），同时移除长度检查：末尾换行反例会被错误接受，测试转红；恢复后转绿。仅移除长度检查而保留原正则不会接受换行。代码位置和答案见对应正文。

本机纯函数测试不等于 HTTP 认证、生产审计或真实模型攻击评测。阶段 3/5 要在 Agent/API 与持久工作流里复测相同不变量。始终用课程 ZIP 的新解压副本；不要连接旧业务数据库。
