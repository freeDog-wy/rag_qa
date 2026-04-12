from typing import List, Dict
from collections import defaultdict
import json
import os
from loguru import logger
from config.settings import settings

class RecallCalculator:
    """召回率计算器"""

    def __init__(self):
        self.k_values = [1, 3, 5, 10]  # 计算top1, top3, top5, top10召回率
        self.results = defaultdict(list)
        self.error_cases = []

    def calculate(self, retrieved_docs: List[Dict], relevant_doc_ids: List[str], query_info: Dict = None) -> Dict[int, float]:
        """
        计算单个查询的召回率
        :param retrieved_docs: 检索到的文档列表
        :param relevant_doc_ids: 相关文档ID列表
        :param query_info: 查询信息，用于错误案例记录
        :return: {k: recall_score}
        """
        retrieved_ids = [doc["id"] for doc in retrieved_docs]
        relevant_set = set(relevant_doc_ids)
        recall_scores = {}

        for k in self.k_values:
            if k > len(retrieved_ids):
                # 如果检索结果不足k个，取实际长度
                top_k_ids = retrieved_ids
            else:
                top_k_ids = retrieved_ids[:k]

            hits = len(set(top_k_ids) & relevant_set)
            total_relevant = len(relevant_set)
            recall = hits / total_relevant if total_relevant > 0 else 0.0
            recall_scores[k] = recall

            # 保存结果用于全局统计
            self.results[k].append(recall)

        # 记录召回失败的案例
        if recall_scores[10] == 0 and query_info is not None:
            self.error_cases.append({
                "query": query_info.get("question", ""),
                "relevant_doc_ids": relevant_doc_ids,
                "retrieved_doc_ids": retrieved_ids[:10],
                "relevant_content": query_info.get("relevant_content", "")
            })

        return recall_scores

    def get_average_recall(self) -> Dict[int, float]:
        """计算平均召回率"""
        avg_recall = {}
        for k in self.k_values:
            if self.results[k]:
                avg_recall[k] = sum(self.results[k]) / len(self.results[k])
            else:
                avg_recall[k] = 0.0
        return avg_recall

    def save_results(self, retriever_name: str) -> None:
        """保存召回率结果"""
        avg_recall = self.get_average_recall()

        result = {
            "retriever_name": retriever_name,
            "average_recall": avg_recall,
            "total_queries": len(self.results[1]),
            "error_cases": self.error_cases
        }

        output_path = os.path.join(settings.METRICS_DIR, f"{retriever_name}_recall.json")
        with open(output_path, "w", encoding="utf-8") as f:
            json.dump(result, f, ensure_ascii=False, indent=2)

        logger.info(f"召回率结果已保存到: {output_path}")
        logger.info(f"{retriever_name} 平均召回率:")
        for k, score in avg_recall.items():
            logger.info(f"  Recall@{k}: {score:.4f}")
