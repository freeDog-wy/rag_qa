from typing import List, Dict
from config.settings import settings
from .hybrid_retriever import HybridRetriever
from src.llm_client import rerank_client

class RerankRetriever(HybridRetriever):
    """混合检索 + 重排序检索器"""

    def retrieve(self, query: str, top_n: int = None) -> List[Dict]:
        if top_n is None:
            top_n = settings.RERANK_TOP_N

        # 1. 先执行混合检索获取候选集
        hybrid_results = super().retrieve(query, top_n=settings.VECTOR_TOP_N)  # 多返回一些结果供重排序

        if not hybrid_results:
            return []

        # 2. 提取文档内容用于重排序
        documents = [doc["content"] for doc in hybrid_results]

        # 3. 调用重排序API
        rerank_results = rerank_client.rerank(query, documents, top_n=len(hybrid_results))

        # 4. 重构结果
        final_results = []
        for rerank_item in rerank_results:
            original_idx = rerank_item["index"]
            original_doc = hybrid_results[original_idx]
            final_results.append({
                **original_doc,
                "rerank_score": rerank_item["relevance_score"],
                "score": rerank_item["relevance_score"]  # 使用重排序分数作为最终分数
            })

        # 1. 先打印混合检索结果的ID
        # print("混合检索返回ID：", [doc["id"] for doc in hybrid_results])
        # 2. 打印重排序结果
        # print("重排序结果：", rerank_results)
        # 3. 打印最终返回的ID
        # print("重排序后返回ID：", [doc["id"] for doc in final_results[:top_n]])

        # 返回Top-N结果
        return final_results[:top_n]
