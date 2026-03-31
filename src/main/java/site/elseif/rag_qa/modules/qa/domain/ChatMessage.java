package site.elseif.rag_qa.modules.qa.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 聊天消息实体类
 */
@Data
@TableName("chat_message")
public class ChatMessage {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 会话ID
     */
    private Long sessionId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 角色：user-用户，assistant-助手
     */
    private String role;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 引用的参考资料（JSON格式存储）
     */
    private String docReferences;

    /**
     * 使用的模型
     */
    private String model;

    /**
     * 提示词Token数
     */
    private Integer promptTokens;

    /**
     * 补全Token数
     */
    private Integer completionTokens;

    /**
     * 总Token数
     */
    private Integer totalTokens;

    /**
     * 响应耗时（毫秒）
     */
    private Long latency;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}