# 并发上限实验

四种语言用各自常见的执行机制处理同一批 24 个合成任务，每个任务等待 10 毫秒来模拟 I/O 等待。程序记录处理中同时活跃的任务数。实验目的是观察并发上限和最小的有界接纳规则，不是测吞吐、证明某语言更快，也不模拟真实 Provider 或数据库。

下载 ZIP 根目录直接有 `concurrency-lab/`，没有 `examples/` 外层。从本 README 所在目录只运行所选主语言的测试和程序。Python 命令若没有 py 启动器，可把 `py -3` 换成 `python`；Java 使用 JDK 21，Go、Node.js 沿用主语言路线锁定版本。

Windows PowerShell：

```powershell
py -3 -m unittest discover -s python -p "*_test.py"
py -3 python/concurrency_lab.py
node --test node/concurrency-lab.test.mjs
node node/concurrency-lab.mjs
go -C go test ./...
go -C go run .
New-Item -ItemType Directory -Force .build/java | Out-Null
javac -d .build/java java/ConcurrencyLab.java java/ConcurrencyLabTest.java
java -ea -cp .build/java ConcurrencyLabTest
java -cp .build/java ConcurrencyLab
```

macOS / Linux：

```sh
python3 -m unittest discover -s python -p '*_test.py'
python3 python/concurrency_lab.py
node --test node/concurrency-lab.test.mjs
node node/concurrency-lab.mjs
go -C go test ./...
go -C go run .
mkdir -p .build/java
javac -d .build/java java/ConcurrencyLab.java java/ConcurrencyLabTest.java
java -ea -cp .build/java ConcurrencyLabTest
java -cp .build/java ConcurrencyLab
```

每个程序输出三行 JSON。第一行包含 `jobs=24`、`max_workers=3`、`completed=24`，并且 `max_active` 不大于 3。第二行还包含 `queue_capacity=4`、`accepted=7`、`rejected=17`、`completed=7`。第三行的 `lost_update.actual` 应为 1，`protected_update.actual` 应为 2。这里把 `max_workers + queue_capacity` 当作固定接纳窗口，窗口外的任务直接拒绝，避免把无限任务堆进执行器。实际峰值可能低于 3，取决于系统调度；不要把峰值等于 3 当成通过条件。

各实现的执行模型不完全相同：Python 使用线程池、Java 使用固定线程池、Go 使用 goroutine 和 worker channel、Node.js 使用事件循环并发等待。第三行用同步屏障让两个任务先读到同一个旧值，再允许它们写回；四种实现都应稳定复现丢失更新。Python、Java、Go 的对照通过锁包住完整读改写；Node.js 的对照把读改写留在同一个同步事件循环回合，中间没有 `await`，因此不会被另一个任务插入。它不是锁，也不能保护跨进程或跨服务状态。第二行结果是教学用的接纳上限，不是完整的阻塞队列实现；它展示“满载时拒绝”这一种背压策略。默认三行实验不包含取消；下面的独立命令补充本地协作式取消，租约/fencing 和真实 Provider 超时仍在原工作流中核对。网络等待使用定时器模拟，不代表真实网络延迟。

## 取消发生在动作之前，还是之后

先执行上述测试和编译命令，再在当前目录只运行所选语言的一行。Windows PowerShell：

```powershell
py -3 python/concurrency_lab.py --cancel
java -cp .build/java ConcurrencyLab --cancel
go -C go run . --cancel
node node/concurrency-lab.mjs --cancel
```

macOS / Linux：

```sh
python3 python/concurrency_lab.py --cancel
java -cp .build/java ConcurrencyLab --cancel
go -C go run . --cancel
node node/concurrency-lab.mjs --cancel
```

两组结果的字段含义如下。字段顺序可能不同，只比较字段值：

| 阶段 | cancel_requested | worker_finished | committed_records |
| --- | --- | --- | ---: |
| before_commit | true | true | 0 |
| after_commit | true | true | 1 |

“commit”在本实验中只是内存副作用计数的教学标记，没有数据库事务、网络发送或文件持久化。两个阶段使用明确的 ready/release 检查点，控制器先等任务就绪，再发取消，最后放行和等待任务退出。Python 检查 Event，Java 阻塞等待响应 interrupt 并恢复中断标记，Go 检查 context.Err，Node.js 检查 AbortSignal.aborted。发出信号、观察信号和等待退出是不同步骤。

不取消的对照已经包含在同一测试文件中：`run_cancellation(False)`、`runCancellation(false)` 两阶段分别写入 1、2 条合成记录。它证明后续动作原本能执行；取消后的 0/1 不是因为程序压根没有工作。Python 测试使用关键字参数 `request_cancel=False`，其余按各语言函数签名调用。这个控制参数只用于实验，CLI `--cancel` 始终运行取消场景。

需要练习修改时，复制源码到新的练习目录。分别移除 Python 的 `if cancel.is_set(): return`、Go 的 `ctx.Err()` 判断、Node.js 的 `signal.aborted` 判断，再跑所选语言的测试，预期取消断言失败而不取消对照仍通过。Java 同时依赖 await 的 InterruptedException 和 isInterrupted 判断，不能只删一个判断就宣称“中断不起作用”；可临时取消控制器发 interrupt 的那一行，测试应发现仍发生后续写入。恢复原实现后再跑通。只结束自己启动的实验进程，不通过清理未知进程解除卡点。

即使取消标志已经设置，在真实系统中也不能据此宣称没有副作用：先前的写入仍在，检查与写入之间也可能有竞态。数据库事务、工作流租约、外部请求幂等与结果未知核对分别保护不同边界。

## 练习答案与出口

1. 默认 24 任务、3 worker：完成 24，峰值为 1–3。7 格固定窗口：接受 7、拒绝 17。增加到 40 任务仍接受 7、拒绝 33；这里是算术推演，不是刚跑了 40 个任务。程序没有动态消费后再次接收任务。
2. 分开保护读和写，两个快照仍都可能是 0，最后写成 1；必须保护完整读改写。Node.js 同步回合内无 await 的更新与跨 await 更新不同，不能将这个结论外推到 worker_threads 或多进程。
3. 取消前未产生动作时结果为 0；取消前已经发生的动作保留为 1。未取消时为 1/2。这里只观察本机内存动作；数据库和 Provider 的恢复分别按原工作流和服务化课程验证。
4. 用“控制器就绪→取消→放行→任务观察→任务退出”的时间线解释结果。把 Future 已标记 cancelled 当作线程已经退出、把 AbortSignal 当作远端撤销、把队列容量当吞吐量的，都需要重做对应判断。

本篇 10 分：并发与并行/运行时 2 分，共享读改写时间线 2 分，worker/等待/接纳与过载策略 2 分，取消对照与已发生动作 2 分，原工作流竞争/租约/恢复证据 2 分。至少 8 分；提交所选语言版本、原输出、临时修改前后测试与事务/任务状态图。没有实际执行的内容明确标为推演或未验证。
