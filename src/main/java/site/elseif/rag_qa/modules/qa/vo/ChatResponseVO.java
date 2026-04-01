package site.elseif.rag_qa.modules.qa.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import site.elseif.rag_qa.modules.retrieval.vo.RetrievalResultVO;
import java.util.List;

/**
 * 聊天回答VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponseVO {

    /**
     * 任务ID，用于中断流式响应
     */
    private String taskId;

    /**
     * 回答内容
     */
    private String content;

    /**
     * 引用来源
     */
    private List<RetrievalResultVO> references;

    /**
     * 是否结束
     */
    private Boolean finished = false;
}
