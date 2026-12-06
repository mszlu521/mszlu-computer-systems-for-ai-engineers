# 数据库约束与事务实验

本实验用 SQLite 命令行和合成售后工单演示主外键、唯一约束、事务回滚、索引计划、条件领取和业务状态检查。不连接任何业务数据库。SQLite 便于单机复现，但它的锁、并发、类型和查询计划不能证明 MySQL 或其他生产数据库行为；后续 API 课程必须在目标数据库上重复相应验收。

先完成所选语言编程基础和系统入口实验。这里四条主语言轨道共用 SQL，不需要改学另一门编程语言。下载 ZIP 根目录直接有 `database-lab/`，没有 `examples/` 外层；以下命令都从本 README 所在目录执行。建议 SQLite 3.35 或以上，并保留实际版本；不要把宿主机已有业务数据库当实验文件。

## 准备隔离的实验库

先检查命令行客户端版本：

```powershell
# Windows PowerShell
sqlite3.exe --version
```

```sh
# macOS / Linux
sqlite3 --version
```

Windows 如果没有 `sqlite3.exe`，从 [SQLite 官方下载页](https://www.sqlite.org/download.html) 获取命令行工具包并把 `sqlite3.exe` 放在一个个人工具目录中；macOS 可用系统自带客户端或 `brew install sqlite`；Debian/Ubuntu 可用 `sudo apt install sqlite3`。版本与安装来源写入实验记录。

从本 README 所在目录执行，使用专供练习的新文件名。若 `database-lab.sqlite` 已存在，不覆盖它；改用另一个新名字。这个文件由课程 `.gitignore` 排除在源码提交之外：

```powershell
# Windows PowerShell
sqlite3.exe database-lab.sqlite ".read schema.sql"
```

```sh
# macOS / Linux
sqlite3 database-lab.sqlite '.read schema.sql'
```

`schema.sql` 创建 `tickets`、`tasks`、`audit_events`，并为用户/状态/时间查询创建复合索引。应用每次打开 SQLite 连接都必须启用 `PRAGMA foreign_keys = ON`；因此下面每个 SQL 文件都会设置它。只在建表时设置一次不够，因为外键开关是连接级的。

这里的 `id` 显式写了 `NOT NULL PRIMARY KEY`。SQLite 普通 rowid 表里的文本主键有历史兼容行为，不能只凭 `TEXT PRIMARY KEY` 就推断它拒绝 NULL。我们需要每行有可引用的业务 ID，因此单独声明非空。

脚本开头的 `.bail on/off` 是 SQLite **命令行客户端的点命令**，不能直接发给数据库驱动或 ORM。正常脚本遇到意外错误就停止；02 和 03 故意使用 `.bail off`，让错误后的 `ROLLBACK` 或计数查询继续执行。02 出错后仍在事务内，03 的第一次插入则已自动提交，别把这两种结果混在一起。真实应用要用语言的异常处理和显式回滚实现控制流。

## 执行并观察

每条命令都复用刚建的隔离数据库。PowerShell：

```powershell
sqlite3.exe database-lab.sqlite ".read 01-commit-related-records.sql"
sqlite3.exe database-lab.sqlite ".read 02-rollback-incomplete-request.sql"
sqlite3.exe database-lab.sqlite ".read 03-reject-duplicate-idempotency-key.sql"
sqlite3.exe database-lab.sqlite ".read 04-explain-indexed-query.sql"
sqlite3.exe database-lab.sqlite ".read 05-atomic-task-claim.sql"
sqlite3.exe database-lab.sqlite ".read 06-check-ticket-invariant.sql"
sqlite3.exe database-lab.sqlite ".read 07-idempotency-replay-contract.sql"
```

macOS / Linux：

```sh
sqlite3 database-lab.sqlite '.read 01-commit-related-records.sql'
sqlite3 database-lab.sqlite '.read 02-rollback-incomplete-request.sql'
sqlite3 database-lab.sqlite '.read 03-reject-duplicate-idempotency-key.sql'
sqlite3 database-lab.sqlite '.read 04-explain-indexed-query.sql'
sqlite3 database-lab.sqlite '.read 05-atomic-task-claim.sql'
sqlite3 database-lab.sqlite '.read 06-check-ticket-invariant.sql'
sqlite3 database-lab.sqlite '.read 07-idempotency-replay-contract.sql'
```

复合索引实验使用另一份新数据库，避免和前面的业务表混在一起。数据库文件必须是一个尚不存在的新名字；脚本会创建专用的 `lab_orders` 表，若在同一文件重复执行，建表失败会保护已有实验数据。PowerShell：

```powershell
sqlite3.exe database-index-lab.sqlite ".read 08-index-prefix-and-order.sql"
```

macOS / Linux：

```sh
sqlite3 database-index-lab.sqlite '.read 08-index-prefix-and-order.sql'
```

注意观察：

- 第一份脚本返回工单、任务和审计动作各一行，说明事务提交后相关记录一起可见。
- 第二份脚本会在错误任务上报告外键约束失败。SQLite 默认只撤销失败的那条语句，事务仍打开；后面的 `ROLLBACK` 撤销此前的工单写入，最终计数应为 `0`。
- 第三份脚本第二次插入会报告唯一约束失败；查询结果仍只有一行。本课通过非交互 `.read` 执行时，02/03 通常以非零进程码结束，但 `.bail off` 允许它们继续执行后续语句。记录错误文本、查询计数和实际退出码；不能从“进程失败”推断前面的写入都回滚，也不能从“后续 SELECT 有输出”推断没有错误。
- 第四份脚本的计划应显示 `SEARCH ... USING INDEX idx_tickets_user_status_created`。这只证明 SQLite 为这条查询选了该索引，不是性能基准，也不代表 MySQL 会作相同选择。
- 第五份脚本中 `worker_a_claimed` 应为 `1`，`worker_b_claimed` 应为 `0`，最终任务由 `worker-a` 完成。条件更新把“仍是 queued”放进写入条件，避免两个调用方都依据旧读取结果领取任务；单连接实验不证明两个进程在目标数据库上的锁等待和隔离行为。
- 第六份脚本应看到 `t-001` 为 `OK`、`t-incomplete` 为 `BROKEN`。外键保证引用存在，却不会自动保证“每张工单必须有一个任务和至少一条审计”；这类业务不变量需要事务流程、约束设计或定期检查共同保证。
- 第七份脚本先用 `request-007` 保存第一次请求指纹和最小响应快照；相同指纹重放应得到 `REPLAY_STORED_RESPONSE` 和原来的 `t-idem-001`，再次复用该键但指纹不同应得到 `409_KEY_REUSED_WITH_DIFFERENT_REQUEST`，响应快照仍是原结果。`fingerprint-A/B` 是解释流程的标签，不是计算出的哈希。真实 API 还需定义规范化、响应字段、保留期限和并发下的事务边界。
- 第八份脚本在独立数据库中生成 20,000 行合成订单。加索引前，带筛选和排序的计划应扫描表并临时排序；加上 `(status, created_at DESC)` 后，同一查询应能按状态和时间范围搜索，并按索引顺序返回。只用前导列 `status` 的查询也能使用该索引；只按非前导列 `created_at` 查询通常仍需扫描和排序。检查 `PRAGMA index_list` 可确认索引已建立。SQLite 版本可能改变计划文字或选择，需保留自己的完整输出；计划显示索引不等于性能收益，真实收益要用目标数据库、实际数据分布和读写负载测量。

SQLite shell 的错误文本和查询计划格式会随版本变化。记录实际版本、全部输出和你如何解释结果。复跑时另建一个空的 `.sqlite` 文件，因为插入脚本有意不做幂等清理。

在 PowerShell 中，紧接每条 `sqlite3.exe` 命令读取 `$LASTEXITCODE`；bash/zsh 用 `printf 'exit=%s\n' "$?"`。01、04–08 和初始化应成功，02/03 的约束错误是本课预期失败。07/08 在同一数据库重复运行会停在已存在的表，不删除或重置原行；更换一个新的实验文件后再跟做。建库脚本也拒绝重复建表，不作为旧数据库迁移工具。

## 两个连接同时提交同一个幂等键

前面的 `03` 脚本是在单连接里制造重复键。本练习用两个独立 SQLite 进程复现“先查后插”竞态，并观察数据库锁与唯一约束如何一起工作。使用刚初始化的实验库，并选一个以前没用过的请求键，例如 `race-20261108-01`。先在两个终端都打开同一文件：

Windows PowerShell：

```powershell
sqlite3.exe database-lab.sqlite
```

macOS / Linux：

```sh
sqlite3 database-lab.sqlite
```

在两个 sqlite 提示符中都执行：

```sql
.timeout 30000
PRAGMA foreign_keys = ON;
SELECT COUNT(*) FROM tickets WHERE user_id = 'u-race' AND idempotency_key = 'race-20261108-01';
```

两个窗口都应先看到 `0`。接着在终端 A 执行下面三条，但暂时不要提交：

```sql
BEGIN IMMEDIATE;
INSERT INTO tickets (id, user_id, idempotency_key, status, created_at)
VALUES ('t-race-a', 'u-race', 'race-20261108-01', 'pending', '2026-11-08T10:00:00Z');
SELECT COUNT(*) FROM tickets WHERE user_id = 'u-race' AND idempotency_key = 'race-20261108-01';
```

A 在自己的未提交事务里应看到 `1`。现在切到终端 B，执行：

```sql
BEGIN IMMEDIATE;
```

B 会等待，因为 A 持有写事务。切回 A，执行：

```sql
COMMIT;
```

B 的 `BEGIN IMMEDIATE` 此时才会返回。然后在 B 插入同一用户和请求键，但使用另一个工单 ID：

```sql
INSERT INTO tickets (id, user_id, idempotency_key, status, created_at)
VALUES ('t-race-b', 'u-race', 'race-20261108-01', 'pending', '2026-11-08T10:00:01Z');
```

预期是 `UNIQUE constraint failed: tickets.user_id, tickets.idempotency_key`。SQLite 默认只撤销这条失败语句，B 的事务仍然打开；执行 `ROLLBACK;` 结束它。最后在任一窗口查询：

```sql
SELECT id, user_id, idempotency_key FROM tickets
WHERE user_id = 'u-race' AND idempotency_key = 'race-20261108-01';
```

只应留下 `t-race-a`。两个连接都曾查到 0，说明应用层“先 SELECT 再 INSERT”没有把检查与写入变成一个原子承诺；唯一约束才是最终并发防线。锁等待是 SQLite 本机文件数据库的行为，不可外推为 MySQL 的锁模式或隔离级别。唯一约束也只负责拒绝重复行；API 要返回第一次请求的业务结果，还需要读取并核对既有记录。

若 B 等待超时，先记录错误与实际等待时长，检查 A 是否仍处于事务内；不要反复执行 INSERT。若第二次执行时报 ID 已存在，改用新的请求键和工单 ID，不删除已有行。本练习只用合成数据，不连接已有数据库。

## 用实验回答工程问题

把 `UNIQUE(user_id, idempotency_key)` 移除后，重复请求还能否留下两张工单？为什么“先 SELECT，再 INSERT”不能代替唯一约束？如果一个事务已经提交，随后 Provider 请求超时，数据库能否回滚供应商的处理？请把数据库内状态和外部调用状态分开画在时间线上。再说明为什么外键仍允许 `t-incomplete` 暂时没有任务，以及条件领取在真实多连接环境中还需要哪些测试。

提交：实验库版本和安装来源、每条命令的输出、回滚后计数、重复键错误及计数、查询计划、worker 领取影响行数、状态不变量检查、幂等键同请求重放/不同请求冲突结果、SQLite 与目标 MySQL 的差异清单。没有目标 MySQL 的复测证据时，结论必须写成“SQLite 本机观察”，不能写成“生产数据库已验证”。

复合索引实验另提交四次查询计划、索引列表和 20,000 行数据计数；说明哪几条查询满足索引左前缀，以及为什么执行计划不能单独证明变快。

## 回到工作流项目

阶段 5 使用自己所选语言的工作流课程清洁源码 ZIP，按数据库正文的源码位置核对事务与测试；源码包根目录直接包含项目文件。不要在本目录运行 Maven 或 Node 工作流命令。Python、Java、Go 的原项目包含数据库失败注入测试，按正文列出的断言检查回滚前后记录；Node.js 追加下面的练习。所有操作在新解压副本和临时库中进行，不打开原来的应用数据库。

### Node.js：字段边界与审计故障练习

先确认 Node.js 24.15.0，并在新解压的 `nodejs-agent-workflow-evaluation` 项目根目录运行 `node --test main.test.mjs`。原测试应通过。接着新建 `database-return.test.mjs`，保存下面完整代码。代码的临时目录由系统创建，结束时只删除本测试自己创建的目录。

```javascript
import assert from 'node:assert/strict';
import test from 'node:test';
import { mkdtempSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { WorkflowStore } from './main.mjs';

function isolated(run) {
  const directory = mkdtempSync(join(tmpdir(), 'database-return-'));
  let store;
  try {
    store = new WorkflowStore(join(directory, 'fresh.sqlite3'));
    run(store);
  } finally {
    store?.close();
    rmSync(directory, { recursive: true, force: true });
  }
}

test('field boundaries distinguish two allowed requests', () => isolated((store) => {
  const input = {
    owner: 'learner-a', key: 'field-boundary',
    subject: 'a\nb', body: 'c', now: 1000,
  };
  const first = store.start(input);
  assert.equal(store.start(input).run.id, first.run.id);
  assert.throws(() => store.start({
    ...input, subject: 'a', body: 'b\nc',
  }), { code: 'IDEMPOTENCY_CONFLICT' });
}));

test('audit failure rolls back and the same task can recover', () => isolated((store) => {
  const { run } = store.start({
    owner: 'learner-a', key: 'audit-rollback',
    subject: '课程打不开', body: '合成数据：页面返回 503', now: 1000,
  });
  const task = store.claimNext('worker-a', 1000, 1000);
  assert.ok(task);
  store.db.exec(`CREATE TRIGGER reject_proposal_audit
    BEFORE INSERT ON workflow_events
    WHEN NEW.event_type = 'PROPOSAL_CREATED'
    BEGIN SELECT RAISE(ABORT, 'injected audit failure'); END`);
  assert.throws(() => store.complete(task, 1001), /injected audit failure/);
  const rolledBack = store.get(run.id, 'learner-a');
  assert.equal(rolledBack.run.state, 'RECEIVED');
  assert.equal(rolledBack.run.version, 1);
  assert.equal(rolledBack.proposal, null);
  assert.equal(rolledBack.events.length, 1);
  const held = store.db.prepare(
    'SELECT state,lease_token FROM workflow_tasks WHERE id=?'
  ).get(task.id);
  assert.equal(held.state, 'LEASED');
  assert.equal(held.lease_token, task.lease_token);
  store.db.exec('DROP TRIGGER reject_proposal_audit');
  assert.equal(store.complete(task, 1002).state, 'WAITING_REVIEW');
  const recovered = store.get(run.id, 'learner-a');
  assert.equal(recovered.proposal.version, 2);
  assert.equal(recovered.events.length, 2);
  assert.equal(store.db.prepare(
    'SELECT state FROM workflow_tasks WHERE id=?'
  ).get(task.id).state, 'DONE');
}));
```

以下命令 Windows PowerShell、macOS/Linux 共用：

```text
node --test database-return.test.mjs
```

预期第一项失败：旧实现把两组允许的 subject/body 都编码成 `a\nb\nc`，错误地把第二份请求当作重放。第二项应通过：触发器确实抛错，之前的建议和状态更新回滚，原租约保留；去掉这个测试触发器后，同一任务完成。若第二项失败，先查看断言指向的表与状态，不能因为第一项是预期失败就忽略整个输出。

字段边界的参考修复：仅在这个新解压的练习副本中，把 `main.mjs` 原 `requestDigest` 函数完整替换为：

```javascript
function requestDigest(subject, body) {
  const canonical = JSON.stringify([subject, body]);
  return createHash('sha256').update(canonical).digest('hex');
}
```

`createHash` 已在原文件导入，无需添加依赖。这里的 canonical 是本项目固定顺序的两元素字符串数组，不声称它是跨语言通用的 JSON 规范化协议。JSON 会保留字符串边界和转义；修复的是摘要前的编码，不是替换哈希算法。再次执行两份测试：

```text
node --test main.test.mjs database-return.test.mjs
```

应全部通过。保存先失败、修复后通过的原输出，并说明为何相同请求仍返回原 ID、不同用户可复用键、任务完成的数据库异常不会把任务提前标成 DONE。这次练习只用全新的测试库；旧库摘要升级、并发 MySQL 与外部 Provider 副作用没有在这里解决。

## 参考判断与评分

先写自己的解释，再对照下面的答案。输出列顺序以 SQL 文件为准，客户端可能不默认显示列名。

| 观察 | 本课预期及理由 |
| --- | --- |
| 01 提交 | `t-001 / pending / queued / accepted`；三种记录在一个事务中提交 |
| 02 外键失败 | 错误来自任务引用不存在的工单；显式 ROLLBACK 后 `t-rollback` 为 0 行 |
| 03 重复键 | 第二次 INSERT 失败，第一次自动提交的行仍在；u-300 的 same-request-key 计数为 1 |
| 04 索引 | 查找使用用户、状态、时间复合索引；计划不是耗时测量 |
| 05 条件领取 | worker-a 领取 1 行、worker-b 0 行，原持有者完成 1 行；没有测试租约或第二进程 |
| 06 业务不变量 | t-001 是 1 个任务、1 条审计、OK；t-incomplete 是 0/0/BROKEN，之后回滚掉教学记录 |
| 07 重放 | 两次重用都保留 t-idem-001；同指纹报告重放，不同指纹报告键冲突 |
| 08 数据与计划 | 20,000 行，paid 且时间不小于 19900 的有 21 行；LIMIT 20 和总匹配数不同 |

07 只打印决策标签，没有发送 HTTP 409，也不向 tickets 表插入 t-idem-001。它用固定标签代替请求指纹，不能据此声称完整幂等 API 已实现。真正的 API 要把业务写入、请求指纹与响应保存放到正确的事务边界内；并发冲突后读取旧记录，还要检查同一键对应的请求是否相同。

“去掉唯一键会怎样”的参考判断：如果只保留各自不同的工单 ID，那么两个请求都查到 0 后，可以先后插入不同 ID、相同用户和请求键的两行。必须在另一个新实验文件中验证，不能修改已完成的实验文件。外键保证子记录指向存在的父记录，却不要求父记录一定有子记录，所以 t-incomplete 可以存在于未完成的业务流程中。

“数据库提交后 Provider 超时”的参考时间线：先提交本地事实，再发起外部请求，随后客户端超时。此时回滚新开的数据库事务无法撤销已经提交的事实，也不能撤销供应商收到的请求；应保留待核对状态并查原任务或幂等记录，不能用重新发起请求代替核对。可靠出站、结果不明与恢复在后续工作流课继续实现。

WAL 实验按正文执行，最后比较提交、checkpoint 和关闭连接三个时点。若要理解繁忙的 checkpoint，可另开第二个 SQLite shell：先 `BEGIN;` 再 `SELECT COUNT(*) FROM storage_probe;`，保持这个读事务；第一个连接再提交一行并尝试 `PRAGMA wal_checkpoint(TRUNCATE);`。读者可能使它无法完全截断。第二个连接 `ROLLBACK;` 释放快照后再检查 checkpoint。busy 结果是要记录的状态，不能把它写成成功；不要通过结束未知进程解除锁。所有变更仍只针对这份专门练习库。

本篇 10 分：关系与约束 2 分，失败语句/事务/自动提交 2 分，索引计划与匹配数 2 分，双连接唯一键及重放边界 2 分，WAL/checkpoint 与原项目回收 2 分。至少 8 分，并能复查自己的命令和结果。把约束报错当成整组自动回滚、把 07 标签当作真实 HTTP 接口、把 SQLite 观察当作 MySQL 验收的，重做对应项。05 单连接领取是预览，不代替后续多 worker 作业。
