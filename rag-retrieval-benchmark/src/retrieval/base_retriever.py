from abc import ABC, abstractmethod
from typing import List, Dict
from src.knowledge_base import KnowledgeBase
from src.llm_client import llm_client

class BaseRetriever(ABC):
    """检索器基类"""

    def __init__(self, kb: KnowledgeBase):
        self.kb = kb
        self.llm_client = llm_client

    @abstractmethod
    def retrieve(self, query: str, top_n: int = None) -> List[Dict]:
        """
        检索相关文档
        :param query: 用户查询
        :param top_n: 返回结果数量
        :return: 检索结果列表，每个结果包含id, content, score等字段
        """
        pass

    def name(self) -> str:
        """返回检索器名称"""
        return self.__class__.__name__
