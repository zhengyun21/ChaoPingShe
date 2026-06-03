# Spring AI 学习文档

> **本文档基于 Spring AI Alibaba（通义千问）编写**

## 目录

1. [Spring AI 简介](#1-spring-ai-简介)
2. [环境准备](#2-环境准备)
3. [核心概念](#3-核心概念)
4. [快速入门：第一个Spring AI应用](#4-快速入门第一个spring-ai应用)
5. [核心API详解](#5-核心api详解)
6. [对话记忆管理](#6-对话记忆管理)
7. [向量检索与RAG](#7-向量检索与rag)
8. [函数调用](#8-函数调用)
9. [多模态能力](#9-多模态能力)
10. [常见问题与最佳实践](#10-常见问题与最佳实践)

---

## 1. Spring AI 简介

### 1.1 什么是Spring AI

Spring AI 是Spring生态官方推出的AI开发框架，专为Java开发者设计。**2025年5月20日，Spring AI 1.0 GA版本正式发布**，标志着Java开发者正式进入AI应用开发时代。

### 1.2 核心特性

| 特性 | 说明 |
|------|------|
| **模型可移植性** | 一套代码支持20+种AI模型（OpenAI、Azure OpenAI、DeepSeek、阿里云通义千问等） |
| **统一API接口** | 提供ChatClient、EmbeddingClient、ImageClient等统一抽象 |
| **企业级功能** | 支持对话记忆、RAG检索增强、函数调用、多模态处理 |
| **Spring生态集成** | 与Spring Boot、Spring Framework无缝集成 |

### 1.3 架构概览

```
┌─────────────────────────────────────────────────────────┐
│                      应用层                              │
│         (开发者直接使用的业务代码)                        │
├─────────────────────────────────────────────────────────┤
│                    功能组件层                            │
│  (Prompt模板、ChatMemory、RAG组件、多模态组件)            │
├─────────────────────────────────────────────────────────┤
│                    核心抽象层                            │
│   ChatClient | EmbeddingClient | VectorStore | FunctionCall │
├─────────────────────────────────────────────────────────┤
│                    模型适配层                            │
│   通义千问 | DeepSeek | OpenAI | Azure OpenAI | ...     │
└─────────────────────────────────────────────────────────┘
```

---

## 2. 环境准备

### 2.1 基础环境要求

| 要求 | 版本 |
|------|------|
| JDK | 17+（推荐JDK 21） |
| Spring Boot | 3.x.x |
| Spring Framework | 6.x.x |
| Spring AI | 1.0.0+ |
| 阿里云DashScope | 已开通通义千问API |

### 2.2 Maven依赖配置

在`pom.xml`中添加Spring AI Alibaba依赖：

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 
         http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    
    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.4.0</version>
    </parent>
    
    <properties>
        <spring-ai.version>1.1.2.1</spring-ai.version>
    </properties>
    
    <!-- 添加 Maven 仓库 -->
    <repositories>
        <repository>
            <id>aliyun</id>
            <name>Aliyun Maven Repository</name>
            <url>https://maven.aliyun.com/repository/public</url>
            <releases>
                <enabled>true</enabled>
            </releases>
            <snapshots>
                <enabled>false</enabled>
            </snapshots>
        </repository>
        <repository>
            <id>spring-milestones</id>
            <name>Spring Milestones</name>
            <url>https://repo.spring.io/milestone</url>
            <releases>
                <enabled>false</enabled>
            </releases>
            <snapshots>
                <enabled>false</enabled>
            </snapshots>
        </repository>
    </repositories>
    
    <pluginRepositories>
        <pluginRepository>
            <id>aliyun-plugin</id>
            <name>Aliyun Maven Plugin Repository</name>
            <url>https://maven.aliyun.com/repository/public</url>
            <releases>
                <enabled>true</enabled>
            </releases>
            <snapshots>
                <enabled>false</enabled>
            </snapshots>
        </pluginRepository>
    </pluginRepositories>
    
    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>com.alibaba.cloud.ai</groupId>
                <artifactId>spring-ai-alibaba-bom</artifactId>
                <version>${spring-ai.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>
    
    <dependencies>
        <!-- Spring AI Alibaba (通义千问) -->
        <dependency>
            <groupId>com.alibaba.cloud.ai</groupId>
            <artifactId>spring-ai-alibaba-starter-dashscope</artifactId>
        </dependency>
        
        <!-- Spring Web (用于REST接口) -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        
        <!-- Spring Boot Test -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

</project>
```

### 2.3 配置文件

在`application.yaml`中配置阿里云DashScope API密钥：

```yaml
spring:
  ai:
    dashscope:
      api-key: ${AI_DASHSCOPE_API_KEY}  # 阿里云DashScope API Key
      chat:
        options:
          model: qwen-plus          # 使用的模型
          temperature: 0.7           # 生成随机性 (0-1)
```

### 2.4 阿里云DashScope配置

1. **开通服务**：登录[阿里云百炼平台](https://dashscope.console.aliyun.com/)

2. **获取API Key**：
   - 进入「模型广场」→「API Key管理」
   - 创建API Key并保存

3. **设置环境变量**：

```bash
# Linux/Mac
export AI_DASHSCOPE_API_KEY=your-api-key-here

# Windows (PowerShell)
$env:AI_DASHSCOPE_API_KEY="your-api-key-here"
```

### 2.5 通义千问模型选择

| 模型 | 说明 | 适用场景 |
|------|------|----------|
| **qwen-turbo** | 速度快，性价比高 | 简单对话、快速响应 |
| **qwen-plus** | 能力较强 | 复杂推理、多轮对话 |
| **qwen-max** | 最强能力 | 复杂任务、专业领域 |
| **qwen-max-long** | 长上下文 | 长文本处理 |

---

## 3. 核心概念

### 3.1 专业术语表

| 术语 | 英文 | 说明 |
|------|------|------|
| **大语言模型** | LLM (Large Language Model) | 具有大规模参数的语言模型，能理解和生成人类语言 |
| **提示词** | Prompt | 给大模型的输入文本，引导模型生成响应 |
| **嵌入向量** | Embedding | 将文本转换为数值向量，用于语义搜索和相似度计算 |
| **向量数据库** | Vector Store | 专门存储和检索向量数据的数据库 |
| **RAG** | Retrieval Augmented Generation | 检索增强生成，结合知识库提升回答质量 |
| **函数调用** | Function Calling | 让大模型调用外部函数扩展能力 |
| **Tokens** | Tokens | 模型处理文本的基本单位（约1个中文=1-2个tokens） |
| **温度参数** | Temperature | 控制生成随机性的参数，值越高越随机 |

### 3.2 Spring AI 模块结构

```
spring-ai-core                 # 基础与抽象层，提供统一API
spring-ai-alibaba              # 阿里云通义千问适配
spring-ai-openai               # OpenAI模型适配
spring-ai-azure-openai         # Azure OpenAI适配
spring-ai-deepseek             # DeepSeek模型适配
spring-ai-qianfan              # 百度千帆模型适配
spring-ai-mcp                  # MCP协议支持
```

---

## 4. 快速入门：第一个Spring AI应用

### 4.1 创建简单的聊天服务

创建一个REST接口，让用户能与AI对话：

```java
package com.example.demo.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ChatController {

    private final ChatClient chatClient;

    @Autowired
    public ChatController(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    @GetMapping("/chat")
    public String chat(@RequestParam String message) {
        return chatClient.prompt()
                .user(message)
                .call()
                .content();
    }
}
```

### 4.2 测试运行

启动应用后，访问：
```
http://localhost:8080/chat?message=你好，请介绍一下你自己
```

### 4.3 代码解析

| 代码部分 | 说明 |
|---------|------|
| `ChatClient` | Spring AI提供的统一聊天客户端接口 |
| `prompt().user(message)` | 构建用户消息 |
| `.call()` | 发送请求到AI模型 |
| `.content()` | 获取AI的响应内容 |

---

## 5. 核心API详解

### 5.1 ChatClient 详解

`ChatClient`是Spring AI最核心的组件，提供统一的聊天接口。

#### 5.1.1 基本用法

```java
@Autowired
private ChatClient chatClient;

// 简单对话
String response = chatClient.prompt()
    .user("什么是Spring AI?")
    .call()
    .content();
```

#### 5.1.2 配置系统提示词

```java
String response = chatClient.prompt()
    .system("你是一个专业的Java技术顾问，专长于Spring生态")
    .user("请解释一下Spring Boot和Spring Framework的区别")
    .call()
    .content();
```

**专业术语解释**：
- **System Prompt（系统提示词）**：设置AI的角色和行为规则，AI会遵循这个规则来响应用户

#### 5.1.3 流式响应

对于长文本回答，可以使用流式响应提升用户体验：

```java
Flux<String> stream = chatClient.prompt()
    .user("请写一首关于春天的诗")
    .stream()
    .content();

// 逐块处理
stream.subscribe(chunk -> System.out.print(chunk));
```

### 5.2 PromptTemplate 提示词模板

使用模板可以动态构建提示词，实现更灵活的交互。

#### 5.2.1 简单模板

```java
PromptTemplate promptTemplate = new PromptTemplate(
    "请解释{concept}的概念，并给出一个{language}代码示例"
);

Map<String, Object> params = Map.of(
    "concept", "依赖注入",
    "language", "Java"
);

String prompt = promptTemplate.render(params);
// 结果: "请解释依赖注入的概念，并给出一个Java代码示例"
```

#### 5.2.2 在ChatClient中使用模板

```java
PromptTemplate template = new PromptTemplate(
    "我正在学习{topic}，请推荐{count}本入门书籍"
);

String response = chatClient.prompt()
    .user(template.render(Map.of("topic", "Spring AI", "count", 3)))
    .call()
    .content();
```

### 5.3 EmbeddingClient 嵌入向量

将文本转换为向量，用于语义搜索、相似度计算等场景。

#### 5.3.1 基本用法

```java
@Autowired
private EmbeddingClient embeddingClient;

// 将文本转换为向量
EmbeddingResponse response = embeddingClient.embed(
    RequestBeans.Embedding.of("Spring AI是Spring生态的AI框架")
);

// 获取向量
List<Double> vector = response.getResult().getOutput();
```

#### 5.3.2 批量处理

```java
List<String> texts = List.of(
    "Spring AI是什么",
    "Java是最好的编程语言",
    "Spring Boot简化了Spring开发"
);

EmbeddingResponse response = embeddingClient.embed(texts);
List<Double> vector1 = response.getResult().getOutput().get(0);
List<Double> vector2 = response.getResult().getOutput().get(1);
```

---

## 6. 对话记忆管理

### 6.1 什么是对话记忆

对话记忆让AI能够记住对话上下文，实现连续对话能力。

**专业术语**：
- **Context Window（上下文窗口）**：模型能处理的最大tokens数量
- **Chat Memory（对话记忆）**：存储对话历史的数据结构

### 6.2 使用MessageWindowChatMemory

```java
@Configuration
public class ChatConfig {

    @Bean
    public ChatClient chatClient(ChatModel chatModel) {
        return ChatClient.builder(chatModel)
                .defaultSystem("你是一个友好的AI助手")
                .build();
    }

    @Bean
    public ChatMemory chatMemory() {
        // 保留最近10轮对话
        return MessageWindowChatMemory.builder()
                .maxMessages(10)
                .build();
    }
}
```

### 6.3 带记忆的对话

```java
@RestController
public class MemoryChatController {

    private final ChatClient chatClient;
    private final ChatMemory chatMemory;

    public MemoryChatController(ChatClient chatClient, ChatMemory chatMemory) {
        this.chatClient = chatClient;
        this.chatMemory = chatMemory;
    }

    @GetMapping("/chatWithMemory")
    public String chat(@RequestParam String message) {
        // 将用户消息添加到记忆
        chatMemory.add(UserMessage.of(message));

        // 构建带记忆的请求
        String response = chatClient.prompt()
                .messages(chatMemory.messages())
                .call()
                .content();

        // 将AI响应添加到记忆
        chatMemory.add(AssistantMessage.of(response));

        return response;
    }
}
```

---

## 7. 向量检索与RAG

### 7.1 RAG概述

**RAG（Retrieval Augmented Generation，检索增强生成）** 是一种让AI"看懂"私有数据的技术。

```
用户问题 → 向量化 → 向量数据库检索 → 相关文档 → 增强Prompt → LLM生成 → 最终回答
```

**为什么需要RAG**：
- 解决模型知识截止日期问题
- 让AI访问私有/实时数据
- 减少模型幻觉（hallucination）

### 7.2 完整RAG实现

#### 7.2.1 添加依赖

```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-starter-vectorstore-pgvector</artifactId>
</dependency>
```

#### 7.2.2 配置向量数据库

```yaml
spring:
  ai:
    vectorstore:
      pgvector:
        dimensions: 1536  # 通义千问embedding维度
```

#### 7.2.3 文档处理与存储

```java
@Service
public class DocumentService {

    @Autowired
    private EmbeddingClient embeddingClient;

    @Autowired
    private PgVectorStore vectorStore;

    // 1. 文档预处理与存储
    public void ingestDocument(String content, String metadata) {
        // 将文档内容向量化
        Embedding embedding = embeddingClient.embed(
            RequestBeans.Embedding.of(content)
        ).getResult();

        // 创建文档对象
        Document document = Document.builder()
                .id(UUID.randomUUID().toString())
                .text(content)
                .embedding(embedding.getOutput())
                .metadata(Map.of("source", metadata))
                .build();

        // 存储到向量数据库
        vectorStore.add(List.of(document));
    }

    // 2. 相似度检索
    public List<String> search(String query, int topK) {
        // 将查询向量化
        Embedding queryEmbedding = embeddingClient.embed(
            RequestBeans.Embedding.of(query)
        ).getResult();

        // 检索相似文档
        List<Document> documents = vectorStore.similaritySearch(
            SearchRequest.query(query)
                    .withTopK(topK)
                    .withSimilarityThreshold(0.7)
        );

        return documents.stream()
                .map(Document::getText)
                .toList();
    }
}
```

#### 7.2.4 RAG完整流程

```java
@Service
public class RagService {

    @Autowired
    private ChatClient chatClient;

    @Autowired
    private DocumentService documentService;

    public String answer(String question) {
        // Step 1: 检索相关文档
        List<String> relevantDocs = documentService.search(question, 3);

        // Step 2: 构建增强提示词
        String context = String.join("\n\n", relevantDocs);
        String augmentedPrompt = """
            基于以下参考资料回答用户问题。如果资料中没有相关信息，请如实说明。
            
            参考资料：
            %s
            
            用户问题：%s
            """.formatted(context, question);

        // Step 3: 调用LLM生成回答
        return chatClient.prompt()
                .user(augmentedPrompt)
                .call()
                .content();
    }
}
```

---

## 8. 函数调用

### 8.1 什么是函数调用

函数调用（Function Calling）允许AI调用预定义的Java方法，扩展其能力范围。

**应用场景**：
- 查询数据库获取实时数据
- 调用第三方API
- 执行计算逻辑
- 访问文件系统

### 8.2 实现示例

#### 8.2.1 定义工具类

```java
public class WeatherTools {

    @Tool(description = "获取指定城市的当前天气")
    public String getWeather(@ToolParam(description = "城市名称") String city) {
        // 实际项目中调用天气API
        return switch (city) {
            case "北京" -> "晴，15°C";
            case "上海" -> "多云，20°C";
            case "广州" -> "雨，25°C";
            default -> "未知";
        };
    }

    @Tool(description = "获取当前日期和时间")
    public String getCurrentTime() {
        return LocalDateTime.now().toString();
    }
}
```

#### 8.2.2 配置函数调用

```java
@Configuration
public class FunctionConfig {

    @Bean
    public ChatClient chatClient(ChatModel chatModel, WeatherTools weatherTools) {
        return ChatClient.builder(chatModel)
                .defaultSystem("你是一个智能助手，可以查询天气和时间")
                .defaultTools(weatherTools)  // 注册工具
                .build();
    }
}
```

#### 8.2.3 使用函数调用

```java
@RestController
public class FunctionCallController {

    @Autowired
    private ChatClient chatClient;

    @GetMapping("/ask")
    public String ask(@RequestParam String question) {
        // AI会自动判断是否需要调用函数
        return chatClient.prompt()
                .user(question)
                .call()
                .content();
    }
}
```

**请求示例**：
```
GET /ask?question=北京今天天气怎么样
```
**响应**：AI会自动调用getWeather("北京")并返回结果

---

## 9. 多模态能力

### 9.1 什么是多模态

多模态（Multimodal）指处理多种类型数据的能力，包括文本、图像、音频、视频等。

### 9.2 图像理解

```java
@RestController
public class ImageController {

    @Autowired
    private ChatClient chatClient;

    @PostMapping("/analyzeImage")
    public String analyzeImage(@RequestParam("image") MultipartFile image) throws IOException {
        // 将图像转换为base64
        String base64Image = Base64.getEncoder().encodeToString(image.getBytes());

        return chatClient.prompt()
                .user(u -> u
                        .text("请描述这张图片的内容")
                        .media(MimeTypeUtils.IMAGE_JPEG, base64Image)
                )
                .call()
                .content();
    }
}
```

---

## 10. 常见问题与最佳实践

### 10.1 常见问题

#### Q1: API调用超时怎么办？

```yaml
spring:
  ai:
    dashscope:
      chat:
        options:
          timeout: 120s  # 增加超时时间
```

#### Q2: 如何处理API限流？

```java
// 使用Spring Retry
@Retryable(maxAttempts = 3, delay = 1000)
public String chatWithRetry(String message) {
    return chatClient.prompt().user(message).call().content();
}
```

#### Q3: 如何降低成本？

- 使用流式响应（减少等待时间）
- 设置合理的maxTokens
- 使用更便宜的模型（如qwen-turbo）

### 10.2 最佳实践

1. **密钥管理**：永远使用环境变量，不要将API Key提交到代码仓库

2. **错误处理**：

```java
try {
    return chatClient.prompt().user(message).call().content();
} catch (Exception e) {
    log.error("AI调用失败", e);
    return "服务暂时不可用，请稍后重试";
}
```

3. **Prompt工程**：
   - 保持提示词清晰具体
   - 使用分隔符区分不同部分
   - 给AI设定角色提升回答质量

4. **性能优化**：
   - 异步处理非核心逻辑
   - 合理使用缓存
   - 批量处理embedding请求

### 10.3 学习路径建议

```
第1周：基础入门
├── 理解LLM和AI基本概念
├── 完成Hello World示例
├── 掌握PromptTemplate用法

第2周：核心功能
├── ChatClient深入学习
├── 对话记忆实现
├── 函数调用实战

第3周：进阶应用
├── RAG完整实现
├── 向量数据库集成
├── 多模态能力

第4周：项目实战
├── 企业级AI应用开发
├── 性能优化
├── 生产环境部署
```

---

## 参考资源

- [Spring AI 官方文档](https://docs.spring.io/spring-ai/reference/)
- [Spring AI GitHub](https://github.com/spring-projects/spring-ai)
- [Spring AI 1.0 GA发布公告](https://spring.io/blog/2025/05/20/spring-ai-1-0-ga)

---

**祝学习愉快！** 🚀
