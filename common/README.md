# wolf-common

Java 标准库的延伸，也是服务的内核。项目总览见[根 README](../README.md)。

## 六个顶层包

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

三条规则:

* **类型放顶层包，工具放 `util`。** `collection` 里的结构不承诺线程安全，`concurrent` 里的承诺。
* **依赖只向下。** `concurrent → arch → util → lang`，`collection` 和 `io` 落在 `util` 上。保留的例外是 `util.concurrent.ThreadUtil → concurrent`；`lang → util` 只剩 3 个类，在清理清单里。
* **类库优先级: JDK > guava > apache commons > hutool。** 薄包装先用 JDK 与 guava，其次 commons，hutool 只做兜底，并在注释里标明 fallback。

## 深入阅读

* [Buffer](src/main/java/cn/coderule/common/io/buffer/package-info.java): 包说明，契约、门面与四个实现的对应关系
* [一致哈希](src/main/java/cn/coderule/common/collection/consistenthash/DefaultConsistentHash.md)
* [布隆过滤器](src/main/java/cn/coderule/common/collection/bloomfilter/BloomFilter.md)

## 坐标

`cn.coderule:wolf-common`
