package site.elseif.rag_qa.modules.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import site.elseif.rag_qa.modules.knowledge.domain.KnowledgeBaseMember;

/**
 * 知识库成员Mapper
 */
@Mapper
public interface KnowledgeBaseMemberMapper extends BaseMapper<KnowledgeBaseMember> {

}
