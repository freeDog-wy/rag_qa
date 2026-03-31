package site.elseif.rag_qa.modules.knowledge.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 知识库成员实体类
 */
@Data
@TableName("knowledge_base_member")
public class KnowledgeBaseMember {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 知识库ID
     */
    private Long knowledgeBaseId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 角色：1-所有者，2-管理员，3-编辑者，4-查看者
     */
    private Integer role;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 逻辑删除
     */
    private Integer deleted;
}
