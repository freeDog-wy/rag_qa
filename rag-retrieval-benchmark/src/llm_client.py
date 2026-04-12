import time
import json
import requests
from typing import List, Optional
from loguru import logger
from zhipuai import ZhipuAI
from config.settings import settings

class LLMClient:
    """智谱AI客户端封装"""

    def __init__(self):
        self.client = ZhipuAI(api_key=settings.ZHIPU_API_KEY)
        self.embedding_model = settings.EMBEDDING_MODEL
        self.llm_model = settings.LLM_MODEL
        self.max_retry = 3
        self.retry_delay = 1  # 秒

    def get_embeddings(self, texts: List[str]) -> List[List[float]]:
        """获取文本的向量嵌入"""
        for attempt in range(self.max_retry):
            try:
                response = self.client.embeddings.create(
                    model=self.embedding_model,
                    input=texts,
                    dimensions=settings.EMBEDDING_DIM
                )
                embeddings = [data.embedding for data in response.data]
                return embeddings
            except Exception as e:
                logger.warning(f"嵌入请求失败，重试 {attempt+1}/{self.max_retry}: {str(e)}")
                time.sleep(self.retry_delay * (attempt + 1))

        raise Exception(f"嵌入请求失败，已重试{self.max_retry}次")

    def get_embedding(self, text: str) -> List[float]:
        """获取单个文本的向量嵌入"""
        return self.get_embeddings([text])[0]

    def chat(self, messages: List[dict], stream: bool = False) -> Optional[str]:
        """聊天接口"""
        for attempt in range(self.max_retry):
            try:
                response = self.client.chat.completions.create(
                    model=self.llm_model,
                    messages=messages,
                    temperature=0.1,
                    stream=stream
                )
                if stream:
                    return response
                return response.choices[0].message.content
            except Exception as e:
                logger.warning(f"LLM请求失败，重试 {attempt+1}/{self.max_retry}: {str(e)}")
                time.sleep(self.retry_delay * (attempt + 1))

        logger.error(f"LLM请求失败，已重试{self.max_retry}次")
        return None

class RerankClient:
    """重排序API客户端"""

    def __init__(self):
        self.api_key = settings.RERANK_API_KEY
        self.api_url = settings.RERANK_API_URL
        self.model = settings.RERANK_MODEL
        self.max_retry = 3
        self.retry_delay = 1

    def rerank(self, query: str, documents: List[str], top_n: int = None) -> List[dict]:
        """
        对文档进行重排序
        返回: [{"index": 0, "relevance_score": 0.9, "document": "xxx"}, ...]
        """
        if top_n is None:
            top_n = settings.RERANK_TOP_N

        headers = {
            "Authorization": f"Bearer {self.api_key}",
            "Content-Type": "application/json"
        }

        payload = {
            "model": self.model,
            "query": query,
            "documents": documents,
            "top_n": top_n,
            "return_documents": True
        }

        for attempt in range(self.max_retry):
            try:
                response = requests.post(
                    self.api_url,
                    headers=headers,
                    json=payload,
                    timeout=30
                )
                response.raise_for_status()
                # logger.info(f"重排序结果：{response.text}")
                result = response.json()
                return result.get("results", [])
            except Exception as e:
                logger.warning(f"重排序请求失败，重试 {attempt+1}/{self.max_retry}: {str(e)}")
                time.sleep(self.retry_delay * (attempt + 1))

        logger.error(f"重排序请求失败，已重试{self.max_retry}次，返回原始顺序")
        # 降级返回原始顺序
        return [
            {"index": i, "relevance_score": 1.0 - (i / len(documents)), "document": doc}
            for i, doc in enumerate(documents[:top_n])
        ]

# 全局实例
llm_client = LLMClient()
rerank_client = RerankClient()
