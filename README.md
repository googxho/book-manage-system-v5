# 📚 图书管理系统 V5— 一个粗糙的微服务

> JDK 17 · Spring Boot 3.2.6 · MyBatis · MySQL

一个刻意保持"粗糙"的微服务 Demo，用来演示**从单体思维到微服务架构的演进过程**。

---
![alt text](image.png)

## 🏗️ 项目结构

```
book-manage-system-v5/
├── commons/              # 公共模块（实体类）
│   └── entity/{Book, User, Borrow}.java
├── user-service/         # 用户服务 → :8101
│   └── GET /user/{uid}
├── book-service/         # 图书服务 → :8201
│   └── GET /book/{bid}
└── borrow-service/       # 借阅服务 → :8301
    └── GET /borrow/{uid}   # 聚合用户 + 图书信息
```

借阅服务是一个**聚合服务**：查询某用户的借阅记录时，需要分别调用用户服务和图书服务，拼装成完整数据返回。

---

## 🔥 一、我们遇到了什么困境？

打开 `borrow-service` 的核心代码，问题一目了然：

```java
// BorrowServiceImpl.java — 当前的"远程调用"方式
User user = template.getForObject(
    "http://localhost:8101/user/" + uid, User.class);

List<Book> bookList = borrow.stream()
    .map(b -> template.getForObject(
        "http://localhost:8201/book/" + b.getBid(), Book.class))
    .collect(Collectors.toList());
```

这段代码**能跑**，但它埋下了四个炸弹：

| # | 困境 | 具体表现 |
|---|------|---------|
| 1 | **地址硬编码** | `localhost:8101` 写死在代码里。服务一多、环境一换（测试/生产），改到崩溃 |
| 2 | **单点直连** | 直接调 IP:端口。如果 user-service 挂了或者扩容到 3 台，你的代码怎么知道？ |
| 3 | **无容错能力** | user-service 响应慢了怎么办？超时、重试、熔断全都没有，一个服务崩，全链路垮 |
| 4 | **配置散落** | 每个服务的数据库连接、端口号散落在各自的 `application.yml` 里，改一个配置要改 N 个文件 |

这其实就是**单体思维写微服务**的典型症状。

---

## 💡 二、别人是怎么解决的？

Spring Cloud 提供了一整套组件，逐个击破上面的困境：

```mermaid
graph LR
    A[浏览器] --> B[Gateway<br/>网关]
    B --> C[user-service]
    B --> D[book-service]
    B --> E[borrow-service]
    C --> F[(MySQL)]
    D --> F
    E --> F
    E -.->|Feign 调用| C
    E -.->|Feign 调用| D
    G[Nacos<br/>注册中心] --- C
    G --- D
    G --- E
    H[Nacos<br/>配置中心] --- C
    H --- D
    H --- E
```

### 2.1 服务发现 → 解决"地址硬编码"

> **困境 1 & 2**：服务地址写死，不知道有几个实例、它们在哪儿

用 **Nacos / Eureka** 做注册中心：

```
❌ 之前：restTemplate.getForObject("http://localhost:8101/user/" + uid)
✅ 之后：feignClient.getUser(uid)  // 只关心服务名，不关心地址
```

所有服务启动时把自己注册到 Nacos，调用方只需知道**服务名**，Nacos 自动返回可用的 IP:端口。

### 2.2 声明式调用 → 告别手写 RestTemplate

> 调用远程服务像调用本地方法一样简单

用 **OpenFeign**：

```java
// 之前：手写 URL、手动序列化，一坨样板代码
User user = template.getForObject("http://localhost:8101/user/" + uid, User.class);

// 之后：一个接口搞定
@FeignClient("user-service")
public interface UserClient {
    @GetMapping("/user/{uid}")
    User getUser(@PathVariable int uid);
}
```

### 2.3 负载均衡 → 解决"单点直连"

> **困境 2**：多个实例时，请求该发给谁？

**Spring Cloud LoadBalancer** 自动轮询：

```
borrow-service 调用 user-service
  → Nacos 返回 [192.168.1.10:8101, 192.168.1.11:8101, 192.168.1.12:8101]
  → LoadBalancer 挑一个 → 发给 192.168.1.11:8101
```

### 2.4 服务熔断 → 解决"无容错能力"

> **困境 3**：一个服务慢了，拖着整个链路一起死

用 **Sentinel / Resilience4j**：

```
user-service 响应超时
  → 触发熔断
  → 直接返回兜底数据："用户信息暂不可用"
  → 不影响借阅服务主流程
```

### 2.5 配置中心 → 解决"配置散落"

> **困境 4**：改一个数据库地址要改 4 个 application.yml

用 **Nacos Config**：

```
❌ 之前：每个服务的 application.yml 各写一份数据库配置
✅ 之后：Nacos 里改一次，所有服务实时生效，无需重启
```

### 2.6 API 网关 → 统一入口

> 前端要调 3 个不同端口？不优雅

用 **Spring Cloud Gateway**：

```
❌ 之前：前端分别调 localhost:8101、8201、8301
✅ 之后：前端只调 localhost:8080
         /api/user/**   → user-service
         /api/book/**   → book-service
         /api/borrow/** → borrow-service
```

---

## 🎯 三、这个项目的定位

这个项目故意停在**最原始的状态**——没有注册中心、没有 Feign、没有网关，只有赤裸裸的 `RestTemplate` + 硬编码 URL。

**目的不是"做一个生产级微服务"，而是让你亲身体验：**

| 阶段 | 你会感受到 |
|------|-----------|
| 📍 **现在**（本项目） | "这代码怎么这么丑？地址写死好难受" |
| 🔜 引入 Nacos | "原来服务发现这么简单！" |
| 🔜 引入 Feign | "调用远程服务和调本地方法一样" |
| 🔜 引入 Gateway | "前端终于不用记三个端口了" |
| 🔜 引入 Sentinel | "再也不怕下游服务炸了" |

每一个组件的引入，都对应解决一个你**亲手踩过的坑**。

---

## 🚀 快速启动

```bash
# 1. 确认 JDK 17
export JAVA_HOME=/path/to/jdk-17

# 2. 安装依赖
mvn install -DskipTests

# 3. 分别启动三个服务（三个终端）
mvn spring-boot:run -pl user-service     # → http://localhost:8101
mvn spring-boot:run -pl book-service     # → http://localhost:8201
mvn spring-boot:run -pl borrow-service   # → http://localhost:8301

# 4. 打开浏览器测试
open test-api.html
```

---

## 🧪 接口一览

| 服务 | 方法 | 路径 | 说明 |
|------|------|------|------|
| user-service | GET | `/user/{uid}` | 查询用户 |
| book-service | GET | `/book/{bid}` | 查询图书 |
| borrow-service | GET | `/borrow/{uid}` | 查询借阅详情（聚合） |

---

## 📦 技术栈

| 组件 | 版本 |
|------|------|
| JDK | 17 |
| Spring Boot | 3.2.6 |
| MyBatis | 3.0.3 |
| MySQL Connector | 8.0.33 |
| Lombok | 1.18.34 |
