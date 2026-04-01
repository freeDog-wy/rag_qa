# 星汉科技开放平台 API 接口文档 v3.2

> 基础地址：`https://api.xinhan.com/open/v3`  
> 文档负责人：接口平台组  
> 鉴权方式：Bearer Token（在 `Authorization` 头中传递）

---

## 一、鉴权说明

### 1.1 获取 AccessToken

**接口**：`POST /auth/token`

**请求参数**：
```json
{
  "appId": "XH-APP-20240001",
  "appSecret": "your_app_secret",
  "grantType": "client_credentials"
}
```

**响应**：
```json
{
  "code": "0",
  "data": {
    "accessToken": "eyJhbGci...",
    "expiresIn": 7200,
    "tokenType": "Bearer"
  },
  "traceId": "TRC-20241120-abc123"
}
```

---

## 二、天穹调度平台 API

### 2.1 查询任务列表

**接口**：`GET /tianqiong/jobs`

**Query 参数**：
| 参数名 | 类型 | 必填 | 说明 |
|-------|------|------|------|
| groupName | string | 否 | 任务组名称 |
| status | int | 否 | 状态：0-禁用，1-启用 |
| pageNo | int | 是 | 页码，从 1 开始 |
| pageSize | int | 是 | 每页数量，最大 100 |

**响应示例**：
```json
{
  "code": "0",
  "data": {
    "total": 42,
    "list": [
      {
        "jobId": "TQ-JOB-20240011",
        "jobName": "daily_finance_report",
        "groupName": "finance_jobs",
        "cronExpr": "0 0 2 * * ?",
        "status": 1,
        "lastRunTime": "2024-11-20 02:00:01",
        "nextRunTime": "2024-11-21 02:00:00"
      }
    ]
  }
}
```

### 2.2 手动触发任务

**接口**：`POST /tianqiong/jobs/{jobId}/trigger`

**Path 参数**：
- `jobId`：任务ID，格式 `TQ-JOB-XXXXXXXX`

**请求体**：
```json
{
  "operator": "赵建国",
  "remark": "月末手动补跑"
}
```

**错误码**：
- `TQ_JOB_001`：任务不存在
- `TQ_TRIGGER_001`：触发频率过高

### 2.3 修改任务配置

**接口**：`PUT /tianqiong/jobs/{jobId}`

**注意**：仅 `TQ-ADMIN` 角色有权限调用此接口。

---

## 三、鲲鹏交付系统 API

### 3.1 创建工单

**接口**：`POST /kunpeng/workorders`

**请求参数**：
```json
{
  "woType": "WO-BUG",
  "title": "鲲鹏交付系统登录页面样式异常",
  "description": "在 Chrome 114 版本下，登录页按钮错位",
  "priority": "P2",
  "assignee": "刘晓梅",
  "relatedPhase": "KP-PH05",
  "attachments": ["file_id_001", "file_id_002"]
}
```

**响应**：
```json
{
  "code": "0",
  "data": {
    "woId": "WO-20241120-00321",
    "status": "PENDING",
    "createTime": "2024-11-20 10:30:00"
  }
}
```

### 3.2 工单状态流转

**接口**：`PATCH /kunpeng/workorders/{woId}/status`

**允许的状态流转**：
```
PENDING → IN_PROGRESS → REVIEWING → RESOLVED → CLOSED
                       ↓
                    REJECTED → IN_PROGRESS
```

**请求体**：
```json
{
  "targetStatus": "IN_PROGRESS",
  "operator": "刘晓梅",
  "comment": "已接单，开始处理"
}
```

**错误码**：
- `KP_ORDER_002`：状态流转非法

### 3.3 查询交付阶段进度

**接口**：`GET /kunpeng/projects/{projectId}/phases`

**响应**：
```json
{
  "code": "0",
  "data": [
    { "phaseCode": "KP-PH01", "phaseName": "需求评审", "status": "COMPLETED", "completedAt": "2024-10-01" },
    { "phaseCode": "KP-PH02", "phaseName": "合同签订", "status": "COMPLETED", "completedAt": "2024-10-08" },
    { "phaseCode": "KP-PH03", "phaseName": "项目立项", "status": "IN_PROGRESS", "completedAt": null }
  ]
}
```

---

## 四、凤鸣数据中台 API

### 4.1 数据查询接口

**接口**：`POST /fengming/query`

**请求体**：
```json
{
  "domain": "DM-ORDER",
  "tableName": "dwd_order_detail_di",
  "partition": "2024-11-20",
  "filters": [
    { "field": "status", "op": "eq", "value": "PAID" }
  ],
  "fields": ["order_id", "user_id", "amount", "create_time"],
  "limit": 1000
}
```

**注意**：
- `domain` 字段需与申请权限的数据域一致
- 单次查询最多返回 10 万行，超出返回 `FM_DATA_003`
- 查询 `DM-FINANCE` 域需要额外的财务数据权限申请

### 4.2 数据同步任务提交

**接口**：`POST /fengming/sync-jobs`

**请求体**：
```json
{
  "sourceType": "MYSQL",
  "sourceConfig": {
    "host": "db-biz.xinhan.internal",
    "database": "order_db",
    "table": "t_order"
  },
  "targetDomain": "DM-ORDER",
  "syncMode": "INCREMENTAL",
  "incrementalField": "update_time",
  "schedule": "0 30 1 * * ?"
}
```

---

## 五、玄武审计 API

### 5.1 查询审计日志

**接口**：`GET /xuanwu/audit-logs`

**Query 参数**：
| 参数名 | 类型 | 必填 | 说明 |
|-------|------|------|------|
| eventType | string | 否 | 事件类型，如 `AUDIT-DATA-EXPORT` |
| operator | string | 否 | 操作人姓名或工号 |
| startDate | string | 是 | 开始日期 yyyy-MM-dd |
| endDate | string | 是 | 结束日期 yyyy-MM-dd（范围不超过90天）|
| pageNo | int | 是 | 页码 |
| pageSize | int | 是 | 每页数量，最大 500 |

**错误码**：
- `XW_QUERY_001`：查询时间范围超限（超过 90 天）
- `XW_QUERY_002`：无权查询他人日志

---

## 六、通用响应格式

所有接口响应统一格式：
```json
{
  "code": "0",        // "0" 表示成功，其他为错误码
  "msg": "success",   // 错误时为错误描述
  "data": {},         // 业务数据
  "traceId": "TRC-YYYYMMDD-xxxxxx"  // 用于问题追踪
}
```

## 七、限流规则

| 接口类型 | 默认限制 | 超限错误码 |
|---------|---------|-----------|
| 查询类接口 | 200次/分钟 | CMN_RATE_001 |
| 写入类接口 | 100次/分钟 | CMN_RATE_001 |
| 触发类接口 | 20次/分钟 | CMN_RATE_001 |
| 数据导出接口 | 10次/小时 | CMN_RATE_001 |

如需提升限额，提交 `WO-FEAT` 工单，注明业务场景和预期 QPS。
