from typing import List, Dict
from config.settings import settings
from .base_retriever import BaseRetriever

class VectorRetriever(BaseRetriever):
    """纯向量检索器"""

    def retrieve(self, query: str, top_n: int = None) -> List[Dict]:
        if top_n is None:
            top_n = settings.VECTOR_TOP_N

        # 获取查询向量
        query_vector = self.llm_client.get_embedding(query)

        # 执行向量检索
        results = self.kb.search_by_vector(query_vector, top_n=top_n)

        return results
