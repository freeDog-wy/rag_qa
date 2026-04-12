from typing import List, Dict
import json
import os
from loguru import logger
from config.settings import settings
from src.llm_client import llm_client

class AccuracyCalculator:
    """端到端准确率计算器，使用LLM-as-Judge判断回答正确性"""

    def __init__(self):
        self.results = []
        self.error_cases = []
        self.judge_prompt = """
你是一个医疗问答评估专家，请判断AI助手的回答是否与标准答案在核心信息上一致。

问题：{question}
标准答案：{standard_answer}
AI回答：{ai_answer}

请根据以下标准进行判断：
1. 回答内容与标准答案核心信息完全一致 → 输出"正确"
2. 回答包含核心信息但有部分补充，不影响正确性 → 输出"正确"
3. 回答遗漏核心信息或存在事实错误 → 输出"错误"
4. 回答与问题或标准答案完全无关 → 输出"错误"

只需要输出"正确"或"错误"，不需要其他解释。
"""

    def _build_prompt(self, question: str, context: str) -> str:
        """构建QA提示词"""
        return f"""
请基于以下参考资料回答用户的问题：

参考资料：
{context}

用户问题：{question}

请直接回答问题，不要添加多余的解释。
"""

    def generate_answer(self, query: str, retrieved_docs: List[Dict]) -> str:
        """基于检索到的文档生成回答"""
        if not retrieved_docs:
            return "抱歉，没有找到相关的参考资料。"

        # 拼接参考资料
        context = "\n".join([f"[{i+1}] {doc['content']}" for i, doc in enumerate(retrieved_docs)])

        # 构建提示词
        prompt = self._build_prompt(query, context)

        # 调用LLM生成回答
        messages = [
            {"role": "system", "content": "你是一个专业的医疗问答助手，基于提供的参考资料准确回答用户问题。"},
            {"role": "user", "content": prompt}
        ]

        answer = llm_client.chat(messages)
        return answer if answer else ""

    def judge_answer(self, question: str, standard_answer: str, ai_answer: str) -> bool:
        """判断AI回答是否正确"""
        if not ai_answer:
            return False

        # 构建评判提示词
        prompt = self.judge_prompt.format(
            question=question,
            standard_answer=standard_answer,
            ai_answer=ai_answer
        )

        messages = [
            {"role": "user", "content": prompt}
        ]

        result = llm_client.chat(messages)
        if not result:
            return False

        return "正确" in result.strip()

    def calculate(self, query: str, standard_answer: str, retrieved_docs: List[Dict], query_info: Dict = None) -> bool:
        """
        计算单个查询的准确率
        :param query: 用户问题
        :param standard_answer: 标准答案
        :param retrieved_docs: 检索到的文档
        :param query_info: 查询信息
        :return: 是否正确
        """
        # 生成回答
        ai_answer = self.generate_answer(query, retrieved_docs)

        # 判断正确性
        is_correct = self.judge_answer(query, standard_answer, ai_answer)

        # 保存结果
        self.results.append(is_correct)

        # 记录错误案例
        if not is_correct:
            self.error_cases.append({
                "query": query,
                "standard_answer": standard_answer,
                "ai_answer": ai_answer,
                "retrieved_docs": [{"id": doc["id"], "content": doc["content"][:200]} for doc in retrieved_docs]
            })

        return is_correct

    def get_accuracy(self) -> float:
        """获取平均准确率"""
        if not self.results:
            return 0.0
        return sum(self.results) / len(self.results)

    def save_results(self, retriever_name: str) -> None:
        """保存准确率结果"""
        accuracy = self.get_accuracy()

        result = {
            "retriever_name": retriever_name,
            "accuracy": accuracy,
            "total_queries": len(self.results),
            "correct_count": sum(self.results),
            "error_cases": self.error_cases
        }

        output_path = os.path.join(settings.METRICS_DIR, f"{retriever_name}_accuracy.json")
        with open(output_path, "w", encoding="utf-8") as f:
            json.dump(result, f, ensure_ascii=False, indent=2)

        logger.info(f"准确率结果已保存到: {output_path}")
        logger.info(f"{retriever_name} 端到端准确率: {accuracy:.4f} ({sum(self.results)}/{len(self.results)})")
