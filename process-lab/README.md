# 进程、内存与文件实验

程序每次启动都会创建新的进程。实验让同一份程序运行两次：内存计数器每次从 0 开始，而明确指定的文件计数会跨进程增加。程序同时报告自己的进程 ID、当前工作目录和规范化后的文件路径。

从本 README 所在目录运行，只选自己主语言的一条命令。请使用一个新文件名；程序会更新该文件，避免把重要文件路径作为参数传入。

## 检查工具链产物

下面按语言分组。只运行所选主语言，均从本 README 所在的 `process-lab/` 目录开始。Windows 使用 PowerShell 7；macOS/Linux 使用 zsh/bash。沿用阶段 0 装好的工具链；失败后停在第一条错误，不继续使用旧编译产物。

Python，Windows PowerShell：

```powershell
py -3 -m py_compile python/process_lab.py
Get-ChildItem python\__pycache__ -Filter "process_lab*.pyc"
```

Python，macOS/Linux：

```sh
python3 -m py_compile python/process_lab.py
ls python/__pycache__/process_lab*.pyc
```

Node.js，两平台共用（路径使用 `/`）：

```text
node --check node/process-lab.mjs
node --version
node -p "process.versions.v8"
```

Go，Windows PowerShell：

```powershell
New-Item -ItemType Directory -Force .build | Out-Null
go -C go build -o ..\.build\process-lab.exe .
if ($LASTEXITCODE -ne 0) { throw 'Go 构建失败' }
.\.build\process-lab.exe .build\state-go-built.txt
```

Go，macOS/Linux：

```sh
mkdir -p .build
go -C go build -o ../.build/process-lab . &&
./.build/process-lab .build/state-go-built.txt
```

Java，Windows PowerShell：

```powershell
New-Item -ItemType Directory -Force .build\java | Out-Null
javac -encoding UTF-8 -d .build\java java\ProcessLab.java
if ($LASTEXITCODE -ne 0) { throw 'Java 编译失败' }
javap -classpath .build\java -c -p ProcessLab
java -cp .build\java ProcessLab .build\state-java-built.txt
```

Java，macOS/Linux：

```sh
mkdir -p .build/java
javac -encoding UTF-8 -d .build/java java/ProcessLab.java &&
javap -classpath .build/java -c -p ProcessLab &&
java -cp .build/java ProcessLab .build/state-java-built.txt
```

将输出和自己选的轨道一起记入 `TRACE_RECORD.md`。CPython 的 `.pyc` 是解释器使用的字节码缓存，不是 CPU 原生机器码；Java 的 `.class` 是 JVM 字节码，可用 `javap -c` 查看；Go 生成的可执行文件面向当前 OS 和架构；Node.js 的 `--check` 只做语法检查，实际执行由运行时负责。Node.js/V8 和 JVM 可能在运行期优化热点代码，但触发时机不是稳定契约，本练习不把 JIT 日志或机器码作为验收条件。

Windows 下若找不到 `py` 启动器，可用 `python` 替换。`.build` 和 `__pycache__` 都是本地生成物，不要把它们提交为课程源码。

## 同一文件运行两次

以下仍从 `process-lab/` 执行。只选对应语言的命令，不把四组都复制执行。使用未存在的新文件名；重复第三次会得到 3，不会每次都自动重置。

Windows PowerShell：

```powershell
py -3 python/process_lab.py state-python.txt
py -3 python/process_lab.py state-python.txt
py -3 -m unittest discover -s python -p "*_test.py"
node node/process-lab.mjs state-node.txt
node node/process-lab.mjs state-node.txt
node --test node/process-lab.test.mjs
go -C go run . ../state-go.txt
go -C go run . ../state-go.txt
go -C go test ./...
New-Item -ItemType Directory -Force .build/java | Out-Null
javac -encoding UTF-8 -d .build/java java/ProcessLab.java java/ProcessLabTest.java
java -cp .build/java ProcessLab state-java.txt
java -cp .build/java ProcessLab state-java.txt
java -ea -cp .build/java ProcessLabTest
```

Windows 没有 Python 启动器时，可将 `py -3` 替换成 `python`。

macOS / Linux：

```sh
python3 python/process_lab.py state-python.txt
python3 python/process_lab.py state-python.txt
python3 -m unittest discover -s python -p '*_test.py'
node node/process-lab.mjs state-node.txt
node node/process-lab.mjs state-node.txt
node --test node/process-lab.test.mjs
go -C go run . ../state-go.txt
go -C go run . ../state-go.txt
go -C go test ./...
mkdir -p .build/java
javac -encoding UTF-8 -d .build/java java/ProcessLab.java java/ProcessLabTest.java
java -cp .build/java ProcessLab state-java.txt
java -cp .build/java ProcessLab state-java.txt
java -ea -cp .build/java ProcessLabTest
```

每轮都会启动新进程，所以 `memory_counter` 应为 `1`；同一个语言连续运行两次后，`persisted_counter` 应从 `1` 变成 `2`。`process_id`、`working_directory` 和路径格式由操作系统决定。相对路径相对于当前工作目录，而不是源文件位置。程序不自动创建父目录；路径目录不存在或内容不是非负整数时，会报错而不会悄悄改写。

注意 `go -C go run` 会先切换到 `process-lab/go` 再运行，所以传 `../state-go.txt` 才把状态留在 `process-lab/`。这时程序报告的工作目录是 `process-lab/go`；编译后从 `process-lab/` 启动 `.build/process-lab`，工作目录则是 `process-lab/`。两种方式都正确，但不能把同一个相对字符串当成同一个文件。Java 的 `Result[...]` 是 record 文本，其他三个实现输出 JSON，读取字段即可，不要求四种输出格式相同。

每个轨道都有测试，验证文件从 1 增到 2 并拒绝损坏状态文件。另有一项测试会启动两个独立的操作系统进程，共用同一个临时文件，分别确认 `memory_counter=1`，文件计数则由 1 增到 2。测试只使用临时目录并在结束时清理；手动两次运行仍是观察 PID、工作目录和相对路径的练习。实验只验证单进程顺序写入，没有提供并发写保护、原子替换、权限隔离或崩溃恢复。生产程序需要数据库事务、文件锁或其他明确的一致性机制。

## 从操作系统观察活进程

这个练习只启动一个等待 60 秒的子进程。先在终端 A 启动它并记下输出的 PID，再在终端 B 查看操作系统报告的进程和资源字段。不要把 PID 换成其他进程，也不要对陌生进程执行停止命令。

Windows PowerShell，终端 A：

```powershell
$shellPath = (Get-Process -Id $PID).Path
$probe = Start-Process -FilePath $shellPath -ArgumentList @('-NoProfile', '-Command', 'Start-Sleep -Seconds 60') -WindowStyle Hidden -PassThru
$probe.Id
```

Windows PowerShell，终端 B：

```powershell
Get-Process -Id 12345 | Select-Object Id, ProcessName, CPU, WorkingSet64, StartTime
```

把 `12345` 换成终端 A 打印的 PID。`WorkingSet64` 单位是字节；`CPU` 是进程累计 CPU 时间，不是当前 CPU 百分比。确认完后，只停止本实验创建的 PID：

```powershell
Stop-Process -Id 12345
if (Get-Process -Id 12345 -ErrorAction SilentlyContinue) { 'still running' } else { 'stopped' }
```

macOS/Linux，终端 A：

```sh
sleep 60 &
probe_pid=$!
printf 'pid=%s\n' "$probe_pid"
```

macOS/Linux，终端 B：

```sh
ps -p 12345 -o pid=,ppid=,state=,etime=,rss=,comm=
```

把 `12345` 换成终端 A 打印的 PID。`rss` 是常驻内存大小，单位和格式依平台而异，不能直接与 Windows 字节数比较。检查后回到终端 A，只向该子进程发送终止信号并回收其退出状态：

```sh
kill -TERM "$probe_pid"
wait "$probe_pid"
```

当前 POSIX shell 通常会以 `128 + 信号编号` 报告被信号终止的子进程状态；例如 Bash 对 SIGTERM 常见为 `143`。记录本机值，不将所有 shell 的数值表示方式视为统一接口。

再观察一次退出码。Windows PowerShell：

```powershell
& $shellPath -NoProfile -Command 'exit 23'
"child_exit=$LASTEXITCODE"
```

macOS/Linux：

```sh
sh -c 'exit 23'
printf 'child_exit=%s\n' "$?"
```

这里的 `23` 是子进程主动返回的教学退出码。它不代表操作系统信号、异常或业务错误；真实程序必须结合命令、错误输出和进程状态判断失败原因。若终端 A 提前关闭，子进程可能一同退出；记录实际观察，不把预期结果填成测试结果。

## 分开保存 stdout、stderr 和退出码

命令行程序可以把正常结果写入 stdout，把诊断写入 stderr，并返回非零退出码。下面用无业务数据的子 shell 演示这三个信号彼此独立。

Windows PowerShell：

```powershell
$lab = Join-Path $env:TEMP ('stdio-lab-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $lab | Out-Null
$stdout = Join-Path $lab 'stdout.txt'
$stderr = Join-Path $lab 'stderr.txt'
$shellPath = (Get-Process -Id $PID).Path
& $shellPath -NoProfile -Command '[Console]::Out.WriteLine("normal-result"); [Console]::Error.WriteLine("failure-detail"); exit 7' 1> $stdout 2> $stderr
$exitCode = $LASTEXITCODE
"exit_code=$exitCode"
"stdout=$((Get-Content -Raw $stdout).Trim())"
"stderr=$((Get-Content -Raw $stderr).Trim())"
```

macOS / Linux（bash 或 zsh）：

```sh
lab_dir="$(mktemp -d)"
sh -c 'printf "%s\n" normal-result; printf "%s\n" failure-detail >&2; exit 7' > "$lab_dir/stdout.txt" 2> "$lab_dir/stderr.txt"
exit_code=$?
printf 'exit_code=%s\n' "$exit_code"
printf 'stdout='; cat "$lab_dir/stdout.txt"
printf 'stderr='; cat "$lab_dir/stderr.txt"
```

预期退出码为 `7`，stdout 文件为 `normal-result`，stderr 文件为 `failure-detail`。实验只创建一个新的临时目录；清理时只删除本次创建并确认过的路径。不要在课程日志中输出真实密钥、完整用户请求或私有文档。

管道主要传递 stdout，stderr 需要另行处理。PowerShell 可在同一实验进程中验证：

```powershell
$lab = Join-Path $env:TEMP ('pipe-lab-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $lab | Out-Null
$stderr = Join-Path $lab 'stderr.txt'
$shellPath = (Get-Process -Id $PID).Path
& $shellPath -NoProfile -Command '[Console]::Out.WriteLine("normal-result"); [Console]::Error.WriteLine("failure-detail")' 2> $stderr | ForEach-Object { "pipeline=$_" }
"stderr=$((Get-Content -Raw $stderr).Trim())"
```

macOS / Linux（bash 或 zsh）：

```sh
lab_dir="$(mktemp -d)"
bash -c 'printf "%s\n" normal-result; printf "%s\n" failure-detail >&2' 2> "$lab_dir/stderr.txt" | sed 's/^/pipeline=/'
printf 'stderr='; cat "$lab_dir/stderr.txt"
```

预期是 `pipeline=normal-result` 与 `stderr=failure-detail`。环境自带 zsh 时也可把子命令 `bash -c` 改为 `zsh -c`。两边都只创建新的临时目录，查看结果后仅清理本次目录。

## 环境配置怎样传给子进程

运行时配置常由环境变量传入。子进程默认会继承父进程的一部分环境，但创建进程的 API 也允许调用方过滤或替换这些值。先用无敏感含义的标记观察传递，不要在终端展示真实 Provider 密钥。

Windows PowerShell：

```powershell
$previous = [Environment]::GetEnvironmentVariable('MSZLU_LEARNING_ENV', 'Process')
try {
    $env:MSZLU_LEARNING_ENV = 'child-process-check'
    $shellPath = (Get-Process -Id $PID).Path
    & $shellPath -NoProfile -Command '[Environment]::GetEnvironmentVariable("MSZLU_LEARNING_ENV", "Process")'
} finally {
    if ($null -eq $previous) {
        Remove-Item Env:MSZLU_LEARNING_ENV -ErrorAction SilentlyContinue
    } else {
        $env:MSZLU_LEARNING_ENV = $previous
    }
}
```

macOS / Linux（bash 或 zsh）：

```sh
MSZLU_LEARNING_ENV=child-process-check sh -c 'printf "%s\n" "$MSZLU_LEARNING_ENV"'
```

子进程应输出 `child-process-check`。PowerShell 用 `finally` 恢复当前 PowerShell 进程原有的值；POSIX 写法只给本次 `sh` 命令设置变量。两种写法都不改用户级或系统级设置。环境变量可能被子进程、诊断工具或进程转储读取，不能当作密钥保险箱；真实凭据应由运行环境按最小权限提供，且不要打印或记录其值。
