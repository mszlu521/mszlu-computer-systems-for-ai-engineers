# 并发实验源码对照

课程正文已经给出四种语言的完整实现、测试和运行步骤。这里的文件只用于学完后的代码对照；不需要先下载或打开这个目录来完成教程。

## 文件

- `python/`：Python 线程池、固定接纳上限、丢失更新、协作式取消及测试。
- `java/`：Java 固定线程池、同步屏障、线程中断及测试。
- `go/`：Go worker、channel、互斥锁、context 取消及测试。
- `node/`：Node.js 事件循环、异步等待、AbortSignal 及测试。

四个版本都使用 24 个合成任务、3 个 worker 和 4 个等待名额。它们模拟 10 毫秒等待，不测吞吐或语言性能。运行时输出和课程正文中的预期字段一致。

## 对照后运行测试

进入仓库中的 `content/courses/computer-systems-for-ai-engineers/examples/concurrency-lab/`，只选一条语言轨道。Windows PowerShell 示例：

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
