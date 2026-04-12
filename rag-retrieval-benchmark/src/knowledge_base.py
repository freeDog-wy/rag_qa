import json
from typing import List, Dict
from elasticsearch import Elasticsearch
from loguru import logger
from tqdm import tqdm
from config.settings import settings
from src.llm_client import llm_client

class KnowledgeBase:
    """知识库管理类"""

    def __init__(self):
        # ES 8.x 兼容性配置
        self.es = Elasticsearch(
            settings.ES_HOST,
            basic_auth=(settings.ES_USER, settings.ES_PASSWORD),
            verify_certs=False,  # 禁用证书验证
            ssl_show_warn=False,  # 关闭SSL警告
            request_timeout=30
        )
        self.index_name = settings.ES_INDEX
        self.batch_size = 32  # 批量处理大小

        # 检查ES连接
        try:
            if not self.es.ping():
                raise Exception("ES ping失败")
            logger.info("Elasticsearch连接成功")
            # 打印ES版本信息
            es_info = self.es.info()
            logger.info(f"ES版本: {es_info['version']['number']}")
        except Exception as e:
            raise Exception(f"Elasticsearch连接失败，请检查配置: \n"
                          f"Host: {settings.ES_HOST}\n"
                          f"User: {settings.ES_USER}\n"
                          f"Password: {settings.ES_PASSWORD}\n"
                          f"错误详情: {str(e)}")

    def create_index(self, recreate: bool = False) -> None:
        """创建Elasticsearch索引"""
        if self.es.indices.exists(index=self.index_name):
            if recreate:
                logger.info(f"删除已存在的索引: {self.index_name}")
                self.es.indices.delete(index=self.index_name)
            else:
                logger.info(f"索引已存在: {self.index_name}")
                return

        # 索引映射，与生产系统一致
        mappings = {
            "properties": {
                "id": {"type": "keyword"},
                "content": {"type": "text", "analyzer": "ik_smart"},  # 使用中文分词
                "title": {"type": "text", "analyzer": "ik_smart"},
                "source": {"type": "keyword"},
                "split": {"type": "keyword"},
                "content_vector": {
                    "type": "dense_vector",
                    "dims": settings.EMBEDDING_DIM,
                    "index": True,
                    "similarity": "cosine"
                }
            }
        }

        # 创建索引
        self.es.indices.create(
            index=self.index_name,
            mappings=mappings,
            settings={
                "number_of_shards": 1,
                "number_of_replicas": 0
            }
        )
        logger.info(f"索引创建成功: {self.index_name}")

    def batch_add_documents(self, docs: List[Dict]) -> None:
        """批量添加文档到知识库"""
        logger.info(f"开始批量添加文档，共 {len(docs)} 条")

        for i in tqdm(range(0, len(docs), self.batch_size), desc="索引文档"):
            batch = docs[i:i+self.batch_size]

            # 批量获取向量
            contents = [doc["content"] for doc in batch]
            try:
                embeddings = llm_client.get_embeddings(contents)
            except Exception as e:
                logger.error(f"批量获取向量失败: {str(e)}")
                continue

            # 构建批量请求
            operations = []
            for doc, embedding in zip(batch, embeddings):
                operations.append({"index": {"_index": self.index_name, "_id": doc["id"]}})
                operations.append({
                    "id": doc["id"],
                    "content": doc["content"],
                    "title": doc["title"],
                    "source": doc["source"],
                    "split": doc["split"],
                    "content_vector": embedding
                })

            # 执行批量插入
            response = self.es.bulk(operations=operations, refresh=True)

            if response["errors"]:
                logger.error(f"批量插入存在错误: {response['errors']}")

        logger.info(f"文档索引完成，共处理 {len(docs)} 条")

    def search_by_vector(self, query_vector: List[float], top_n: int = None) -> List[Dict]:
        """向量检索"""
        if top_n is None:
            top_n = settings.VECTOR_TOP_N

        # ES 8.x KNN查询语法（knn参数在顶层，不在query里）
        knn = {
            "field": "content_vector",
            "query_vector": query_vector,
            "k": top_n,
            "num_candidates": top_n * 2
        }

        response = self.es.search(
            index=self.index_name,
            knn=knn,
            _source=["id", "content", "title", "source"],
            size=top_n
        )
        results = []
        for hit in response["hits"]["hits"]:
            results.append({
                "id": hit["_source"]["id"],
                "content": hit["_source"]["content"],
                "title": hit["_source"]["title"],
                "source": hit["_source"]["source"],
                "score": hit["_score"]
            })
        return results

    def search_by_keyword(self, query_text: str, top_n: int = None) -> List[Dict]:
        """关键词检索"""
        if top_n is None:
            top_n = settings.KEYWORD_TOP_N

        query = {
            "match": {
                "content": {
                    "query": query_text,
                    "operator": "or"
                }
            }
        }

        response = self.es.search(index=self.index_name, query=query, size=top_n)
        results = []
        for hit in response["hits"]["hits"]:
            results.append({
                "id": hit["_source"]["id"],
                "content": hit["_source"]["content"],
                "title": hit["_source"]["title"],
                "source": hit["_source"]["source"],
                "score": hit["_score"]
            })
        return results

    def get_doc_by_id(self, doc_id: str) -> Dict:
        """根据ID获取文档"""
        try:
            response = self.es.get(index=self.index_name, id=doc_id)
            return {
                "id": response["_source"]["id"],
                "content": response["_source"]["content"],
                "title": response["_source"]["title"],
                "source": response["_source"]["source"]
            }
        except Exception as e:
            logger.warning(f"获取文档失败 {doc_id}: {str(e)}")
            return None

    def build_from_docs(self, docs: List[Dict], recreate_index: bool = False) -> None:
        """从文档列表构建知识库"""
        self.create_index(recreate=recreate_index)
        self.batch_add_documents(docs)
        logger.info("知识库构建完成")

if __name__ == "__main__":
    # 测试知识库构建
    from src.data_loader import MedicalDataLoader

    loader = MedicalDataLoader()
    kb_docs, test_queries = loader.load_processed_data()

    kb = KnowledgeBase()
    kb.build_from_docs(kb_docs[:100], recreate_index=True)  # 测试用100条文档

    # 测试检索
    test_query = "感冒了怎么办？"
    query_vector = llm_client.get_embedding(test_query)
    vector_results = kb.search_by_vector(query_vector, top_n=3)
    print("向量检索结果:")
    for res in vector_results:
        print(f"ID: {res['id']}, 分数: {res['score']:.4f}, 内容: {res['content'][:50]}...")

    keyword_results = kb.search_by_keyword(test_query, top_n=3)
    print("\n关键词检索结果:")
    for res in keyword_results:
        print(f"ID: {res['id']}, 分数: {res['score']:.4f}, 内容: {res['content'][:50]}...")
