-- 创建数据库
CREATE DATABASE IF NOT EXISTS rag_qa DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE rag_qa;

-- 1. 用户表
CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT PRIMARY KEY COMMENT '主键ID',
    username VARCHAR(64) NOT NULL UNIQUE COMMENT '用户名',
    password VARCHAR(128) NOT NULL COMMENT '密码',
    nickname VARCHAR(64) COMMENT '昵称',
    email VARCHAR(128) UNIQUE COMMENT '邮箱',
    phone VARCHAR(32) UNIQUE COMMENT '手机号',
    avatar VARCHAR(255) COMMENT '头像',
    status TINYINT DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    INDEX idx_username(username),
    INDEX idx_email(email),
    INDEX idx_phone(phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- 2. 角色表
CREATE TABLE IF NOT EXISTS sys_role (
    id BIGINT PRIMARY KEY COMMENT '主键ID',
    name VARCHAR(64) NOT NULL COMMENT '角色名称',
    code VARCHAR(64) NOT NULL UNIQUE COMMENT '角色标识',
    description VARCHAR(255) COMMENT '描述',
    status TINYINT DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    INDEX idx_code(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色表';

-- 3. 权限表
CREATE TABLE IF NOT EXISTS sys_permission (
    id BIGINT PRIMARY KEY COMMENT '主键ID',
    name VARCHAR(64) NOT NULL COMMENT '权限名称',
    code VARCHAR(64) NOT NULL UNIQUE COMMENT '权限标识',
    type TINYINT COMMENT '类型：1-菜单，2-按钮，3-接口',
    parent_id BIGINT DEFAULT 0 COMMENT '父级ID',
    path VARCHAR(255) COMMENT '路径',
    sort INT DEFAULT 0 COMMENT '排序',
    status TINYINT DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    INDEX idx_parent_id(parent_id),
    INDEX idx_code(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='权限表';

-- 4. 用户角色关联表
CREATE TABLE IF NOT EXISTS sys_user_role (
    id BIGINT PRIMARY KEY COMMENT '主键ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    UNIQUE KEY uk_user_role(user_id, role_id),
    INDEX idx_user_id(user_id),
    INDEX idx_role_id(role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户角色关联表';

-- 5. 角色权限关联表
CREATE TABLE IF NOT EXISTS sys_role_permission (
    id BIGINT PRIMARY KEY COMMENT '主键ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    permission_id BIGINT NOT NULL COMMENT '权限ID',
    UNIQUE KEY uk_role_permission(role_id, permission_id),
    INDEX idx_role_id(role_id),
    INDEX idx_permission_id(permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色权限关联表';

-- 6. 知识库表
CREATE TABLE IF NOT EXISTS knowledge_base (
    id BIGINT PRIMARY KEY COMMENT '主键ID',
    name VARCHAR(128) NOT NULL COMMENT '知识库名称',
    description TEXT COMMENT '知识库描述',
    icon VARCHAR(255) COMMENT '图标',
    is_public TINYINT DEFAULT 0 COMMENT '是否公开：0-私有，1-公开',
    owner_id BIGINT NOT NULL COMMENT '所有者ID',
    status TINYINT DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
    embedding_model VARCHAR(64) DEFAULT 'cohere' COMMENT '向量模型',
    retrieve_top_n INT DEFAULT 10 COMMENT '检索Top N',
    rerank_top_n INT DEFAULT 5 COMMENT '重排序Top N',
    min_score DOUBLE DEFAULT 0.5 COMMENT '最小相关度分数',
    enable_rerank TINYINT DEFAULT 1 COMMENT '是否启用重排序：0-禁用，1-启用',
    llm_model VARCHAR(64) DEFAULT 'glm-4' COMMENT 'LLM模型',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    INDEX idx_owner_id(owner_id),
    INDEX idx_is_public(is_public)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库表';

-- 7. 知识库成员表
CREATE TABLE IF NOT EXISTS knowledge_base_member (
    id BIGINT PRIMARY KEY COMMENT '主键ID',
    knowledge_base_id BIGINT NOT NULL COMMENT '知识库ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role TINYINT DEFAULT 4 COMMENT '角色：1-所有者，2-管理员，3-编辑者，4-查看者',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    UNIQUE KEY uk_kb_user(knowledge_base_id, user_id),
    INDEX idx_knowledge_base_id(knowledge_base_id),
    INDEX idx_user_id(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库成员表';

-- 8. 文档表
CREATE TABLE IF NOT EXISTS document (
    id BIGINT PRIMARY KEY COMMENT '主键ID',
    knowledge_base_id BIGINT NOT NULL COMMENT '知识库ID',
    name VARCHAR(255) NOT NULL COMMENT '文档名称',
    original_name VARCHAR(255) NOT NULL COMMENT '文档原始名称',
    file_type VARCHAR(32) NOT NULL COMMENT '文件类型',
    file_size BIGINT NOT NULL COMMENT '文件大小（字节）',
    filePath VARCHAR(255) NOT NULL COMMENT '文件存储路径',
    status TINYINT DEFAULT 0 COMMENT '状态：0-待处理，1-处理中，2-处理完成，3-处理失败',
    error_msg TEXT COMMENT '处理失败原因',
    chunk_count INT DEFAULT 0 COMMENT '分片数量',
    tags VARCHAR(255) COMMENT '标签，逗号分隔',
    description TEXT COMMENT '描述',
    create_by BIGINT NOT NULL COMMENT '上传用户ID',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    INDEX idx_knowledge_base_id(knowledge_base_id),
    INDEX idx_create_by(create_by),
    INDEX idx_status(status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文档表';

-- 9. 文档分片表
CREATE TABLE IF NOT EXISTS document_chunk (
    id BIGINT PRIMARY KEY COMMENT '主键ID',
    document_id BIGINT NOT NULL COMMENT '文档ID',
    knowledge_base_id BIGINT NOT NULL COMMENT '知识库ID',
    chunk_index INT NOT NULL COMMENT '分片序号',
    content TEXT NOT NULL COMMENT '分片内容',
    start_pos INT NOT NULL COMMENT '分片起始位置',
    end_pos INT NOT NULL COMMENT '分片结束位置',
    vector TEXT COMMENT '向量数据，JSON格式存储',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_document_id(document_id),
    INDEX idx_knowledge_base_id(knowledge_base_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文档分片表';



-- 10. 会话表
CREATE TABLE IF NOT EXISTS chat_session (
    id BIGINT PRIMARY KEY COMMENT '主键ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    knowledge_base_id BIGINT NOT NULL COMMENT '知识库ID',
    title VARCHAR(255) NOT NULL COMMENT '会话标题（自动取第一个问题的前20字）',
    model VARCHAR(64) DEFAULT 'glm-4' COMMENT '使用的模型',
    is_active TINYINT DEFAULT 1 COMMENT '是否活跃：0-已结束，1-进行中',
    last_message_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '最后消息时间',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    INDEX idx_user_id(user_id),
    INDEX idx_knowledge_base_id(knowledge_base_id),
    INDEX idx_last_message_time(last_message_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='会话表';

-- 11. 聊天消息表
CREATE TABLE IF NOT EXISTS chat_message (
    id BIGINT PRIMARY KEY COMMENT '主键ID',
    session_id BIGINT NOT NULL COMMENT '会话ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role VARCHAR(32) NOT NULL COMMENT '角色：user-用户，assistant-助手',
    content TEXT NOT NULL COMMENT '消息内容',
    doc_references TEXT COMMENT '引用的参考资料（JSON格式存储）',
    model VARCHAR(64) COMMENT '使用的模型',
    prompt_tokens INT DEFAULT 0 COMMENT '提示词Token数',
    completion_tokens INT DEFAULT 0 COMMENT '补全Token数',
    total_tokens INT DEFAULT 0 COMMENT '总Token数',
    latency BIGINT DEFAULT 0 COMMENT '响应耗时（毫秒）',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_session_id(session_id),
    INDEX idx_user_id(user_id),
    INDEX idx_create_time(create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='聊天消息表';

-- 初始化默认数据
-- 插入默认管理员用户（密码：123456，BCrypt加密）
-- INSERT INTO sys_user (id, username, password, nickname, status) VALUES
-- (1, 'admin', '$2a$10$e6T2z8l3X7w9Y0a1b2C3D4E5F6G7H8I9J0K1L2M3N4O5P6Q7R8S9T0', '管理员', 1);

-- 插入默认角色
INSERT INTO sys_role (id, name, code, description) VALUES
(1, '超级管理员', 'admin', '系统超级管理员，拥有所有权限'),
(2, '普通用户', 'user', '普通注册用户');

-- 插入用户角色关联
-- INSERT INTO sys_user_role (id, user_id, role_id) VALUES (1, 1, 1);



