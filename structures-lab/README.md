# 有界队列与优先队列实验

四种实现共用一组输入，运行并验证六类行为：栈检查括号嵌套、树按前序遍历、依赖图拓扑排序、排序按分数和 ID 形成稳定结果、有容量上限的 FIFO 队列及优先队列。固定输入下，队列容量为 2 时第三次入队应被拒绝，出队顺序为 `T-01`、`T-02`；优先队列和排序结果的前两项应为 `P-A`、`P-B`；树遍历顺序为 `root, A, A-1, B`；工作流步骤顺序为 `ingest, policy, retrieve, draft, review`。

实验用来验证 API 行为和不变量，不用于测量跨语言性能。括号栈只处理单独传入的括号 token，不处理字符串、注释或完整编程语言语法。树是内存中的父子节点；遍历拒绝重复 ID、重复引用和循环引用，但不提供面向不可信超深树的深度限制。队列满载时拒绝新任务；它没有阻塞、持久化、租约、重试或任务恢复能力。优先队列需要唯一的待处理 ID，且只提供取出队首的操作；分数相同按 ASCII ID 升序，不证明业务公平，也不支持更新一个已入队候选项。

`topK` 使用有界候选堆：堆根始终是当前保留项中最差的一项。新候选优于根时替换根，否则丢弃；扫描结束后对至多 K 个候选按“分数降序、ASCII ID 升序”排序。当 1≤K≤n 时，候选排名上界为 O(n log(K+1) + K log(K+1))，候选堆最多保存 min(K,n) 项。实现还会检查全部输入的 ID 唯一性，所以另存 O(n) 个 ID；整个函数的额外空间仍为 O(n)，而不是 O(K)。相比旧实现，它不再把所有完整候选都保留在堆中，但唯一性集合仍会随输入增长。生产场景若由数据库唯一键保证候选 ID 唯一，可以把该保证放到上游，再设计流式、O(K) 候选缓冲版本；本实验没有验证这种上游契约或生产检索。K=0仍扫描并校验全部输入，花O(n)时间；K>n时只保留实际存在的n项。

在当前实现和输入条件下，可以按操作次数推理：队列入队/出队为摊还 O(1)，堆插入/取出为 O(log n)，完整排序为 O(n log n)，前序遍历和拓扑排序为 O(V + E)。其中 V 是节点数、E 是边数；两种遍历都使用 O(V + E) 空间保存邻接关系和访问状态。拓扑排序返回满足全部依赖约束的一种合法顺序，不是唯一的业务顺序。

从本 README 所在目录选择自己正在学的语言运行。无需安装第三方依赖。

先完成一门语言入门课。本实验只用标准库，不需要数据库或模型密钥。选择自己的主语言即可；不要把下面四组都当成必装项。课程版本基线为 Python 3.10+、JDK 21、Go 1.25.7、Node.js 24.15.0。下载 ZIP 根目录直接有 structures-lab/，没有 examples/ 外层。在 ZIP 根目录执行 cd structures-lab；如果从仓库开始，则进入 examples/structures-lab。

### Python

Windows PowerShell 7：

```powershell
py -3 python/structures_lab.py
py -3 -m unittest discover -s python -p "*_test.py" -v
```

没有 py 启动器时用 python。macOS/Linux：

```sh
python3 python/structures_lab.py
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
javac -encoding UTF-8 -d .build/java java/StructuresLab.java java/StructuresLabTest.java
java -cp .build/java StructuresLab
java -ea -cp .build/java StructuresLabTest
```

### Go

两边都在 structures-lab 目录执行：

```text
go -C go run .
go -C go test -count=1 -v ./...
```

-C 会让 Go 切换工作目录；本实验不传文件路径。无需下载第三方模块。

### Node.js

两边执行相同命令：

```text
node node/structures-lab.mjs
node --test node/structures-lab.test.mjs
```

Python/Node.js/Go 测试应退出0且无失败，Java 应显示 StructuresLabTest: all checks passed。编译器找不到时，先回到所选语言入门课检查 PATH；Java 有 java 却没有 javac 时，检查是否安装完整 JDK。找不到源码时先核对当前目录，不要手动创建空文件绕过错误。源文件不需要改编码，Java显式用UTF-8读取。输出目录和缓存只属于本次解压副本，完成后先保留运行记录；不要清理其他课程数据。

预期输出：

```text
enqueue T-01: true
enqueue T-02: true
enqueue T-03: false
dequeue: T-01
top-2: P-A, P-B
sorted: P-A, P-B, P-C
nested delimiters: true
tree preorder: root, A, A-1, B
workflow order: ingest, policy, retrieve, draft, review
```

测试还检查括号交叉/缺失、树的重复 ID 和循环引用、依赖图的未知节点/重复边/环、排序不改变原输入、队列满载拒绝后没有丢失已有任务、优先级并列规则稳定、重复待处理 ID 被拒绝，以及 Top-K 限制和非法范围。拓扑排序只接受有向无环图（DAG）：步骤形成环时，不存在满足全部前置条件的执行顺序，程序必须拒绝而不能返回部分结果。Top-K 测试还包含并列候选、低分淘汰项，以及淘汰后仍须拒绝的重复或非法 ID；这防止实现只校验留下的 K 项。把队列容量校验删除、倒置比较规则或让溢出入队覆盖队首，至少有一个测试应失败；恢复实现后重新运行全部测试。

## 沿源码读算法

在自己所选语言的主源码中，先找 BoundedQueue，再找 topK/top_k 和 topologicalOrder/topological_order/TopologicalOrder。队列读入队和出队两个方向；Top-K 看“最差项在堆根”的比较规则；拓扑排序看入度减少到0时才入队的条件。不要仅执行main后就跳到下一章。

队列测试还用一万轮“出一项、入一项且一直不空”检查 FIFO。Go 实现会在已消费前缀足够大时移动剩余项，清空尾部引用并重置游标；否则逻辑长度虽然只有2，底层切片仍可能一直增长。Node.js采用类似的分段压缩，Python用deque，Java用ArrayDeque；一次压缩可能复制多项，所以这里只讨论摊还成本。容量约束限制的是待处理项数，不是精确内存字节。

增加redact依赖和一万个合成候选的练习，已经包含完整参考测试。各语言测试函数/用例的名称含Redaction/redaction/redact或large/Large；Python把redact和持续队列放在同一个测试内。期望顺序、循环反例、Top-K边界与评分见下载根目录STRUCTURES_EXERCISES.md。
