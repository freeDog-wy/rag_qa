<div align="center">

# RAG-QA 智能知识库问答系统

**基于检索增强生成（RAG）技术的开源知识库问答平台**

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](https://opensource.org/licenses/MIT)
[![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.5.10-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3.5-42b883?logo=vue.js)](https://vuejs.org/)
[![Elasticsearch](https://img.shields.io/badge/Elasticsearch-8.19-005571?logo=elasticsearch)](https://www.elastic.co/)

[快速开始](#-快速开始) · [系统架构](#️-系统架构) · [功能特性](#-功能特性) · [部署指南](#-部署指南) · [贡献指南](#-贡献指南)

</div>

---

## 项目简介

RAG-QA 是一套面向企业和个人的**开源知识库智能问答系统**。用户可上传 PDF、Word、Excel 等格式文档，系统自动完成文档解析、分块、向量化，并通过混合检索（向量检索 + 关键词检索）+ Cohere 重排序召回最相关内容，最终由智谱 GLM 大语言模型生成有引用溯源的流式回答。

**核心 RAG 链路：**
```
文档上传 → 异步解析（MQ）→ 分块向量化 → 存入 Elasticsearch
                                                      ↓
用户提问 → 向量检索 + 关键词检索 → RRF 融合 → Cohere 重排序 → GLM 生成回答
```

> **适用场景：** 企业内部知识库、技术文档检索、客服知识库、个人文档助手等。

---

## ✨ 功能特性

### 📚 知识库管理
- 多格式文档支持：PDF、Word（`.doc`/`.docx`）、Excel（`.xls`/`.xlsx`）、PPT、TXT、Markdown
- 文档异步解析与向量化，大文件不阻塞主流程（基于 RabbitMQ）
- 公开 / 私有知识库权限控制，支持多成员协作
- 知识库级别参数配置：向量模型、检索阈值、Top-N、LLM 模型

### 💬 智能问答
- 流式响应（SSE），实时展示生成过程
- 多轮对话，维持上下文语义连贯性
- 回答自动标注引用来源，支持溯源至原始文档片段
- 会话历史持久化、全文搜索与管理

### 🔍 混合检索引擎
- **向量检索**：基于智谱 `embedding-3` 模型（1024 维）的语义相似度检索
- **关键词检索**：Elasticsearch BM25 全文检索
- **RRF 融合**：Reciprocal Rank Fusion 多路结果融合排序
- **Cohere 重排序**：`rerank-multilingual-v3.0` 多语言重排，进一步提升准确率
- 可配置参数：`vector-top-n`、`keyword-top-n`、`rrf-k`、`rerank-top-n`、`min-score`

### 🛡️ 系统基础
- 前后端分离架构（Spring Boot + Vue 3）
- JWT 无状态身份认证，接口级权限控制（Spring Security）
- Redis 缓存加速，异步任务队列保障稳定性
- MinIO 对象存储，支持原始文档下载与预览
- 结构化日志（Logback），支持调试与线上问题定位

---

## 🏗️ 系统架构

```
┌──────────────────────────────────────────────────────────────────┐
│                           用户层                                  │
│              PC 浏览器 / 移动端浏览器 / API 调用                   │
└────────────────────────┬─────────────────────────────────────────┘
                         │ HTTP / SSE
┌────────────────────────▼─────────────────────────────────────────┐
│                        应用层                                     │
│   ┌──────────────────────────────────────────────────────────┐   │
│   │              Vue 3 前端 (port: 3001)                     │    │
│   └──────────────────────────────────────────────────────────┘   │
│   ┌──────────────────────────────────────────────────────────┐   │
│   │              Spring Boot 后端 (port: 8080)                │   │
│   │  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌───────────┐    │   │
│   │  │ 用户模块  │ │ 知识库   │ │ 文档模块  │ │  问答模块  │    │   │
│   │  │  (JWT)   │ │  模块    │ │(解析/存储)│ │(RAG链路)  │    │    │
│   │  └──────────┘ └──────────┘ └──────────┘ └───────────┘    │   │
│   │  ┌────────────────────────────────────────────────────┐  │   │
│   │  │          检索模块（向量检索 + 关键词检索 + 重排序）   │  │   │
│   │  └────────────────────────────────────────────────────┘  │   │
│   └──────────────────────────────────────────────────────────┘   │
└────────┬──────────┬──────────┬──────────┬────────────────────────┘
         │          │          │          │
┌────────▼──┐ ┌─────▼────┐ ┌──▼──────┐ ┌▼────────────────────────┐
│   MySQL   │ │  Redis   │ │  MinIO  │ │     Elasticsearch       │
│ 关系型数据 │ │ 缓存/会话 │ │ 文档存储│ │  向量索引 + 全文检索      │
└───────────┘ └──────────┘ └─────────┘ └─────────────────────────┘
                                                    ▲
                                        ┌───────────┴──────────┐
                                        │      RabbitMQ         │
                                        │  文档解析 / 向量化队列  │
                                        └──────────────────────┘
```

**外部 AI 服务：**
- [智谱 AI（ZhipuAI）](https://open.bigmodel.cn/)：Embedding 向量化（`embedding-3`）& 对话生成（`GLM-4.7`）
- [Cohere](https://cohere.com/)：多语言重排序（`rerank-multilingual-v3.0`）

---

## 🛠️ 技术栈

### 后端

| 技术 | 版本 | 说明 |
|------|------|------|
| Java | 21 | LTS 版本，使用 Virtual Threads |
| Spring Boot | 3.5.10 | 核心框架 |
| Spring Security | 6.x | 认证与授权（JWT） |
| MyBatis-Plus | 3.5.15 | ORM 框架，逻辑删除支持 |
| MySQL | 8.0 | 主数据库 |
| Redis | latest | 缓存、会话存储 |
| Elasticsearch | 8.19.0 | 向量存储 + BM25 全文检索 |
| RabbitMQ | 3.12 | 异步文档解析任务队列 |
| MinIO | 8.5.12 | 对象存储（原始文档） |
| Apache PDFBox | 2.0.32 | PDF 解析 |
| Apache POI | 5.3.0 | Office 文档解析 |
| Apache Tika | 2.9.2 | 通用文件类型检测 |
| JJWT | 0.12.6 | JWT 生成与验证 |
| Hutool | 5.8.32 | Java 工具库 |

### 前端

| 技术 | 版本 | 说明 |
|------|------|------|
| Vue | 3.5.30 | 前端框架（Composition API） |
| TypeScript | 5.9.3 | 类型安全 |
| Vite | 8.0.1 | 构建工具 |
| Element Plus | 2.13.6 | UI 组件库 |
| Pinia | 3.0.4 | 状态管理 |
| Vue Router | 4.6.4 | 客户端路由 |
| Axios | 1.14.0 | HTTP 客户端 |

---

## 🚀 快速开始

### 环境要求

| 依赖 | 最低版本 | 说明 |
|------|---------|------|
| JDK | 21 | 推荐使用 OpenJDK 21 LTS |
| Node.js | 18+ | 前端构建 |
| Docker & Docker Compose | 24+ | 一键启动中间件（推荐） |

> **外部服务：** 需要自行申请 [智谱 AI API Key](https://open.bigmodel.cn/) 和 [Cohere API Key](https://cohere.com/)，两者均提供免费额度。

---

### 第一步：克隆项目

```bash
git clone https://github.com/yourusername/rag_qa.git
cd rag_qa
```

### 第二步：启动中间件（Docker Compose）

项目提供 `docker-compose.yaml` 一键启动所有中间件（MySQL 8.0、Redis、Elasticsearch 8.19、RabbitMQ 3.12、MinIO）：

```bash
cd docker-deployments
docker-compose up -d
```

启动后各服务端口：

| 服务 | 端口 | Web 管理界面 |
|------|------|-------------|
| MySQL | 3306 | — |
| Redis | 6379 | — |
| Elasticsearch | 9200 | — |
| RabbitMQ | 5672 | http://localhost:15672（admin/123456）|
| MinIO | 9000 | http://localhost:9001（admin/admin123456）|

> ⚠️ **安全警告：** Docker Compose 中的默认密码（`123456`、`admin123456`）**仅供本地开发使用**，生产部署前必须修改所有密码。

### 第三步：初始化数据库

```bash
mysql -u root -p rag_qa < schema.sql
```

> 如果使用 Docker Compose 启动的 MySQL，执行：
> ```bash
> docker exec -i mysql-dev mysql -u root -p123456 rag_qa < schema.sql
> ```

### 第四步：配置后端环境变量

复制配置模板并填写实际值：

```bash
cp src/main/resources/application-dev.yml.example src/main/resources/application-dev.yml
```

编辑 `application-dev.yml`，需要配置以下关键项：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/rag_qa?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
    username: root
    password: <YOUR_MYSQL_PASSWORD>
  data:
    redis:
      host: localhost
      port: 6379
      password: <YOUR_REDIS_PASSWORD>
      database: 0
  elasticsearch:
    password: <YOUR_ES_PASSWORD>        # Docker Compose 默认：123456
  rabbitmq:
    password: <YOUR_RABBITMQ_PASSWORD>  # Docker Compose 默认：123456

minio:
  access-key: admin                     # Docker Compose 默认
  secret-key: <YOUR_MINIO_SECRET_KEY>  # Docker Compose 默认：admin123456

jwt:
  secret: <YOUR_JWT_SECRET_KEY>         # 建议 32 位以上随机字符串

zhipu:
  api-key: <YOUR_ZHIPU_API_KEY>        # 从 https://open.bigmodel.cn/ 获取

cohere:
  api-key: <YOUR_COHERE_API_KEY>       # 从 https://cohere.com/ 获取
```

### 第五步：启动后端

```bash
./mvnw spring-boot:run
```

后端服务默认运行于 `http://localhost:8080/api`

> **Windows 用户** 使用 `mvnw.cmd spring-boot:run`

### 第六步：配置并启动前端

```bash
cd frontend
npm install
```

复制前端环境配置：

```bash
cp .env.development.example .env.development
```

`.env.development` 中配置后端地址：

```env
VITE_API_BASE_URL=http://localhost:8080/api
```

启动开发服务器：

```bash
npm run dev
```

前端访问地址：`http://localhost:3001`

---

## 📖 使用指南

### 1. 注册与登录

访问 `http://localhost:3001`，首次使用请注册账号并登录。

### 2. 创建知识库

进入「知识库」页面 → 点击「新建知识库」→ 填写名称、描述，设置公开或私有权限。

### 3. 上传文档

进入目标知识库 → 点击「上传文档」→ 选择本地文件（支持 PDF、Word、Excel、PPT、TXT、Markdown）。

系统将异步完成文档解析与向量化，可在文档列表查看处理进度。

### 4. 开始问答

进入「智能问答」页面 → 选择知识库 → 输入问题，即可获得带引用来源的 AI 回答。

---

## 📦 部署指南

### Docker 生产部署

1. **修改中间件密码**：编辑 `docker-deployments/docker-compose.yaml`，将所有默认密码替换为强密码。

2. **构建后端镜像**：

   ```bash
   ./mvnw clean package -DskipTests
   docker build -t rag-qa-backend:latest .
   ```

3. **构建前端静态资源**：

   ```bash
   cd frontend
   npm run build
   # dist/ 目录即为静态资源，通过 Nginx 托管
   ```

4. **配置 Nginx 反向代理**（参考）：

   ```nginx
   server {
       listen 80;
       server_name your-domain.com;

       # 前端静态资源
       location / {
           root /path/to/frontend/dist;
           try_files $uri $uri/ /index.html;
       }

       # 后端 API 反向代理
       location /api/ {
           proxy_pass http://localhost:8080/api/;
           proxy_set_header Host $host;
           proxy_set_header X-Real-IP $remote_addr;
           # SSE 流式响应配置
           proxy_buffering off;
           proxy_cache off;
           proxy_read_timeout 300s;
       }
   }
   ```

### 手动打包部署

```bash
# 打包后端
./mvnw clean package -DskipTests
# 生成 target/rag_qa-0.0.1-SNAPSHOT.jar

# 打包前端
cd frontend && npm run build
# 生成 frontend/dist/ 目录
```

---

## 🔒 安全建议

在将系统暴露到公网前，请务必完成以下检查：

- [ ] 修改所有中间件默认密码（MySQL、Redis、MinIO、RabbitMQ）
- [ ] 为 JWT 设置足够长度的随机密钥（建议 ≥ 32 位）
- [ ] 妥善保管 智谱 AI 和 Cohere 的 API Key，切勿提交到代码仓库
- [ ] 配置 HTTPS（通过 Nginx + Let's Encrypt）
- [ ] 开启 Elasticsearch 安全认证（`xpack.security.enabled=true`）
- [ ] 定期备份 MySQL 数据和 MinIO 存储桶

---

## 🤝 贡献指南

欢迎提交 Issue 和 Pull Request！

### 开发规范

- **后端**：遵循 [阿里巴巴 Java 开发手册](https://github.com/alibaba/p3c)
- **前端**：遵循 [Vue 官方风格指南](https://vuejs.org/style-guide/)
- **提交信息**：遵循 [Conventional Commits](https://www.conventionalcommits.org/) 规范

  ```
  feat: 添加知识库成员管理功能
  fix: 修复文档解析失败时任务状态未更新的问题
  docs: 补充 API 配置说明
  refactor: 重构检索模块提升可读性
  ```

### 提交 PR 流程

1. Fork 本仓库
2. 基于 `main` 分支创建 feature 分支：`git checkout -b feature/your-feature-name`
3. 提交代码并书写规范 commit 信息
4. 推送分支并发起 Pull Request，描述清楚改动内容和测试方法
5. 等待 Code Review

### 报告 Issue

提交 Bug 报告时请包含：
- 操作系统 & JDK 版本
- 复现步骤
- 期望行为 vs 实际行为
- 相关日志或截图

---

## 📄 许可证

本项目基于 [MIT 许可证](LICENSE) 开源，可自由使用、修改与分发。

请注意遵守以下第三方依赖的许可证要求：
- [Elasticsearch](https://github.com/elastic/elasticsearch/blob/main/LICENSE.txt)（SSPL / Elastic License 2.0）
- [MinIO](https://github.com/minio/minio/blob/master/LICENSE)（AGPL-3.0，商业使用需额外授权）

---

## 🙏 致谢

本项目基于以下优秀开源项目构建：

[Spring Boot](https://spring.io/projects/spring-boot) · [Vue.js](https://vuejs.org/) · [Element Plus](https://element-plus.org/) · [MyBatis-Plus](https://baomidou.com/) · [Elasticsearch](https://www.elastic.co/) · [MinIO](https://min.io/) · [RabbitMQ](https://www.rabbitmq.com/) · [Apache PDFBox](https://pdfbox.apache.org/) · [Apache POI](https://poi.apache.org/)

感谢 [智谱 AI](https://open.bigmodel.cn/) 和 [Cohere](https://cohere.com/) 提供的 AI 模型服务。

---

## 📬 联系方式

如有问题或建议，欢迎通过以下方式联系：

- 提交 [GitHub Issue](https://github.com/freeDog-wy/rag_qa/issues)
- 邮件：wuyong@njust.edu.cn

---

<div align="center">
  <strong>如果这个项目对你有帮助，请点一个 Star ⭐ 支持一下！</strong>
</div>
