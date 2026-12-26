# wolf-common 依赖库的测试能力盘点

> **口径**：`main` @ `da51126c8`，`mvn dependency:tree -pl common` 的实际解析结果。
> 文中每个类名都对照本地仓库 jar 的类清单核验过（2026-12-26）。
> "可用"= 在 wolf-common 的 test classpath 上可以直接 import，不需要加依赖。

## 1. 结论

1. **测试框架只有 JUnit Jupiter**（6.0.3，test scope），聚合包同时带 `api` / `params` / `engine`。
   现有 74 个测试类、819 个 `@Test`，只用了 `@Test`、基础断言、`@TempDir`、`assertThrows`。
   参数化、条件执行、超时、动态测试、Extension、嵌套、标签全部为 0：能力都在 classpath 上，只是没用。
2. **`mockito-core` 与 JMH 是 compile scope**。`common/pom.xml` 没写 `<scope>`，它们会随 wolf-common 传递给所有下游；
   而全仓库源码对 `org.mockito`、`org.openjdk.jmh` 的引用是 0。JMH 上方的注释写着 "keep benchmark code in src/test/java"，与实际 scope 不一致。
3. **`mockito-core` 不含 `MockitoExtension`**（它在 `mockito-junit-jupiter` 里）。现有依赖下接 JUnit 只能用 `MockitoAnnotations.openMocks` 或 `MockitoSession`。
4. **通用库里真正为测试而生的类不多，但有几处很实用**：
   Logback 的 `ch.qos.logback.core.testUtil` 包与 `ListAppender` 系列、Netty 的 `EmbeddedChannel` / `MockTicker` / `SelfSignedCertificate`、
   Hutool 的 `SimpleServer` / `ConcurrencyTester` / `NoLock` / `NoCache`、Fory 的 `MockOutputStream`。
   其余都是"常规 API 顺带可用于测试"。
5. **三个容易误以为有的东西不在**：guava 的 `com.google.common.testing`（在独立的 `guava-testlib`）、
   Spring 的 `SocketUtils` 与 `SettableListenableFuture`（7.0 已移除）、Spring 的 `MockEnvironment`（在 spring-test）。
6. **wolf BOM 里 6 个属性没有生效**：junit、mockito、caffeine、snakeyaml、netty、commons-codec 的实际版本由 spring-boot-dependencies 4.1.3 决定，
   例如 `junit.version` 写的是 6.1.3，实际解析到 6.0.3。
7. **仓库里没有 `junit-platform.properties`，也没有 `logback*.xml`**：测试默认串行、没有全局超时，日志走 Logback 默认配置。
8. **没有接入的工具**：JaCoCo（仅版本记录）、ArchUnit（仅 dependencyManagement）、`guava-testlib`、spring-test。AssertJ 在 BOM 注释里明确不引入。

## 2. 依赖与 scope

### 2.1 直接依赖

引用数 = common 源码中直接 import 该库的文件数（main 182 个文件，test 75 个文件）。

| 依赖 | 版本 | scope | 引用 main / test | 测试相关能力 | 章节 |
| --- | --- | --- | --- | --- | --- |
| `org.junit.jupiter:junit-jupiter` | 6.0.3 | test | 0 / 74 | 测试框架 | 3.1 |
| `ch.qos.logback:logback-classic` | 1.5.38 | test | 见注 | 日志断言、`logback-test.xml` | 3.9 |
| `org.mockito:mockito-core` | 5.23.0 | **compile** | 0 / 0 | Mock 框架 | 3.2 |
| `org.openjdk.jmh:jmh-core`、`jmh-generator-annprocess` | 1.37 | **compile** | 0 / 0 | 基准测试 | 3.12 |
| `com.google.guava:guava` | 33.8.0-jre | compile | 13 / 0 | 同步执行器、Future 桩、内存流源 | 3.5、3.6、3.7 |
| `org.apache.commons:commons-lang3` | 3.20.0 | compile | 14 / 0 | 反射、异常根因、随机值、Diff、StopWatch | 3.3、3.4、3.5、3.6、3.11 |
| `commons-io:commons-io` | 2.22.0 | compile | 5 / 0 | 流替身、目录访问器、反序列化白名单 | 3.7 |
| `commons-codec:commons-codec` | 1.21.0 | compile | 2 / 1 | Hex / Base64 / 摘要 | 3.10 |
| `cn.hutool:hutool-all` | 5.8.48 | compile | 9 / 0 | 内嵌 HTTP server、并发编排、空对象替身、运行时编译 | 3.2、3.4、3.6、3.8 |
| `com.github.ben-manes.caffeine:caffeine` | 3.2.4 | compile | 0 / 0 | 缓存测试钩子 | 3.5 |
| `io.netty:netty-all` | 4.2.20.Final | compile | 5 / 2 | `EmbeddedChannel`、`MockTicker`、自签证书、泄漏检测 | 3.5、3.8 |
| `org.springframework:spring-core`、`spring-beans` | 7.0.11 | compile | 4 / 0 | 资源、反射、属性灌值、cglib / Objenesis | 3.2、3.7、3.11 |
| `org.slf4j:slf4j-api` | 2.0.20 | compile | 见注 | 日志事件模型 | 3.9 |
| `com.alibaba.fastjson2:fastjson2` | 2.0.66 | compile | 5 / 2 | JSONPath、JSON Schema、Feature 开关 | 3.10 |
| `com.fasterxml.jackson.dataformat:jackson-dataformat-xml` | 2.21.8 | compile | 1 / 1 | `JsonNode` 比较、`JsonPointer`、`TokenBuffer`、XML | 3.10 |
| `org.apache.fory:fory-core` | 1.7.8 | compile | 1 / 1 | 序列化往返、`Fory.copy` | 3.10 |
| `org.yaml:snakeyaml` | 2.6 | compile | 1 / 0 | YAML 往返、解析错误定位 | 3.10 |
| `info.picocli:picocli` | 4.7.7 | compile | 0 / 0 | CLI 解析与退出码断言 | 3.13 |
| `com.lmax:disruptor` | 4.0.0 | compile | 0 / 0 | `EventPoller` 单线程消费 | 3.6 |
| `com.conversantmedia:disruptor` | 1.2.21 | compile | 0 / 0 | `Percentile` 估计器 | 3.12 |
| `org.projectlombok:lombok` | 1.18.48 | compile | 64 / 10 | 夹具类、`@Slf4j` | 3.4 |
| `cn.coderule:principle` | 1.0.0 | compile | 0 / 0 | 纯注解，无运行期能力 | 3.14 |
| `com.google.code.findbugs:jsr305` | 3.0.2 | compile | 1 / 0 | 空值与并发注解，静态检查用 | 3.14 |
| `com.neovisionaries:nv-i18n` | 1.29 | compile | 0 / 0 | 国家 / 语言枚举全集 | 3.4 |
| `javax.el:javax.el-api`、`net.java.dev.jna:jna-platform` | 3.0.0、5.19.1 | compile | 0 / 0 | 无 | — |

注：common 源码没有直接 `import org.slf4j`，日志都经 Lombok `@Slf4j` 生成（main 18 个类，test 2 个类），所以 slf4j / logback 不计引用数。

这些直接依赖还带进来一批传递依赖，同样在 test classpath 上：`byte-buddy`、`byte-buddy-agent`（compile）、`objenesis`（runtime），随 mockito；
`commons-math3`、`jopt-simple`（compile），随 JMH；`janino`（compile），随 fory。

写作期间工作区另有一处未提交改动，给 common 新增了三个依赖（commons-text / compress / exec），HEAD `da51126c8` 不含，单独记在 3.15。

### 2.2 实际版本 ≠ BOM 属性

spring-boot-dependencies 4.1.3 在根 `pom.xml` 里 import，是所有模块的祖先；祖先已展开的 `dependencyManagement` 优先于子 BOM 的 import。
凡是 Spring Boot 管辖的 artifact，`wolf-*-dependencies` 里的属性都不生效：

| artifact | wolf BOM 属性 | 实际解析 |
| --- | --- | --- |
| junit-jupiter | `junit.version` 6.1.3 | 6.0.3 |
| mockito-core | `mockito.version` 5.24.0 | 5.23.0 |
| caffeine | `caffeine.version` 3.3.1 | 3.2.4 |
| snakeyaml | `snakeyaml.version` 2.7 | 2.6 |
| netty-all | `netty.version` 4.2.21.Final | 4.2.20.Final |
| commons-codec | `commons-codec.version` 1.23.0 | 1.21.0 |

不受影响的是 Spring Boot 不管的库：hutool 5.8.48、guava 33.8.0-jre、commons-io 2.22.0、fory 1.7.8、jmh 1.37、picocli 4.7.7。
`wolf-test-dependencies` 里 jqwik "在 JUnit 6.1.3 上验证过"的注释，与模块实际拿到的 6.0.3 不是同一个版本。

## 3. 能力地图（按用途查）

选型时沿用根 README 的类库优先级：JDK 与 JUnit 自带 > guava > commons > hutool；日志断言用 test scope 的 Logback。

### 3.1 测试框架：JUnit Jupiter 6.0.3（test）

| 用途 | 可用 | common 现状 |
| --- | --- | --- |
| 生命周期 | `@Test`、`@BeforeEach` / `@AfterEach`、`@BeforeAll` / `@AfterAll`、`@TestInstance`、`@DisplayName`、`@DisplayNameGenerator` | `@Test` 819；前后置各 1 处；没有 `@DisplayName` |
| 参数化（`junit-jupiter-params`） | `@ParameterizedTest` + `@ValueSource`、`@NullSource` / `@EmptySource` / `@NullAndEmptySource`、`@EnumSource`、`@MethodSource`、`@CsvSource` / `@CsvFileSource`、`@FieldSource`；`Arguments`、`ArgumentsAccessor`、`@ConvertWith`、`@AggregateWith` | 0 |
| 条件执行 | `@EnabledOnOs` / `@DisabledOnOs`、`@EnabledOnJre` / `@EnabledForJreRange`、`@EnabledIf` / `@DisabledIf`、`@EnabledIfSystemProperty`、`@EnabledIfEnvironmentVariable`、`@EnabledInNativeImage`、`Assumptions` | `Assumptions` 2 处，其余 0 |
| 超时 | `@Timeout`、`Timeout.ThreadMode`、`assertTimeout` / `assertTimeoutPreemptively` | 0 |
| 动态测试 | `@TestFactory`、`DynamicTest`、`DynamicContainer`、`Named` | 0 |
| 重复 | `@RepeatedTest`、`RepetitionInfo` | 0 |
| 临时目录 | `@TempDir`（字段或参数注入）、`CleanupMode`、`TempDirFactory` | 参数注入 32 处 |
| 排序、分组、标签 | `@Nested`、`@Tag` / `@Tags`、`@Order`、`@TestMethodOrder` / `MethodOrderer`、`@TestClassOrder` / `ClassOrderer` | 0 |
| 并发 | `@Execution` + `ExecutionMode`、`@ResourceLock` / `@Resources`、`@Isolated` | 0，且默认串行 |
| 扩展点 | `Extension` 系：`BeforeAllCallback`、`BeforeEachCallback`、`BeforeTestExecutionCallback`、`AfterTestExecutionCallback`、`AfterEachCallback`、`AfterAllCallback`、`ParameterResolver`、`TestInstancePostProcessor`、`TestInstanceFactory`、`TestExecutionExceptionHandler`、`InvocationInterceptor`、`ExecutionCondition`、`TestWatcher`、`PreInterruptCallback`、`@RegisterExtension`、`@ExtendWith` | 0 |
| JUnit 6 才有 | `@AutoClose`、`@ClassTemplate`、`@ParameterizedClass`、`assertThrowsExactly` | 0 |

写 Extension 时可用的平台公共包（`junit-platform-commons`）：
`org.junit.platform.commons.support.{ReflectionSupport, AnnotationSupport, ClassSupport, ModifierSupport, ResourceSupport}`，
以及 `org.junit.platform.commons.util.{ClassLoaderUtils, ModuleUtils, PackageUtils, StringUtils, ToStringBuilder, ClassNamePatternFilterUtils, CloseablePath}`。

可以通过 `src/test/resources/junit-platform.properties` 调整的行为（当前没有这个文件，全部走默认）：
`junit.jupiter.execution.parallel.enabled`、`junit.jupiter.execution.parallel.mode.default`、`junit.jupiter.execution.timeout.default`、
`junit.jupiter.execution.timeout.mode`、`junit.jupiter.execution.timeout.threaddump.enabled`、`junit.jupiter.conditions.deactivate`、
`junit.jupiter.displayname.generator.default`、`junit.jupiter.extensions.autodetection.enabled`、
`junit.jupiter.tempdir.cleanup.mode.default`、`junit.jupiter.tempdir.scope`、`junit.jupiter.testinstance.lifecycle.default`、
`junit.jupiter.testmethod.order.default`。

### 3.2 Mock、桩与替身

| 层次 | 可用 | 说明 |
| --- | --- | --- |
| Mock 框架 | `org.mockito.Mockito`：`mock`、`spy`、`when`、`verify`、`doReturn` / `doThrow` / `doAnswer`、`ArgumentCaptor`、`inOrder`、`timeout` / `after`、`verifyNoMoreInteractions` | 5.23.0，compile scope |
| 静态 / 构造 / 单例 | `Mockito.mockStatic`、`mockConstruction`、`mockSingleton`，对应 `MockedStatic` / `MockedConstruction` / `MockedSingleton`（try-with-resources 作用域内生效） | 同上 |
| BDD 风格 | `org.mockito.BDDMockito`：`given` / `willReturn` / `then().should()` | 同上 |
| 匹配器 | `org.mockito.ArgumentMatchers`、`AdditionalMatchers`；预置答案 `Answers`、`AdditionalAnswers` | 同上 |
| 注解驱动 | `@Mock`、`@Spy`、`@Captor`、`@InjectMocks` + `MockitoAnnotations.openMocks`；会话 `Mockito.mockitoSession()` + `Strictness.{LENIENT, WARN, STRICT_STUBS}` | 没有 `MockitoExtension`，需自写 Extension 或手工 close |
| 内省 | `MockingDetails`（调用记录、桩配置）、`InvocationListener`、`StubbingLookupListener`、`MockitoFramework` | 排查"桩没生效" |
| 字节码层 | `net.bytebuddy.ByteBuddy`、`DynamicType.Builder`、`MethodDelegation`、`StubMethod`、`FixedValue`、`ElementMatchers`、`TypePool`、`ClassLoadingStrategy`；`net.bytebuddy.agent.ByteBuddyAgent` | 随 mockito 传递进来 |
| 绕过构造器 | `org.objenesis.ObjenesisStd`、`ObjenesisSerializer`；Spring 自带的 `org.springframework.objenesis.SpringObjenesis` | 造"不该存在"的实例 |
| 无 Mockito 的子类桩 | `org.springframework.cglib.proxy.Enhancer` + `MethodInterceptor`；`org.springframework.cglib.core.DebuggingClassWriter`（导出生成的类） | spring-core 内置 |
| 空对象替身 | `cn.hutool.core.thread.lock.NoLock`（`NoLock.INSTANCE`）、`NoReadWriteLock`；`cn.hutool.cache.impl.NoCache` | 不加锁、不缓存，用于隔离被测逻辑 |
| Map 代理 | `cn.hutool.core.map.MapProxy` | 把 Map 包成接口实现 |

### 3.3 断言辅助

| 需求 | 可用 | 说明 |
| --- | --- | --- |
| 断言本体 | `org.junit.jupiter.api.Assertions`：`assertEquals`、`assertArrayEquals`、`assertEqualsWithDelta`、`assertIterableEquals`、`assertLinesMatch`、`assertInstanceOf`、`assertThrows`、`assertThrowsExactly`、`assertDoesNotThrow`、`assertAll`、`assertTimeout`、`fail` | 已用的见第 4 节；`assertAll`、`assertIterableEquals`、delta 比较都没用 |
| 逐字段差异 | `org.apache.commons.lang3.builder.{DiffBuilder, ReflectionDiffBuilder, DiffResult}` | 失败信息里列出每个不同的字段 |
| 容差比较 | `org.apache.commons.math3.util.Precision` | double 比较的兜底 |
| JSON 语义比较 | `com.fasterxml.jackson.databind.JsonNode`（`equals`，带 `Comparator` 的重载放宽数值类型）；`com.alibaba.fastjson2.{JSONObject, JSONArray}`（`Map` / `List` 语义的 `equals`） | 比内容，不比字符串 |
| JSON 取值与校验 | fastjson2 `JSONPath.eval` / `extract` / `contains` / `paths`；`com.alibaba.fastjson2.schema.JSONSchema.of` + `ValidateResult` | 按路径断言、按结构断言 |
| 字节与十六进制 | `org.apache.commons.codec.binary.{Hex, Base64, Base32, Base16}`；`org.apache.commons.codec.digest.DigestUtils`；`io.netty.buffer.ByteBufUtil`；`org.apache.commons.io.HexDump` | 大块内容用摘要比较 |
| 异常链 | `org.apache.commons.lang3.exception.ExceptionUtils`（`getRootCause`、`getThrowables`、`indexOfType`）；`org.springframework.core.NestedExceptionUtils`；`cn.hutool.core.exceptions.ExceptionUtil`（`isCausedBy`） | 断言根因 |
| 日志占位符 | `org.slf4j.helpers.MessageFormatter.arrayFormat` | 核对参数展开结果 |
| 美化输出 | fastjson2 `JSONWriter.Feature.PrettyFormat`；Jackson `JsonNode.toPrettyString`；`cn.hutool.json.JSONStrFormatter` | 打印期望与实际 |

### 3.4 测试数据构造

| 需求 | 可用 | 说明 |
| --- | --- | --- |
| 随机值 | `org.apache.commons.lang3.{RandomStringUtils, RandomUtils}`；`cn.hutool.core.util.RandomUtil`（字符串、数字、字节、布尔）、`IdUtil` | 造任意样本 |
| 可复现的随机 | `org.apache.commons.math3.random.{JDKRandomGenerator, MersenneTwister, Well19937a, RandomDataGenerator, EmpiricalDistribution}`；`org.apache.commons.math3.distribution.{NormalDistribution, UniformRealDistribution, PoissonDistribution, EnumeratedDistribution}` | 固定种子，按分布抽样 |
| 业务样例 | hutool `cn.hutool.core.util.{IdcardUtil, PhoneUtil, CreditCodeUtil}`、`cn.hutool.core.lang.Validator`；`cn.hutool.jwt.{JWTUtil, JWT, JWTValidator, JWTPayload}` | 证件号、手机号、JWT |
| 枚举全集 | `com.neovisionaries.i18n.{CountryCode, CurrencyCode, LanguageCode, LocaleCode, ScriptCode}` | 配 `@EnumSource` 做穷举 |
| 集合与对象字面量 | `cn.hutool.core.lang.Dict`（`Dict.create().set(...)`）、`cn.hutool.core.map.MapBuilder`；`org.apache.commons.lang3.tuple.{Pair, Triple}`；fastjson2 `JSONObject.fluentPut`；Jackson `JsonNodeFactory`、`ObjectNode`、`ArrayNode` | |
| 深拷贝 | `org.apache.fory.Fory.copy`、`ForyCopyable`；`org.apache.commons.lang3.SerializationUtils.{clone, roundtrip}`；`cn.hutool.core.util.ObjectUtil.clone`；`org.springframework.util.SerializationUtils` | 每个用例一份独立夹具 |
| 属性灌值 | `org.springframework.beans.PropertyAccessorFactory`（`forBeanPropertyAccess` / `forDirectFieldAccess`）、`BeanWrapperImpl`、`DirectFieldAccessor`、`MutablePropertyValues`；`org.springframework.beans.BeanUtils` | 按名字批量赋值；`forDirectFieldAccess` 直写私有字段 |
| 类型转换 | `org.springframework.core.convert.support.DefaultConversionService`；`cn.hutool.core.convert.Convert` | |
| 日期样本 | `org.apache.commons.lang3.time.{DateUtils, DurationUtils, FastDateFormat}`；`cn.hutool.core.date.{DateUtil, LocalDateTimeUtil, DateRange}` | |
| 夹具类 | Lombok `@Data`、`@Builder`、`@Getter`、`@Value`、`@AllArgsConstructor`；`lombok.experimental.UtilityClass`（测试工具类）；`val` / `var`；`@SneakyThrows`；`@Cleanup` | 已用于 10 个测试文件 |
| 运行时生成类型 | `cn.hutool.core.compiler.JavaSourceCompiler`；Janino 3.1.12 的 `org.codehaus.janino.{SimpleCompiler, ClassBodyEvaluator, ExpressionEvaluator, ScriptEvaluator}`（随 fory 传递进来）；Byte Buddy；`org.springframework.asm.{ClassReader, ClassWriter, ClassVisitor}` | 动态造实现类 |
| CSV / XML / 二进制样本 | `cn.hutool.core.text.csv.{CsvUtil, CsvReader, CsvWriter, CsvData}`；`com.alibaba.fastjson2.support.csv`；`cn.hutool.json.XML`；`com.alibaba.fastjson2.JSONB` | |
| 查找实现类 | `cn.hutool.core.lang.ClassScanner`（`scanPackageBySuper` / `scanPackageByAnnotation`） | 对某接口的全部实现逐个测 |

### 3.5 时间与时钟控制

| 对象 | 可用 | 说明 |
| --- | --- | --- |
| Netty Pipeline | `io.netty.channel.embedded.EmbeddedChannel`：`freezeTime()` 冻结时间，`advanceTimeBy(long, TimeUnit)` 推进，`runScheduledPendingTasks()` 执行到期任务 | 让 `IdleStateHandler`、`ReadTimeoutHandler` 这类超时 handler 可以确定性测试 |
| Netty 时钟 | `io.netty.util.concurrent.{MockTicker, DefaultMockTicker}`（`advance` / `advanceMillis`） | 注入到需要 `Ticker` 的组件 |
| Caffeine 注入点 | `Caffeine.ticker(Ticker)` 注入假时钟；`Caffeine.executor(...)` 指定维护线程；`cache.cleanUp()` 强制触发维护 | 过期与淘汰不再依赖真实等待 |
| Caffeine 状态查看 | `cache.policy()`：`Policy.VarExpiration`（`getExpiresAfter` / `setExpiresAfter` / `oldest` / `youngest`）、`Policy.Eviction`（`getMaximum` / `setMaximum` / `coldest` / `hottest` / `weightedSize`）；`cache.stats()` → `CacheStats`（命中率、淘汰数、加载成败） | 断言"这条还有多久过期""当前最冷的是谁" |
| Caffeine 调度 | `Scheduler.disabledScheduler()` / `systemScheduler()` / `guardedScheduler` | 关掉或替换后台调度 |
| Guava | `com.google.common.base.Ticker`；`com.google.common.util.concurrent.FakeTimeLimiter`（不强制超时） | 可编程推进的 `FakeTicker` 在 guava-testlib 里，当前不可用，见第 5 节 |
| 计时 | `org.apache.commons.lang3.time.StopWatch`；`org.springframework.util.StopWatch`（分段计时 + `prettyPrint`）；`cn.hutool.core.date.{TimeInterval, StopWatch}`；`com.google.common.base.Stopwatch` | 输出耗时，不做断言 |

Caffeine 的类都在 `com.github.benmanes.caffeine.cache` 包，`CacheStats` 在其下的 `stats` 子包。

### 3.6 并发与同步

| 需求 | 可用 | 说明 |
| --- | --- | --- |
| 同步 / 串行执行器 | `com.google.common.util.concurrent.MoreExecutors`：`newDirectExecutorService()`、`directExecutor()`、`newSequentialExecutor(Executor)` | 把异步代码变成同步或串行，去掉 sleep 与等待 |
| Future 桩 | `com.google.common.util.concurrent.{SettableFuture, Futures, AbstractFuture}`：`SettableFuture.create()` 手动完成；`Futures.immediateFuture` / `immediateFailedFuture` / `immediateCancelledFuture` | 控制返回时机与失败 |
| 线程工厂 | Guava `ThreadFactoryBuilder`；`org.apache.commons.lang3.concurrent.BasicThreadFactory`；`io.netty.util.concurrent.DefaultThreadFactory`；`cn.hutool.core.thread.{NamedThreadFactory, ThreadFactoryBuilder}` | 命名、daemon |
| 多任务编排 | `cn.hutool.core.thread.SyncFinisher`（`addWorker` 后 `start()` 等待全部结束，可设同时起跑）、`ConcurrencyTester`（`test(runnable).getInterval()`） | 压测式冒烟 |
| 线程池构造 | `cn.hutool.core.thread.{ExecutorBuilder, RejectPolicy, BlockPolicy}` | `useSynchronousQueue()`、`setHandler(RejectPolicy.BLOCK)` |
| 信号量 / 熔断 | `org.apache.commons.lang3.concurrent.{TimedSemaphore, Memoizer, ThresholdCircuitBreaker, EventCountCircuitBreaker}` | |
| Netty 异步 | `io.netty.util.concurrent.{ImmediateEventExecutor, DefaultPromise, PromiseNotifier, PromiseCombiner, UnorderedThreadPoolEventExecutor}`；`io.netty.channel.local.{LocalChannel, LocalServerChannel, LocalEventLoopGroup}` | 进程内 Channel，不占网络 |
| LMAX Disruptor | `com.lmax.disruptor.RingBuffer.newPoller(...)` + `com.lmax.disruptor.EventPoller.poll(handler)`：单线程拉取消费；`com.lmax.disruptor.dsl.Disruptor`（`handleEventsWith` / `handleExceptionsWith` / `shutdown(timeout)`）；`com.lmax.disruptor.util.DaemonThreadFactory` | 不起线程也能测 handler |
| Block | `com.conversantmedia.util.concurrent.{DisruptorBlockingQueue, MPMCBlockingQueue, PushPullBlockingQueue, MultithreadConcurrentQueue, ConcurrentStack, SequenceLock, OptimisticLock, SpinPolicy}` | 队列替身与锁策略 |
| 带 IO 异常的函数式接口 | `org.apache.commons.io.function.{IOSupplier, IORunnable, IOFunction, IOConsumer, IOBiFunction, Uncheck}` | lambda 里不必包 try/catch |
| 线程间管道 | `org.apache.commons.io.input.QueueInputStream` + `org.apache.commons.io.output.QueueOutputStream` | 替代 `PipedInputStream` |

### 3.7 临时文件、流替身与类路径资源

| 需求 | 可用 | 说明 |
| --- | --- | --- |
| 临时目录 | `@TempDir`（字段级随类，参数级随方法）；JDK `Files.createTempDirectory` | 已用参数注入 32 处 |
| 空流 / 关闭流 / 坏流 | `org.apache.commons.io.input.{NullInputStream, NullReader, ClosedInputStream, ClosedReader, BrokenInputStream, BrokenReader}`；`org.apache.commons.io.output.{NullOutputStream, NullWriter, NullPrintStream, ClosedOutputStream, ClosedWriter, BrokenOutputStream, BrokenWriter}` | 走关闭、异常分支 |
| 内存内容当流 | `org.apache.commons.io.input.{CharSequenceInputStream, CharSequenceReader}`；`org.apache.commons.io.output.{ByteArrayOutputStream, StringBuilderWriter}`；`cn.hutool.core.io.resource.{StringResource, CharSequenceResource, BytesResource}`；`org.springframework.core.io.{ByteArrayResource, InputStreamResource}`；Guava `ByteSource` / `CharSource` | |
| 循环 / 无限流 | `org.apache.commons.io.input.{CircularInputStream, InfiniteCircularInputStream}`、`org.apache.commons.io.input.buffer.{CircularBufferInputStream, CircularByteBuffer, PeekableInputStream}` | 压边界 |
| 观察与计数 | `org.apache.commons.io.input.{CountingInputStream, ObservableInputStream, MessageDigestCalculatingInputStream, ChecksumInputStream}`、`org.apache.commons.io.output.CountingOutputStream`；`org.apache.fory.io.MockOutputStream`（`totalBytes()`） | 断言读了多少、算了什么 |
| 分流 | `org.apache.commons.io.{input.TeeInputStream, input.TeeReader, output.TeeOutputStream, output.TeeWriter}` | 一份数据喂两处 |
| 限额与溢出 | `org.apache.commons.io.input.{BoundedInputStream, BoundedReader}`、`org.apache.commons.io.output.{DeferredFileOutputStream, ThresholdingOutputStream}`；Guava `FileBackedOutputStream` | 先内存后落盘 |
| 防关闭 | `org.apache.commons.io.{input.CloseShieldInputStream, output.CloseShieldOutputStream, channels.CloseShieldChannel}` | |
| 行尾与编码 | `org.apache.commons.io.input.{WindowsLineEndingInputStream, UnixLineEndingInputStream, BOMInputStream, XmlStreamReader}`、`org.apache.commons.io.{ByteOrderMark, IOCase, FileSystem, StandardLineSeparator, EndianUtils, ByteOrderParser}` | 跨平台样本 |
| 目录内容断言 | `org.apache.commons.io.file.{AccumulatorPathVisitor, CountingPathVisitor, CleaningPathVisitor, DeletingPathVisitor, PathUtils}`；`org.apache.commons.io.comparator.{NameFileComparator, SizeFileComparator, LastModifiedFileComparator}` | 收集整棵树再比较，输出顺序稳定 |
| 类路径资源 | `org.springframework.core.io.{ClassPathResource, ResourceLoader}`（`getContentAsString`）；`org.springframework.core.io.support.{EncodedResource, PathMatchingResourcePatternResolver}`；`cn.hutool.core.io.resource.{ResourceUtil, ClassPathResource, MultiResource}`；`org.apache.commons.codec.Resources`；Guava `Resources` | common 现有 4 个测试资源文件 |
| 文件变更 | `org.apache.commons.io.monitor.{FileAlterationMonitor, FileAlterationObserver, FileAlterationListenerAdaptor}`、`org.apache.commons.io.input.Tailer`；`cn.hutool.core.io.watch.{WatchMonitor, WatchUtil}`、`cn.hutool.core.io.file.Tailer` | |
| 反序列化白名单 | `org.apache.commons.io.serialization.{ValidatingObjectInputStream, RegexpClassNameMatcher, WildcardClassNameMatcher}` | 测拒绝反序列化 |

### 3.8 网络与 Channel

| 需求 | 可用 | 说明 |
| --- | --- | --- |
| Channel 测试 | `EmbeddedChannel(ChannelHandler...)`：`writeInbound` / `readInbound`、`writeOutbound` / `readOutbound`、`inboundMessages()` / `outboundMessages()`、`finish()`、`finishAndReleaseAll()`、`releaseInbound()` / `releaseOutbound()`、`checkException()`、`advanceTimeBy` / `freezeTime` | 编解码 handler 的标准测法，不开 socket |
| 本地 Channel | `io.netty.channel.local.{LocalChannel, LocalServerChannel, LocalEventLoopGroup, LocalAddress}` | 真实 EventLoop，但不过网卡 |
| TLS 样本 | `io.netty.handler.ssl.util.{SelfSignedCertificate, InsecureTrustManagerFactory, FingerprintTrustManagerFactory, SimpleTrustManagerFactory, SimpleKeyManagerFactory, ThreadLocalInsecureRandom}`；`io.netty.handler.ssl.SslContextBuilder` | 运行时生成自签证书 |
| 泄漏检测 | `io.netty.util.ResourceLeakDetector.setLevel(...)`，级别 `DISABLED` / `SIMPLE` / `ADVANCED` / `PARANOID`；系统属性 `io.netty.leakDetection.level`、`io.netty.leakDetection.samplingInterval`、`io.netty.leakDetection.trackClose`；`ResourceLeakDetectorFactory`（自定义泄漏工厂）；`ReferenceCountUtil` | 断言 `ByteBuf` 已释放 |
| Pipeline 调试 | `io.netty.handler.logging.{LoggingHandler, LogLevel, ByteBufFormat}` | 打印每个事件 |
| 缓冲区 | `io.netty.buffer.{Unpooled, ByteBufAllocator, AdaptiveByteBufAllocator, PooledByteBufAllocator, UnpooledByteBufAllocator, CompositeByteBuf, ByteBufUtil, SwappedByteBuf}` | 换分配器复现问题 |
| 编解码积木 | `io.netty.handler.codec.{ByteToMessageDecoder, MessageToByteEncoder, MessageToMessageCodec, LengthFieldBasedFrameDecoder, LengthFieldPrepender, DelimiterBasedFrameDecoder, LineBasedFrameDecoder, FixedLengthFrameDecoder, ReplayingDecoder, bytes.ByteArrayDecoder, bytes.ByteArrayEncoder, string.StringDecoder, string.StringEncoder, string.LineEncoder, base64.Base64Decoder, base64.Base64Encoder, json.JsonObjectDecoder, serialization.ObjectDecoder, serialization.ObjectEncoder, serialization.CompactObjectInputStream, serialization.CompactObjectOutputStream}` | 被测 codec 的对照物 |
| HTTP | `io.netty.handler.codec.http.{HttpServerCodec, HttpClientCodec, HttpObjectAggregator, QueryStringDecoder, HttpUtil, DefaultFullHttpRequest, DefaultFullHttpResponse}` | |
| 内嵌 HTTP server | `cn.hutool.http.server.{SimpleServer, HttpServerRequest, HttpServerResponse}`（`createContext` / `addHandler` / `addAction` / `setRoot`；`sendOk` / `send404` / `sendError`）、`cn.hutool.http.server.filter.{HttpFilter, SimpleFilter, ExceptionFilter}` | 测 HTTP 客户端时当对端 |
| 进程内 TCP | `cn.hutool.socket.nio.{NioServer, NioClient}`、`cn.hutool.socket.aio.{AioServer, AioClient}` | 测自定义协议 |
| 空闲端口 | `cn.hutool.core.net.NetUtil.isUsableLocalPort(int)`；或 JDK `new ServerSocket(0)` | Spring 的 `SocketUtils` 已不存在 |
| 地址解析 | `io.netty.resolver.{NoopAddressResolverGroup, DefaultAddressResolverGroup, HostsFileEntriesResolver}` | HTTP 客户端测试里绕开 DNS |

### 3.9 日志断言（Logback 1.5.38，test scope）

| 需求 | 可用 | 说明 |
| --- | --- | --- |
| 捕获日志事件 | `ch.qos.logback.core.read.ListAppender`（公开字段 `list`）；`ch.qos.logback.classic.helpers.WithLayoutListAppender`（格式化后的字符串）；`ch.qos.logback.core.testUtil.{DelayingListAppender, StringListAppender}` | 挂到 `Logger.addAppender` 后断言 |
| 事件字段 | `ch.qos.logback.classic.spi.ILoggingEvent`：`getLevel`、`getMessage`、`getFormattedMessage`、`getArgumentArray`、`getThrowableProxy`、`getMDCPropertyMap`、`getMarkerList`、`getThreadName` | |
| 自带测试工具 | `ch.qos.logback.core.testUtil`（整个包都是 public）：`FileTestUtil`、`FileToBufferUtil`、`DummyEncoder`、`NPEAppender`、`TrivialStatusListener`、`TeeOutputStream`、`XTeeOutputStream`、`RunnableWithCounterAndDone`、`AbstractMultiThreadedHarness`、`RandomUtil`、`EnvUtilForTests`、`MockInitialContext` | Logback 自己的测试套件在用，随主 jar 发布 |
| 桩与空实现 | `ch.qos.logback.classic.boolex.StubEventEvaluator`、`ch.qos.logback.core.helpers.{NOPAppender, CyclicBuffer}`、`ch.qos.logback.core.read.CyclicBufferAppender` | |
| 配置自检 | `ch.qos.logback.core.status.{StatusUtil, StatusListenerAsList, OnConsoleStatusListener, OnErrorConsoleStatusListener}` | `containsMatch`、`containsException` |
| 拦截 | `ch.qos.logback.classic.turbo.{TurboFilter, MarkerFilter, MDCFilter, DuplicateMessageFilter, DynamicThresholdFilter}`；`ch.qos.logback.classic.jul.LevelChangePropagator` | |
| 配置文件 | 查找顺序：`logback.configurationFile` 系统属性 → `logback-test.xml` → `logback.xml` | `logback-test.xml` 放 `src/test/resources` 只对测试生效；当前仓库没有 |
| SLF4J 事件模型 | `org.slf4j.event.{LoggingEvent, Level, KeyValuePair, EventRecordingLogger, SubstituteLoggingEvent}` | `EventRecordingLogger` 的构造器绑定 `SubstituteLogger`，面向初始化阶段，不建议当日志断言手段 |

### 3.10 序列化与格式往返

| 库 | 可用 | 说明 |
| --- | --- | --- |
| Fory 1.7.8 | `org.apache.fory.config.ForyBuilder`：`requireClassRegistration`、`withRefCopy`、`withScopedMetaShare`、`withCodegen`、`withCompatibleMode`、`withXlang`；`Fory` / `ThreadSafeFory` 的 `register` / `serialize` / `deserialize` / `copy`；`org.apache.fory.exception.{InsecureException, ClassUnregisteredException, InvalidDataException}`；`org.apache.fory.resolver.{AllowListChecker, DisallowedList, TypeChecker}` | 断言"未注册类型被拒绝"用这些异常 |
| Fory 缓冲 | `org.apache.fory.memory.{MemoryBuffer, MemoryUtils}`；`org.apache.fory.io.{MockOutputStream, MockWritableChannel, MemoryBufferObjectInput, MemoryBufferObjectOutput}` | 二进制样本与 JDK 对象流桥接 |
| Jackson 2.21 | `com.fasterxml.jackson.databind.{ObjectMapper, JsonNode}`、`com.fasterxml.jackson.databind.json.JsonMapper`、`com.fasterxml.jackson.databind.node.{ObjectNode, ArrayNode, JsonNodeFactory}`、`com.fasterxml.jackson.databind.util.TokenBuffer`；`DeserializationFeature`、`SerializationFeature`、`MapperFeature`；`com.fasterxml.jackson.core.{JsonPointer, StreamReadConstraints, StreamWriteConstraints, JsonLocation, JsonProcessingException}`、`com.fasterxml.jackson.core.async.NonBlockingInputFeeder` | `FAIL_ON_UNKNOWN_PROPERTIES` 做严格样本校验；`getLocation()` 断言出错位置 |
| Jackson XML | `com.fasterxml.jackson.dataformat.xml.{XmlMapper, JacksonXmlModule, XmlFactory}`；`com.fasterxml.jackson.dataformat.xml.annotation.{JacksonXmlProperty, JacksonXmlRootElement, JacksonXmlText}` | 已用于 XML 工具测试 |
| fastjson2 2.0.66 | `JSON.parse` / `parseObject` / `parseArray`；`JSONReader.Feature`（如 `ErrorOnUnknownProperties`、`SupportAutoType`、`FieldBased`）、`JSONWriter.Feature`（如 `PrettyFormat`、`WriteMapNullValue`、`BrowserCompatible`）；`JSONPath`；`JSONSchema`；`com.alibaba.fastjson2.filter.{PropertyFilter, NameFilter, ValueFilter, SimplePropertyPreFilter}`；`com.alibaba.fastjson2.util.ParameterizedTypeImpl` | 开关多，适合测编解码的各种模式 |
| SnakeYAML 2.6 | `Yaml`：`load` / `loadAll` / `loadAs` / `dump` / `compose` / `parse`；`LoaderOptions`：`setAllowDuplicateKeys`、`setMaxAliasesForCollections`、`setNestingDepthLimit`、`setCodePointLimit`、`setTagInspector`；`org.yaml.snakeyaml.constructor.{SafeConstructor, Constructor, DuplicateKeyException}`；`org.yaml.snakeyaml.error.{Mark, MarkedYAMLException}`；`org.yaml.snakeyaml.nodes.*`、`org.yaml.snakeyaml.tokens.*`、`org.yaml.snakeyaml.events.*` | 解析失败时用 `Mark` 断言行列 |
| YAML → Map / Properties | `org.springframework.beans.factory.config.{YamlMapFactoryBean, YamlPropertiesFactoryBean}` | |
| commons-codec 1.21 | `org.apache.commons.codec.binary.{Hex, Base64, Base32, Base16, BinaryCodec}`；`org.apache.commons.codec.digest.{DigestUtils, HmacUtils, HmacAlgorithms, MurmurHash3, PureJavaCrc32, XXHash32}`；`org.apache.commons.codec.net.{URLCodec, QuotedPrintableCodec, PercentCodec}`；`org.apache.commons.codec.cli.Digest` | `cli.Digest` 是命令行入口，可用来生成期望值 |
| hutool | `cn.hutool.json.{JSONUtil, JSONObject, JSONArray, XML}`；`cn.hutool.core.util.{XmlUtil, ReUtil, EscapeUtil, ZipUtil}` | |
| JDK 序列化辅助 | `org.apache.commons.lang3.SerializationUtils`；`org.apache.commons.io.serialization.ValidatingObjectInputStream`；Netty 的 `io.netty.handler.codec.serialization.{ObjectDecoderInputStream, ObjectEncoderOutputStream}` | |

### 3.11 反射与私有成员

| 需求 | 可用 | 说明 |
| --- | --- | --- |
| 读写字段 | `org.apache.commons.lang3.reflect.FieldUtils`（`readField` / `readDeclaredField` / `writeField` / `getField` / `getAllFieldsList`）；`cn.hutool.core.util.ReflectUtil`（`getFieldValue` / `setFieldValue`）；`org.springframework.util.ReflectionUtils`（`findField` / `getField` / `setField`） | |
| 调用方法 / 构造器 | `org.apache.commons.lang3.reflect.{MethodUtils, ConstructorUtils}`；`ReflectUtil.invoke`；`org.springframework.util.{MethodInvoker, ReflectionUtils}`（`findMethod` / `invokeMethod` / `makeAccessible`） | |
| 类型工具 | `org.apache.commons.lang3.reflect.{TypeUtils, TypeLiteral, Typed}`；`cn.hutool.core.util.TypeUtil`；`org.springframework.core.{MethodParameter, MethodIntrospector}` | |
| 注解查询 | `org.springframework.core.annotation.{AnnotationUtils, AnnotatedElementUtils, MergedAnnotations}`；`org.apache.commons.lang3.AnnotationUtils` | |
| 嵌套路径取值 | `cn.hutool.core.bean.{BeanPath, BeanUtil, DynaBean}`；`BeanWrapperImpl` | `BeanPath.create("a.list[0].b")` |
| 扫描 | `cn.hutool.core.lang.ClassScanner`；`org.springframework.core.io.support.PathMatchingResourcePatternResolver`；Guava `com.google.common.reflect.ClassPath` | |
| 不调用构造器 | `org.objenesis.ObjenesisStd`、`org.springframework.objenesis.SpringObjenesis` | |

### 3.12 性能基准与统计

| 需求 | 可用 | 说明 |
| --- | --- | --- |
| 基准注解 | `org.openjdk.jmh.annotations.{Benchmark, BenchmarkMode, Mode, State, Scope, Setup, TearDown, Level, Param, Warmup, Measurement, Fork, Threads, Group, OutputTimeUnit, OperationsPerInvocation, AuxCounters, CompilerControl}` | compile scope；`jmh-generator-annprocess` 是注解处理器，编译时自动生成 harness |
| 基准设施 | `org.openjdk.jmh.infra.{Blackhole, Control, BenchmarkParams}`；`org.openjdk.jmh.runner.{Runner, RunnerException}`、`org.openjdk.jmh.runner.options.OptionsBuilder`；入口 `org.openjdk.jmh.Main` | |
| 结果格式 | `org.openjdk.jmh.results.RunResult`；`org.openjdk.jmh.results.format.{ResultFormatType, JSONResultFormat, TextResultFormat, XSVResultFormat, LaTeXResultFormat}` | |
| Profiler | `org.openjdk.jmh.profile.{JavaFlightRecorderProfiler, GCProfiler, StackProfiler, ClassloaderProfiler, CompilerProfiler, AsyncProfiler, LinuxPerfProfiler, PausesProfiler}` | 跨平台可用的是 JFR / GC / Stack 几个 |
| 统计 | `org.apache.commons.math3.stat.descriptive.{DescriptiveStatistics, SummaryStatistics}`、`org.apache.commons.math3.stat.descriptive.rank.{Percentile, Median}`；`org.apache.commons.math3.stat.inference.{TTest, MannWhitneyUTest}`；`org.apache.commons.math3.util.Precision` | 随 JMH 传递进来，compile scope |
| 分位数估计 | `com.conversantmedia.util.estimation.Percentile`（`add` / `getQuantiles` / `getEstimates` / `print`） | Block 自带；BOM 里规划的 HdrHistogram 尚未接入 |

现状：全仓库没有任何 `@Benchmark`。

### 3.13 CLI（picocli 4.7.7）

common 自身没有引用 picocli，但它在 compile classpath 上。

| 需求 | 可用 |
| --- | --- |
| 捕获输出 | `CommandLine.setOut(PrintWriter)` / `setErr(PrintWriter)` |
| 只解析不执行 | `CommandLine.parseArgs(String...)` → `ParseResult`：`matchedOptionValue`、`matchedPositionalValue`、`subcommand()`、`originalArgs()`、`errors()` |
| 执行并取退出码 | `CommandLine.execute(String...)` → `int`；`getExecutionResult()` |
| 捕获异常 | `setExecutionExceptionHandler(IExecutionExceptionHandler)`、`setParameterExceptionHandler(IParameterExceptionHandler)`、`setExitCodeExceptionMapper`；异常类型 `ParameterException`、`UnmatchedArgumentException`、`MissingTypeConverterException` |
| 默认值注入 | `setDefaultValueProvider`、`PropertiesDefaultProvider` |
| 用法文本 | `getUsageMessage(Help.Ansi.OFF)`、`usage(PrintWriter, Help.Ansi)` |
| 其他 | `Help.ColorScheme`、`Tracer`（解析追踪）、`IModelTransformer`、`IExecutionStrategy` |

4.7.7 没有 `IEnvironmentVariableProvider` 和 `INamedValueProvider`，测"环境变量优先级"只能设置真实环境变量。

### 3.14 架构约束与注解元数据

| 依赖 | 内容 | 与测试的关系 |
| --- | --- | --- |
| `cn.coderule:principle` 1.0.0 | 29 个注解，分 8 组：`guideline`（`SRP`、`OCP`、`LSP`、`ISP`、`DIP`）、`mindset`（`DRY`、`KISS`、`YAGNI`、`DesignByContract` 等）、`module`（`REP`、`CCP`、`CRP` 等）、`premise`、`document`（`CommentForInheritance`、`SideEffectFree`）、`refactor.Rename`、`smell.{BadSmell, WTF}`、`tool.TracerAmmunition`。其中 `refactor` 与 `smell` 两组的包名少一层，直接在 `cn.coderule.principle` 下；其余六组在 `cn.coderule.principle.principle` 下 | 无运行期行为。可作为自定义规则的输入，目前没有规则消费；common 里引用数为 0 |
| `com.google.code.findbugs:jsr305` | `javax.annotation.{Nullable, Nonnull, CheckForNull, ParametersAreNonnullByDefault, WillClose, WillNotClose, OverridingMethodsMustInvokeSuper}`、`javax.annotation.concurrent.{GuardedBy, Immutable, ThreadSafe}` | 空值与并发契约的标注，静态检查用 |
| `error_prone_annotations`（随 guava） | `com.google.errorprone.annotations.{Immutable, ThreadSafe, CheckReturnValue, CanIgnoreReturnValue, DoNotMock, RestrictedApi}` | 同上 |
| JUnit 平台 | `org.junit.platform.commons.annotation.{Contract, Testable}` | 标注供工具识别 |

没有 ArchUnit：`wolf-test-dependencies` 管理了 `archunit` 1.5.1（test scope），但没有模块声明它。

### 3.15 工作区新增、尚未提交的三个依赖

`common/pom.xml` 与 `boot/wolf-utils-dependencies/pom.xml` 在本文档写作期间被改动，新增以下三个 compile 依赖（2026-12-26 09:52，未提交，common 源码引用数均为 0）。
它们和上面大多数库一样没有测试专用类，以下是顺带可用的能力。

| 依赖 | 版本 | 可用于测试的能力 |
| --- | --- | --- |
| `org.apache.commons:commons-text` | 1.15.0 | 测试数据：`org.apache.commons.text.RandomStringGenerator`（`builder()` 链式配置字符范围与过滤条件）。夹具模板：`org.apache.commons.text.{StrSubstitutor, StringSubstitutor}`（`replace(source, map)`，`StringSubstitutor.createInterpolator()`）。断言辅助：`org.apache.commons.text.diff.{StringsComparator, EditScript}`（逐字符 diff）、`org.apache.commons.text.similarity.{LevenshteinDistance, JaccardSimilarity, CosineSimilarity, HammingDistance, LongestCommonSubsequenceDistance}`（相似度阈值）。另有 `org.apache.commons.text.{StringEscapeUtils, CaseUtils, WordUtils, StringTokenizer}` |
| `org.apache.commons:commons-compress` | 1.28.0 | 压缩包样本：`org.apache.commons.compress.archivers.zip.{ZipArchiveOutputStream, ZipArchiveInputStream, ZipArchiveEntry}`、`org.apache.commons.compress.archivers.tar.{TarArchiveOutputStream, TarArchiveEntry}`、`org.apache.commons.compress.archivers.jar.JarArchiveOutputStream`。纯内存读 zip：`org.apache.commons.compress.archivers.zip.ZipFile.builder()` + `org.apache.commons.compress.utils.SeekableInMemoryByteChannel`。格式嗅探的对照实现：`org.apache.commons.compress.archivers.ArchiveStreamFactory.detect(InputStream)`、`org.apache.commons.compress.compressors.CompressorStreamFactory.detect(InputStream)`。可复现归档：`org.apache.commons.compress.archivers.zip.X5455_ExtendedTimestamp`（固定时间戳）。xz / zstd / brotli 依赖可选外部库（`org.tukaani:xz`、`zstd-jni`、`org.brotli:dec`），当前 classpath 上没有；gzip / bzip2 / lzma / deflate 可直接用 |
| `org.apache.commons:commons-exec` | 1.6.0 | 起外部进程：`org.apache.commons.exec.{DefaultExecutor, CommandLine, ExecuteWatchdog, PumpStreamHandler, DefaultExecuteResultHandler, LogOutputStream}`。`DefaultExecutor.execute(CommandLine)` 返回退出码，`setWatchdog` 兜住卡死的进程，`PumpStreamHandler` 把 stdout / stderr 收进 `ByteArrayOutputStream`。另有 `org.apache.commons.exec.environment.EnvironmentUtils`（读取进程环境变量）、`org.apache.commons.exec.OS` |

## 4. common 现有测试用到了什么

74 个 `*Test.java`，819 个 `@Test`，集中在 `util.*` 与 `io.buffer.*`。下表数字是出现行数。

| 能力 | classpath 上 | 现有测试 |
| --- | --- | --- |
| `@Test` + 基础断言 | 有 | `assertEquals` 1124、`assertTrue` 375、`assertThrows` 307、`assertFalse` 247、`assertArrayEquals` 132、`assertNull` 79、`assertNotNull` 55、`assertSame` 21、`assertDoesNotThrow` 20 |
| `@TempDir` | 有 | 参数注入 32 处 |
| `assertInstanceOf` | 有 | 3 处 |
| `Assumptions` | 有 | 2 处 |
| `@BeforeEach` / `@AfterEach`、`@BeforeAll` / `@AfterAll` | 有 | 各 1 处 |
| 参数化 | 有 | 0 |
| `@DisplayName` | 有 | 0（用例名即方法名） |
| `@Timeout`、`assertTimeout` | 有 | 0 |
| 条件执行注解 | 有 | 0 |
| `@Nested`、`@Tag`、排序 | 有 | 0 |
| 自定义 Extension | 有 | 0 |
| Mockito | 有（compile） | 0 |
| JMH | 有（compile） | 0 |
| 日志断言 | 有 | 0 |
| Hutool / Guava / Commons / Spring 的测试辅助 | 有 | 0；测试代码直接用到的第三方库只有 Lombok、Jackson、fastjson2、Netty、Fory、commons-codec |
| 并发原语 | JDK | `CountDownLatch` 3 个类、`ExecutorService` 11 处；没有 `Thread.sleep` |

## 5. 缺口与建议

**scope**

* `mockito-core`、`jmh-core`、`jmh-generator-annprocess` 应改为 `test` scope。现在的 compile 让 framework、mqclient、各 starter 都带着 Mockito 和 JMH 发布。
* 改完后 Mockito 在 common 的 test classpath 上依然可用，不损失任何能力。

**版本**

* 第 2.2 节的 6 个属性要么删掉，要么让 wolf BOM 真正生效。保留"写了但不生效"的属性比没有更容易误判。

**不在 classpath 上、需要时再加**

| 想要 | 需要的 artifact | 说明 |
| --- | --- | --- |
| guava 测试工具：`EqualsTester`、`NullPointerTester`、`SerializableTester`、`EquivalenceTester`、`ClassSanityTester`、`CollectorTester`、`ForwardingWrapperTester`、`FakeTicker`、`GcFinalization`、`TestLogHandler` | `com.google.guava:guava-testlib`，test scope，版本跟随 guava（33.8.0-jre） | 主 jar 不含 `com.google.common.testing`。testlib 会把 `junit:junit` 4.13.2 传递进 test classpath：这些 tester 失败时抛 JUnit 的 `AssertionFailedError`，它是 `AssertionError` 的子类，Jupiter 下能正常报告。`AbstractPackageSanityTests`、`AbstractClassInitializationTest` 是 JUnit 3 的 `TestCase`，只有 Jupiter 引擎时不会被执行。`FreshValueGenerator`、`Platform`、`DummyProxy`、`RelationshipTester` 是包私有的，外部用不了 |
| `MockEnvironment`、`MockPropertySource` | `org.springframework:spring-test` | Spring 7 已把 `SocketUtils`、`SettableListenableFuture` 移除 |
| `MockitoExtension` | `org.mockito:mockito-junit-jupiter` | 不在 `mockito-core` 里 |
| 架构测试 | `com.tngtech.archunit:archunit` | BOM 已管理 1.5.1，直接在模块里声明即可 |
| 属性测试 / 轮询等待 / 高精度分位数 | `net.jqwik:jqwik`、`org.awaitility:awaitility`、`org.hdrhistogram:HdrHistogram` | BOM 已管理版本，注释写明"已决定、未使用" |
| 覆盖率 | `org.jacoco:jacoco-maven-plugin` 0.8.16 | BOM 只有版本记录，需在 pom 里声明插件 |

`NullPointerTester` 有个前提：它要求所有没标可空注解（简单名为 `Nullable`、`CheckForNull`、`NullableType`、`NullableDecl`）的参数都拒绝 null。
common 主代码目前只有 `StringUtil` 的 2 个方法标了 `javax.annotation.Nullable`，直接对工具类跑它会大面积失败，要先补注解或用 `ignore` 排除。

**容易踩的点**

* `com.google.common.io.TempFileCreator`、`org.apache.commons.io.ThreadMonitor`、`org.apache.commons.lang3.builder.Reflection` 是包私有的，jar 里有但外部用不了。
* Hutool 的 JSON 没有 `JSONPath`；要做路径断言用 fastjson2 的。
* `javax.el-api` 只有 API 没有实现，表达式求值相关的测试需要另加实现。
