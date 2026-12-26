# gitflow：每天一个 release 的分支脚本

<img src="/docs/img/gitflow-model.svg" alt="gitflow 脚本的分支模型：只有 main、feature、release 三类分支，每天从 main 切一个 release，收齐当天的特性再合回去" />

**`bin/gitflow` 把"每天从 `main` 切一个 release、收齐当天的特性、合回 `main`"这套流程固化成了八条命令。** 它只有三类分支，没有 `develop`，也没有 `hotfix`，适合小团队按天出一版、线上只维护一个版本的仓库。

> **口径**：以仓库当前的 `bin/gitflow` 为准。文中的输出都采集自在临时仓库里的实际运行（2026-12-26 ～ 27）；示例里的日期固定为 2026-12-26 和 2026-12-27，短哈希是那一次运行的真实值，自己跑一遍会得到不同的哈希。

## 1. 先看经典 Gitflow

"Gitflow" 这个名字来自 Vincent Driessen 2010 年的文章 *A successful Git branching model*，Atlassian 的 [Gitflow Workflow 教程](https://www.atlassian.com/git/tutorials/comparing-workflows/gitflow-workflow)是对它的经典介绍。它用五类分支，每类有自己的职责：

<img src="/docs/img/gitflow-classic.svg" alt="经典 Gitflow 工作流：main 和 develop 两条长期主线；feature 从 develop 切出、合回 develop；release 从 develop 切出、合回 main 和 develop；hotfix 从 main 切出、合回两边" />

| 分支 | 从哪切出 | 合回哪里 | 职责 |
| --- | --- | --- | --- |
| `main` | — | — | 官方发布历史，每次合并打一个版本 tag |
| `develop` | `main` | — | 集成分支，保存项目的完整历史 |
| `feature/*` | `develop` | `develop` | 一个特性一个分支，不直接碰 `main` |
| `release/*` | `develop` | `main` 和 `develop` | 攒够特性或临近发布日时切出，只收 bug 修复、文档这类发布准备工作 |
| `hotfix/*` | `main` | `main` 和 `develop` | 给线上版本打补丁；唯一允许直接从 `main` 切出的分支 |

Atlassian 的评价很直接：Gitflow 是 "a legacy Git workflow"，适合 "projects that have a scheduled release cycle"，但 "can be challenging to use with CI/CD"；他们认为现代持续交付的最佳实践是 trunk-based 开发。Driessen 本人在 2020 年的补记里说的是同一件事：持续交付的软件应该改用 "a much simpler workflow (like GitHub flow)"；而明确按版本发布、需要同时维护多个线上版本的软件，这套模型依然合适。

## 2. `bin/gitflow` 改了什么

脚本保留了"特性分支 + 专门的 release 分支"这个骨架，去掉了 `develop` 和 `hotfix`：

| | 经典 Gitflow | `bin/gitflow` |
| --- | --- | --- |
| 长期分支 | `main` 和 `develop` | 只有 `main` |
| 特性分支从哪切 | `develop` | `main` |
| 特性合到哪 | `develop` | 当天的 `release/*` |
| release 从哪切 | `develop`，攒够特性或临近发布日 | `main`，每天一个，名字带日期 |
| release 合回哪 | `main` 和 `develop` | 只有 `main`，固定 `--no-ff` |
| hotfix | 专门一类分支 | 没有专门命令，做法见第 7 节 |
| 版本 tag | `main` 上每次合并都打 | 不打，需要时手动 `git tag` |
| 工具 | `git-flow` 扩展（`git flow release start …`）或手敲 git | 一个 bash 脚本 |

这些差别带来三个效果：

1. **`main` 的历史是"一天一个节点"。** 每个 release 都以 `--no-ff` 合回 `main`，`git log --first-parent main` 看到的是一串合并提交，每个对应一次发布。
2. **同一天的特性是一个批次。** 它们先汇入当天的 release，再一起进入 `main`。
3. **后切的特性不包含先合入的特性。** 经典 Gitflow 里特性一完成就进 `develop`，下一个从 `develop` 切出的特性自然带着它；这里 `main` 要等 `release:finish` 才更新，所以第 5 节的 `feature/export_20261226` 里没有 login 的代码。需要的话见第 7 节。

从"特性从 `main` 切、最终回到 `main`"这一点看，它更接近 [GitHub flow](https://docs.github.com/en/get-started/using-github/github-flow)：区别是中间多了一个按天批处理的 release 分支，而且合并都在本地完成，不经过 PR。

## 3. 三类分支和命名规则

<img src="/docs/img/gitflow-lifecycle.svg" alt="分支生命周期：feature 和 release 都从最新的 main 切出，feature 合入 release 并删除本地特性分支，release 以 --no-ff 合回 main" />

| 分支 | 谁创建 | 命名 | 活多久 |
| --- | --- | --- | --- |
| `main` | — | `main` | 长期 |
| 特性分支 | `gitflow feature <名>` | `feature/<名>_<日期>` | 合入 release 或 `feature:finish` 后删除本地分支 |
| release 分支 | `gitflow release:daily [后缀]`、`gitflow release <版本>` | `release/release_<日期>[_<后缀>]`、`release/release_<版本>` | 通常一天，`release:finish` 后删除本地分支 |

`<日期>` 是执行命令当天的日期，格式是 `YYYYMMDD`。例如 2026-12-26 执行 `gitflow feature login`，得到 `feature/login_20261226`。

两条 `finish` 命令和 `feature:release` 都只删**本地**分支，远端的同名分支会留在 origin 上。确定不再需要时手工清理：`git push origin --delete <分支>`。

## 4. 命令速查

| 命令 | 作用 | 依次执行的 git 操作 | 结束时在 |
| --- | --- | --- | --- |
| `feature <名>` | 从最新的 `main` 切出特性分支并推送 | `checkout main` → `pull` → `checkout -b feature/<名>_<日期>` → `push -u origin` | 新的特性分支 |
| `release:daily [后缀]` | 从最新的 `main` 切出当天的 release 并推送 | `checkout main` → `pull` → `checkout -b release/release_<日期>[_<后缀>]` → `push -u origin` | 新的 release 分支 |
| `release <版本>` | 同上，分支名是 `release/release_<版本>` | 同上 | 新的 release 分支 |
| `feature:release <release 分支>` | 把当前特性分支合进 release，删除本地特性分支 | 在特性分支上 `pull` → `push`；然后 `checkout <release>` → `pull` → `merge <特性>` → `branch -d <特性>` | release 分支 |
| `feature:finish [特性分支]` | 删除本地特性分支 | 给了分支名就先 `checkout` 过去；分支有上游时 `pull` → `push`；然后 `checkout main` → `pull` → `branch -d <特性>` | `main` |
| `release:finish [release 分支]` | 把 release 合进 `main`，删除本地 release 分支 | `checkout <release>` → `pull` → `push`；然后 `checkout main` → `pull` → `merge --no-ff <release>` → `branch -d <release>` | `main` |
| `pull:main` | 更新本地 `main`，再切回原分支 | `checkout main` → `pull` → `checkout -` | 原分支 |
| `merge:main` | 把最新的 `main` 合进当前分支 | 同 `pull:main`，再 `merge main` | 原分支 |

`release` 不带参数时等于 `release:daily`，带参数时等于 `release:create`；`feature:create` 等于 `feature`。`gitflow help` 打印完整说明。

几个容易踩的点：

- **`feature:release` 要在特性分支上执行。** 参数是完整的 release 分支名（如 `release/release_20261226`），只传日期或版本号会被拒绝。
- **`release:daily` 之后人停在 release 分支上。** 合入特性之前先 `git checkout` 回特性分支。
- **`feature:release` 不推送 release 分支。** 它要到 `release:finish` 开头才会被推送。
- **`release:finish` 不推送 `main`。** 记得自己 `git push origin main`。
- **`feature:release` 会先在特性分支上 `pull` 和 `push`。** 所以特性分支需要有上游；用 `gitflow feature` 创建的分支都有，手工 `git checkout -b` 的没有。

## 5. 完整走一遍：两天，三个特性

<img src="/docs/img/gitflow-walkthrough.svg" alt="两天实战的提交图：第 1 天 login 和 export 两个特性先后合进 release_20261226，再合回 main；第 2 天 search 合进 release_20261227；标注了每一步对应的命令" />

第 1 天做登录和导出，第 2 天做搜索。每个特性只改自己的文件（`login.txt`、`export.txt`、`search.txt`），所以互相不冲突：

```bash
# 第 1 天：登录、导出
gitflow feature login                               # feature/login_20261226
git commit -m "login: add form"; git commit -m "login: validate input"
gitflow release:daily                               # release/release_20261226
git checkout feature/login_20261226                 # release:daily 之后人停在 release 分支上
gitflow feature:release release/release_20261226    # 快进合入

gitflow feature export                              # feature/export_20261226，仍然从 main 切
git commit -m "export: write csv"; git commit -m "export: add tests"
gitflow feature:release release/release_20261226    # 产生一个合并提交

gitflow release:finish                              # 以 --no-ff 合进 main
git push origin main                                # 脚本不推送 main

# 第 2 天：搜索
gitflow feature search                              # feature/search_20261227
git commit -m "search: build index"
gitflow release:daily                               # release/release_20261227
git checkout feature/search_20261227
gitflow feature:release release/release_20261227
gitflow release:finish
```

（`git commit` 那几行省略了改文件的步骤。）

跑完之后 `git log --graph --oneline --decorate --all` 的输出如下，省略了 `HEAD ->` 和与本地分支重名的远端跟踪分支：

```
*   e05db01 (main) Merge branch 'release/release_20261227'
|\
| * 909b9ef (origin/release/release_20261227) search: build index
|/
*   f313cc7 (origin/main) Merge branch 'release/release_20261226'
|\
| *   2737710 (origin/release/release_20261226) Merge branch 'feature/export_20261226' into release/release_20261226
| |\
| | * e2daf9a (origin/feature/export_20261226) export: add tests
| | * f5c0bbf export: write csv
| |/
|/|
| * f88e288 (origin/feature/login_20261226) login: validate input
| * cdfe57c login: add form
|/
* fdc4f81 init
```

读这张图要看四件事：

1. **`main` 上一共三个点。** `git log --first-parent main` 只有 `e05db01`、`f313cc7`、`fdc4f81`：初始提交，加两个各代表一次发布的合并提交。
2. **login 合入时是快进。** release 刚从 `main` 切出，自己还没有提交，所以 release 上的线直接接到 login 的两个提交后面，没有产生合并提交；export 合入时才有 `2737710`。
3. **第 2 天的 search 从 `f313cc7` 切出。** 它的父提交是第 1 天的发布，所以带着第 1 天的全部内容。
4. **`origin/main` 停在 `f313cc7`。** 这份输出取自第 2 天的 `release:finish` 之后、手动 `git push origin main` 之前：脚本不推送 `main`，推送之后两边才一致。

本地此时只剩 `main` 一个分支（`git branch` 只有一行），远端的 `feature/*` 和 `release/*` 都还在。

## 6. 出错时会发生什么

<img src="/docs/img/gitflow-guards.svg" alt="每条命令的执行骨架：校验参数、同步当前分支、切换分支、合并、收尾；任一步失败都以退出码 1 结束并说明原因" />

每条命令都是同一套步骤的子集：校验参数、同步当前分支、切换分支、合并、收尾。**任何一步失败，脚本都以退出码 1 结束，打印一行 `gitflow: <原因>`，后面的步骤不再执行。** 所以可以放心串联，例如 `gitflow release:finish && git push origin main`：收尾失败就不会推送。

| 场景 | 输出的最后一行 |
| --- | --- |
| 不在 git 仓库里 | `gitflow: not inside a git work tree: /tmp` |
| 参数不是 release 分支名 | `gitflow: 1 is not a release branch` |
| 当前分支不是特性分支 | `gitflow: main is not a feature branch` |
| 子命令拼错 | `unknown subcommand: releaes:finish`（随后打印 help） |
| 远端连不上 | `gitflow: cannot pull main` |
| 同一天第二次 `release:daily` | `gitflow: cannot create release release/release_20261226, it may already exist` |
| 工作区有未提交的改动，挡住了 `checkout main` | `gitflow: cannot switch to main` |
| 特性分支没有上游分支 | `gitflow: cannot pull feature/manual_20261226` |

因为每一步都是普通的 git 操作，失败时仓库就停在那一步，已经推送的提交和远端分支不受影响。处理完之后，重跑同一条命令，或者接着做剩下的步骤。

### 合并冲突

`feature:release` 把特性合进 release 时可能冲突。git 报出冲突之后脚本立即退出（下面省略了前面同步分支的输出）：

```
$ gitflow feature:release release/release_20261226
Auto-merging app.txt
CONFLICT (content): Merge conflict in app.txt
Automatic merge failed; fix conflicts and then commit the result.
gitflow: merge of feature/export_20261226 stopped on conflicts in release/release_20261226, fix them and commit by hand
```

此时你停在 release 分支上，合并处于未完成状态，本地特性分支没有被删除。冲突解决之前其它命令也走不通：`release:finish` 会报 `gitflow: cannot switch to release/release_20261226`。处理办法：

```bash
# 编辑冲突文件，然后：
git add app.txt
git commit                                          # 沿用 git 准备好的合并消息，完成这次合并
gitflow release:finish                              # 正常收尾
gitflow feature:finish feature/export_20261226      # 清掉残留的本地特性分支
git push origin main
```

`release:finish` 把 release 合进 `main` 时也可能冲突，此时你停在 `main` 上，报错里有 `stopped on conflicts on main`。同样先解决、提交，剩下的收尾自己做：`git branch -d release/release_20261226` 和 `git push origin main`。

## 7. 几种常见需求

### 紧急修复

没有 hotfix 命令，但 `release:daily` 的后缀参数够用：

```bash
gitflow feature hotfix-pay                     # 从 main（最近一次发布）切出
git commit -m "hotfix: fix pay callback"
gitflow release:daily hotfix                   # release/release_20261227_hotfix，不占用当天的日常 release
git checkout feature/hotfix-pay_20261227
gitflow feature:release release/release_20261227_hotfix
gitflow release:finish
git push origin main
git tag v0.2.1 && git push origin v0.2.1       # 需要版本标签就手动打
```

和经典 Gitflow 的 hotfix 相比少一步"合回 `develop`"：没有 `develop`，修复进了 `main`，之后切出的特性和 release 自然都带着它。

### 同一天的特性要用到彼此的代码

特性都从 `main` 切，后切出的看不到先合入 release 的改动。需要的话在特性分支上把 release 合进来，之后的 `feature:release` 照常执行：

```bash
git merge release/release_20261226
```

### 想走 PR 评审

脚本的合并都在本地完成。团队要求评审的话不要跑 `release:finish`，改成：

```bash
git push origin release/release_20261226       # feature:release 不推送 release 分支
# 在 GitHub 上发起 PR：release/release_20261226 → main，评审、合并
git checkout main && git pull
git branch -d release/release_20261226
```

## 8. 什么时候不该用它

对照 Atlassian 和 Driessen 的说法，下面三种情况它都不合适：

- **线上同时维护多个版本，要给老版本打补丁。** 这需要 `main` 上有版本 tag、补丁能合回后续版本，是经典 Gitflow 的 release 和 hotfix 分支解决的问题。
- **每次合并都自动上线。** 持续部署的团队用 trunk-based 或 GitHub flow 更省事，多一个 release 分支只是多一步。
- **合并前必须有评审。** 见上一节的替代做法，或者干脆不用脚本。

反过来，它适合的是：小团队、按天（或按迭代）出一版、线上只有一个版本在跑。

## 9. 运行要求

- `bash` 3.2 及以上（macOS 自带的就是）、`git`，没有其它依赖。
- 脚本会加载自己所在目录下的 `core/string.sh`，单独拷贝时请把 `bin/core` 一起带上。
- 除 `help` 外，命令都要在 git 仓库的工作区里执行。
- 把 `bin` 加进 `PATH` 后可以直接写 `gitflow …`，否则用 `./bin/gitflow …`。

## 参考

- Vincent Driessen，[*A successful Git branching model*](https://nvie.com/posts/a-successful-git-branching-model/)（2010-01-05 发表，2020-03-05 补记）
- Atlassian，[*Gitflow Workflow*](https://www.atlassian.com/git/tutorials/comparing-workflows/gitflow-workflow)
- GitHub Docs，[*GitHub flow*](https://docs.github.com/en/get-started/using-github/github-flow)
