# 并发实验源码对照

四种语言的并发实验与测试。文件名对应正文中的实现，供代码对照。

## 文件

- `python/`：Python 线程池、固定接纳上限、丢失更新、协作式取消及测试。
- `java/`：Java 固定线程池、同步屏障、线程中断及测试。
- `go/`：Go worker、channel、互斥锁、context 取消及测试。
- `node/`：Node.js 事件循环、异步等待、AbortSignal 及测试。

四个版本都使用 24 个合成任务、3 个 worker 和 4 个等待名额。它们模拟 10 毫秒等待，不测吞吐或语言性能。运行时输出和课程正文中的预期字段一致。

## 对照后运行测试

在本 README 所在的 `concurrency-lab` 目录运行所选语言对应的命令。Windows PowerShell：

```powershell
py -3 -m unittest discover -s python -p "*_test.py" -v
node --test node/concurrency-lab.test.mjs
go -C go test -count=1 ./...
New-Item -ItemType Directory -Force java/.build/java | Out-Null
javac -d java/.build/java java/ConcurrencyLab.java java/ConcurrencyLabTest.java
java -ea -cp java/.build/java ConcurrencyLabTest
```

macOS / Linux：

```sh
python3 -m unittest discover -s python -p '*_test.py' -v
node --test node/concurrency-lab.test.mjs
go -C go test -count=1 ./...
mkdir -p java/.build/java
javac -d java/.build/java java/ConcurrencyLab.java java/ConcurrencyLabTest.java
java -ea -cp java/.build/java ConcurrencyLabTest
```

脚本都只用语言标准库。工作流租约、跨进程共享数据、真实 Provider 取消和生产队列不属于这些本地实验。
