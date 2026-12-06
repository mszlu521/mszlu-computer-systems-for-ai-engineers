# 列表扫描与 ID 索引实验

四种实现使用同一组确定性数据：`T-00000` 到 `T-09999`。实验比较按列表扫描与按 ID 映射查找的操作次数，不用单次毫秒计时推断复杂度。映射查找记录一次映射查询；它不计哈希函数内部步骤，也不表示所有数据分布下都严格常数时间。

从本 README 所在目录选择一种主语言运行。

先完成一门语言入门课。本实验只用标准库，不需要数据库或模型密钥。选择自己的主语言即可；不要把下面四组都当成必装项。课程版本基线为 Python 3.10+、JDK 21、Go 1.25.7、Node.js 24.15.0。下载 ZIP 根目录直接有 lookup-lab/，没有 examples/ 外层。在 ZIP 根目录执行 cd lookup-lab；如果从仓库开始，则进入 examples/lookup-lab。

### Python

Windows PowerShell 7：

```powershell
py -3 python/lookup_lab.py
py -3 -m unittest discover -s python -p "*_test.py" -v
```

没有 py 启动器时用 python。macOS/Linux：

```sh
python3 python/lookup_lab.py
python3 -m unittest discover -s python -p '*_test.py' -v
```

### Java

Windows PowerShell 7 先创建输出目录：

```powershell
New-Item -ItemType Directory -Force .build/java | Out-Null
```

macOS/Linux 用：

```sh
mkdir -p .build/java
```

然后两边执行相同命令：

```text
javac -encoding UTF-8 -d .build/java java/LookupLab.java java/LookupLabTest.java
java -cp .build/java LookupLab
java -ea -cp .build/java LookupLabTest
```

### Go

两边都在 lookup-lab 目录执行：

```text
go -C go run .
go -C go test -count=1 -v ./...
```

-C 会让 Go 切换工作目录；本实验不传文件路径。无需下载第三方模块。

### Node.js

两边执行相同命令：

```text
node node/lookup-lab.mjs
node --test node/lookup-lab.test.mjs
```

Python/Node.js/Go 测试应退出0且无失败，Java 应显示 LookupLabTest: all checks passed。编译器找不到时，先回到所选语言入门课检查 PATH；Java 有 java 却没有 javac 时，检查是否安装完整 JDK。找不到源码时先核对当前目录，不要手动创建空文件绕过错误。源文件不需要改编码，Java显式用UTF-8读取。输出目录和缓存只属于本次解压副本，完成后先保留运行记录；不要清理其他课程数据。

输出中的 list checks 应符合：首项命中为 `1`，末项命中和未命中为 `n`，中间项约为 `n/2`。map lookups 对已存在和不存在的键都记作一次查询。实际耗时会受运行时、机器和缓存影响，不能直接比较不同语言的快慢。

四种实现都拒绝重复 ID；测试会验证这一点。新增/更新/删除的完整参考实现也在各自的主源码中：Python/Node.js/Java 的 TicketStore，Go 的 NewTicketStore 及其方法。它们先构建并验证新快照，成功后再切换列表与索引。修改失败时原状态保留。

先自己写测试，再读参考实现。具体契约、操作表和答案见下载根目录 STRUCTURES_EXERCISES.md。此版本的新增、更新和删除都是 O(n)，因为每次重建索引；查找通常为 O(1)。不要把“用了映射”误写成所有操作都 O(1)。参考实现是单线程内存存储，没有事务、线程安全或重启持久化；后续工作台用数据库约束承担这些职责。
