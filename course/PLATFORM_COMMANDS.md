# 跨平台观察命令

先在课程目录执行。下载 ZIP 的根目录直接包含各 lab，没有外层 `examples/`；从仓库跟做则使用对应的 `examples/` 源码目录。入口操作先按网站入口课；本文件其余网络/系统命令随后续阶段回收，不是本轮全部必做。以下命令用于观察本机状态，不更改系统配置。工具版本与输出格式会不同，记录实际输出，不要求逐字一致。

## 确认环境与工作目录

Windows PowerShell 7：

```powershell
$PSVersionTable.PSVersion
Get-Location
Get-ChildItem
```

macOS zsh / Linux bash：

```sh
printf '%s\n' "$SHELL"
pwd
ls -la
```

## 检查进程与监听端口

Windows PowerShell：

```powershell
Get-Process | Sort-Object CPU -Descending | Select-Object -First 10 Name, Id, CPU
Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Select-Object -First 20 LocalAddress, LocalPort, OwningProcess
```

macOS：

```sh
ps -Ao pid,comm | head -n 11
lsof -nP -iTCP -sTCP:LISTEN | head -n 20
```

Linux：

```sh
ps -eo pid,comm --sort=-%cpu | head -n 11
ss -ltn | head -n 20
```

只观察自己有权限查看的进程。课程不要求结束不认识的系统进程。

## 检查域名解析

Windows PowerShell：

```powershell
Resolve-DnsName example.com -Type A
Resolve-DnsName example.com -Type AAAA
Resolve-DnsName example.invalid -Type A -ErrorAction Continue
Resolve-DnsName example.invalid -Type AAAA -ErrorAction Continue
```

macOS / Linux：

```sh
nslookup example.com
nslookup -type=A example.com
nslookup -type=AAAA example.com
nslookup -type=A example.invalid
nslookup -type=AAAA example.invalid
```

`.invalid` 是 IANA 登记的特殊用途后缀；直接查询通常得到 NXDOMAIN。若本机解析器或网络策略返回 SERVFAIL、拦截提示或超时，记录实际响应，不要改 DNS 配置来制造预期结果。查询成功但没有 A/AAAA 答案是 NODATA，和名称不存在不同。系统没有 `nslookup` 时记录工具缺失即可。

## 观察 DNS、连接和 HTTPS 阶段

Windows PowerShell：

```powershell
curl.exe --verbose --http1.1 --head --connect-timeout 5 --max-time 15 --write-out "http_code=%{http_code} verify=%{ssl_verify_result} dns=%{time_namelookup} connect=%{time_connect} tls=%{time_appconnect} first_byte=%{time_starttransfer} total=%{time_total}`n" https://example.com/
$LASTEXITCODE
```

macOS / Linux：

```sh
curl --verbose --http1.1 --head --connect-timeout 5 --max-time 15 --write-out "http_code=%{http_code} verify=%{ssl_verify_result} dns=%{time_namelookup} connect=%{time_connect} tls=%{time_appconnect} first_byte=%{time_starttransfer} total=%{time_total}\n" https://example.com/
printf 'curl exit=%s\n' "$?"
```

本命令访问公共教学域名，不包含凭据，并强制 HTTP/1.1 以便观察 TCP/TLS 路径。`dns`、`connect`、`tls`、`first_byte` 和 `total` 是从请求开始计算的累计秒数；相邻阶段相减只能估算阶段耗时。使用代理时，本机是否执行目标域名解析取决于代理模式。记录 curl 退出码、HTTP 状态、远端 IP 和计时；HTTP 状态出现前的解析、连接或证书错误属于不同失败层。不要使用 `-k` 或 `--insecure` 跳过 TLS 验证。

`--verbose` 的连接行可用于核对实际 peer；`verify=0` 还必须结合退出码、TLS 握手日志和 HTTP 响应判断，失败请求里的默认值不代表证书已经验证。代理的 CONNECT 状态行也不能冒充最终站点的响应。日志公开前删除代理地址、用户名、认证头和本机网络信息；不把完整环境变量写进作业。计时差值的手算示例见 `network-lab/README.md`。

## 检查工具版本

```text
python --version / python3 --version
java -version
go version
node --version
git --version
```

只检查已选轨道的工具。上述命令的可用名称依操作系统和安装方式而定。

## 平台验证声明

入口实验的实际 Windows 与 Linux/WSL2 运行范围见课程技术记录；本文件的其他命令不因此全部通过验收。macOS 未原生验证且不作为推进门槛。后续关卡仍需在所要求的平台执行并记录 OS/架构、工具版本、命令、退出码和观察结果。命令语法相同或 Git Bash 成功，不代表 macOS/Linux 已验证。
