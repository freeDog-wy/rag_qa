package site.elseif.rag_qa.modules.qa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import site.elseif.rag_qa.modules.qa.domain.ChatSession;

/**
 * 会话Mapper
 */
@Mapper
public interface ChatSessionMapper extends BaseMapper<ChatSession> {

}