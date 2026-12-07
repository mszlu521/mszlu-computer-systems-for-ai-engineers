# 信任边界实验源码对照

四种语言的示例和测试文件，供完成正文后核对。学习者依正文在自己的目录中创建所选语言的文件，不需要先下载或解压源码。

## 文件

- `python/`：主体归属、动作白名单、安全日志与 unittest。
- `java/`：Java 21 record 与断言测试。
- `go/`：Go struct、标准库测试和模块文件。
- `node/`：Node.js 对象校验和 `node:test`。

实验只用两张合成工单，不连接模型、数据库或身份系统，也不执行退款。`prepare_refund` 只是待审核建议。测试验证纯函数，不证明 HTTP 解码器、真实登录或日志平台策略。

对照正文代码后，可在本目录执行所选语言测试。Windows PowerShell：

```powershell
py -3 -m unittest discover -s python -p "*_test.py" -v
node --test node/trust-lab.test.mjs
go -C go test -count=1 -v ./...
New-Item -ItemType Directory -Force .build/java | Out-Null
javac -d .build/java java/TrustLab.java java/TrustLabTest.java
java -ea -cp .build/java TrustLabTest
```

macOS / Linux 将 `py -3` 换成 `python3`，将 `New-Item` 换成 `mkdir -p .build/java`；其余命令相同。Java 需 JDK 21；示例只用标准库。
