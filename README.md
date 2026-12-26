# Wolf
<img src="/docs/img/overview.svg" alt="wolf 全景" />

**wolf 是 Java 后端的标准库延伸，也是服务的内核。**
1. **标准库延伸:** `lang` / `collection` / `concurrent` / `io` —— 异常与枚举的约定、数据结构、并发契约、池化的 Buffer
2. **工具层:** `util` —— 对齐 commons / hutool 的薄包装，命名统一、异常统一，可以直接 static import
3. **服务内核:** 生命周期、容器、事件、状态机，以及长驻服务需要的线程模型
4. **框架与 starter:** web、数据访问、消息、HTTP、ID、DDD，8 个 starter 按需取用
5. **直观:** 每个类型一个自包含、可读的实现；接口 + 多实现 + 静态工厂是默认形态
6. **有消费方:** [Clean-RocketMQ](https://github.com/wolforest/clean-rocketmq) 以 wolf-common 为内核底座，300 多个文件在用

> wolf 不打算替代谁。<br />
> 它是一个人把自己服务里反复出现的东西，认真沉淀成的那一层。

JDK 25 · Spring Boot 4.1 · MIT · Maven Central `cn.coderule`

## 项目进度
* [x] wolf-common 六个顶层包定型: lang、collection、concurrent、io、arch、util
* [x] Buffer 接口化: Heap / Direct / Segment / Netty 四种实现，四个池，一套编解码
* [x] util 薄包装对齐 commons / hutool
* [x] 0.1.0 发布到 Maven Central (2026-11)
* [ ] 依赖面治理: 清掉零使用依赖，消费方引入什么就得到什么
* [ ] 结构固化: 包说明、测试与被测类同包同名、依赖方向可执行
* [ ] 下一个版本清掉没有消费方的代码，断开最后两处包间环
* [ ] 1.0: API 稳定，只增不改
* [ ] 按需拆分: 内核、Buffer 独立成模块

<img src="/docs/img/roadmap.svg" alt="路线图" />

## 仓库地图
<img src="/docs/img/modules.svg" alt="仓库地图" />

| 目录 | artifactId | 职责 |
|---|---|---|
| `common/` | `wolf-common` | 标准库延伸、服务内核、工具层，见[下文](#wolf-common) |
| `framework/` | `wolf-framework` | Web 分层框架: api、dal、domain、service、web 五层，含鉴权、查询、任务 |
| `mqclient/` | `wolf-mq-client` | 消息客户端: 统一 RocketMQ 与 Kafka，支持事务消息，附 mock 实现 |
| `httpclient/` | `wolf-http-client` | HTTP 客户端: OkHttp 与 Reactor Netty 两种实现 |
| `wolfid/` | `wolf-id` | ID 生成 |
| `ddd/` | `ddd` | DDD 分层骨架，附电商示例 |
| `dbclient/` | `wolf-db-client` | 依赖聚合 (JDBC)，无源码 |
| `dts/` | `dts` | 依赖聚合，无源码 |
| `starter/` | `wolf-*-starter` | 8 个 starter，依赖聚合，无源码: boot、framework、web、mybatis、cache、mq、grpc、dubbo |
| `boot/` | `wolf-boot-parent` + 9 个 BOM | 所有模块的 parent，统一管版本 |

模块的 groupId 是 `cn.coderule`，starter 是 `cn.coderule.starter`。

## wolf-common
<img src="/docs/img/common-layers.svg" alt="wolf-common 分层" />

```
cn.coderule.common
├── lang        异常 · 枚举 · 常量 · 类型: text · recorder
├── collection  数据结构: bloomfilter · consistenthash · joiner · lb · map
├── concurrent  并发契约: atomic · lock · queue · sync · thread
├── io          io.buffer: Buffer · 四种实现 · 四个池 · codec
├── arch        内核: component · container · event · sm
└── util        静态工具
    ├── collection · concurrent · net · security
    ├── io      binary · codec · compress · file · stream
    └── lang    bean · number · system · text · time
```

两条规则:

* **类型放顶层包，工具放 `util`。** `collection` 里的结构不承诺线程安全，`concurrent` 里的承诺。
* **依赖只向下。** `concurrent → arch → util → lang`，`collection` 和 `io` 落在 `util` 上。保留的例外是 `util.concurrent.ThreadUtil → concurrent`；`lang → util` 只剩 3 个类，在清理清单里。

深入阅读:

* [一致哈希](common/src/main/java/cn/coderule/common/collection/consistenthash/DefaultConsistentHash.md)
* [布隆过滤器](common/src/main/java/cn/coderule/common/collection/bloomfilter/BloomFilter.md)

## Buffer
<img src="/docs/img/io-buffer.svg" alt="io.buffer" />

一个 `Buffer` 接口，四种存储，各配一个池。使用方始终面向接口，实现和池只经 `Buffers` 创建。

```java
// 堆上 Buffer: 创建、写入、翻转、读取
try (Buffer buffer = Buffers.allocate(64)) {
    buffer.putInt(1).putInt(2);
    buffer.flip();
    int first = buffer.getInt();
}

// 池化: 固定大小的 cell，close 即归还
BufferPool pool = Buffers.pool(BufferType.SEGMENT, 16, 1024);
try (Buffer cell = pool.acquire()) {
    cell.put("wolf".getBytes());
}
pool.close();
```

## 快速开始
需要 JDK 25。

Maven Central 上是 **0.1.0** (2026-11 发布)。`main` 是开发中的 0.1.1，包结构相对 0.1.0 有破坏性调整，本文以 `main` 为准。

只用 common:

```xml
<dependency>
    <groupId>cn.coderule</groupId>
    <artifactId>wolf-common</artifactId>
    <version>0.1.0</version>
</dependency>
```

用整套框架，引入一个 starter:

```xml
<dependency>
    <groupId>cn.coderule.starter</groupId>
    <artifactId>wolf-framework-starter</artifactId>
    <version>0.1.0</version>
</dependency>
```

从源码构建:

```bash
mvn -DskipTests install        # 全部模块
mvn -pl common test            # 只跑 common 的测试
```

## 设计取向
* **直观优先:** 每个类型一个自包含、可读的实现，不为 DRY 牺牲可读性。
* **可扩展优先:** 接口、多实现、静态工厂是默认形态。Buffer 有四种实现，使用方始终面向接口。
* **薄包装:** 工具类不重造轮子，只做命名统一、异常统一、可以直接 static import 的一层。
* **结构有规则:** 类型放顶层包，工具放 `util`，依赖只向下。

## 兄弟项目
* [Clean-RocketMQ](https://github.com/wolforest/clean-rocketmq): 自研消息内核，以 wolf-common 为底座。

## License
[MIT](LICENSE)
