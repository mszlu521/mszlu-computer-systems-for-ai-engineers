# 内存访问局部性实验

这个实验在同一进程中创建一段连续的 64 位整数数据，按三种顺序读取，并记录每轮耗时和校验和：连续读取、每隔 8 个元素读取一次再补齐，以及固定步长置换读取。选择你正在学的主语言，只跑对应实现；四份实现是替代版本。

三种顺序都读取同一批元素。实验会检查校验和相同，避免把“少读了数据”误认成“更快”。每个计时样本会重复扫描 32 次，再报告单次扫描的平均纳秒数，降低系统时钟分辨率对短循环的影响。首次运行前，先在本目录运行测试。默认元素缓冲区约 2 MiB，不包含运行时、临时对象或其他进程开销；修改 `--size` 时须为 256 到 4194304 之间的 2 的幂且能被 8 整除，不是“8 的幂”。程序用奇数步长与位掩码遍历该长度的数组。

## Windows PowerShell

```powershell
py -3 -m unittest discover -s python -p "*_test.py"
py -3 python/memory_lab.py --size 262144 --rounds 5
node node\memory-lab.mjs --size 262144 --rounds 5
node --test node\memory-lab.test.mjs
go -C go test -count=1 ./...
go -C go run . --size 262144 --rounds 5
New-Item -ItemType Directory -Force .build\java | Out-Null
javac -d .build\java java\MemoryLab.java java\MemoryLabTest.java
java -ea -cp .build\java MemoryLabTest
java -cp .build\java MemoryLab --size 262144 --rounds 5
```

## macOS zsh / Linux bash

```sh
python3 -m unittest discover -s python -p '*_test.py'
python3 python/memory_lab.py --size 262144 --rounds 5
node node/memory-lab.mjs --size 262144 --rounds 5
node --test node/memory-lab.test.mjs
go -C go test -count=1 ./...
go -C go run . --size 262144 --rounds 5
mkdir -p .build/java
javac -d .build/java java/MemoryLab.java java/MemoryLabTest.java
java -ea -cp .build/java MemoryLabTest
java -cp .build/java MemoryLab --size 262144 --rounds 5
```

输出中的 `median_ns` 是每种模式五个计时样本的中位数，每个样本代表 32 次扫描的平均耗时。先跑完测试，再用同一条命令重复三次；比较每种模式的中位数，不比较不同机器或不同语言的绝对值。运行时预热、垃圾回收、CPU 调度、缓存容量、操作系统和电源策略都会影响结果。

`interleaved` 将数组切成 8 个元素一组，每轮先读每组的同一偏移，再读下一个偏移。若本机缓存行大小是 64 字节，这种访问通常会在读完一条缓存行前跨过其他行；但缓存行大小不是本实验的假设或断言。`permuted` 用固定步长改变访问顺序。不同结果只能提示访问顺序可能影响工作集表现；这个程序没有读取硬件缓存计数器，也没有隔离循环和地址计算开销，不能据此声称命中了某一级缓存或证明哪种模式在生产中更快。

实验只分配最多 32 MiB 的教学数组，不触碰系统配置。若命令因内存不足退出，降低 `--size`，记录实际参数和错误，不要把失败隐藏成成功观察。
