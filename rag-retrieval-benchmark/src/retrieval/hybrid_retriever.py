from typing import List, Dict
from config.settings import settings
from .base_retriever import BaseRetriever

class HybridRetriever(BaseRetriever):
    """混合检索器：向量检索 + 关键词检索 + RRF融合"""

    def retrieve(self, query: str, top_n: int = None) -> List[Dict]:
        if top_n is None:
            top_n = settings.VECTOR_TOP_N  # 默认返回向量检索相同数量

        # 1. 执行向量检索
        query_vector = self.llm_client.get_embedding(query)
        vector_results = self.kb.search_by_vector(query_vector, top_n=settings.VECTOR_TOP_N)

        # 2. 执行关键词检索
        keyword_results = self.kb.search_by_keyword(query, top_n=settings.KEYWORD_TOP_N)

        # 3. RRF融合（与Java版算法完全一致）
        fused_results = self._rrf_fuse(vector_results, keyword_results, rrf_k=settings.RRF_K)

        # 返回Top-N结果
        return fused_results[:top_n]

    def _rrf_fuse(self, vector_results: List[Dict], keyword_results: List[Dict], rrf_k: int = 60) -> List[Dict]:
        """
        RRF (Reciprocal Rank Fusion) 融合算法
        公式: score = 1 / (k + rank + 1)
        """
        doc_scores = {}
        doc_info = {}  # 保存文档内容等信息

        # 处理向量检索结果
        for rank, doc in enumerate(vector_results):
            doc_id = doc["id"]
            score = 1.0 / (rrf_k + rank + 1)
            doc_scores[doc_id] = doc_scores.get(doc_id, 0) + score
            doc_info[doc_id] = doc

        # 处理关键词检索结果
        for rank, doc in enumerate(keyword_results):
            doc_id = doc["id"]
            score = 1.0 / (rrf_k + rank + 1)
            doc_scores[doc_id] = doc_scores.get(doc_id, 0) + score
            if doc_id not in doc_info:
                doc_info[doc_id] = doc

        # 按融合分数排序
        sorted_doc_ids = sorted(doc_scores.items(), key=lambda x: x[1], reverse=True)

        # 构建最终结果
        fused_results = []
        for doc_id, score in sorted_doc_ids:
            doc = doc_info[doc_id].copy()
            doc["score"] = score  # 替换为融合后的分数
            fused_results.append(doc)

        return fused_results
