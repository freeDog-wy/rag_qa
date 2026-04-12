import os
from dotenv import load_dotenv
from pydantic_settings import BaseSettings

load_dotenv()

class Settings(BaseSettings):
    # 项目配置
    PROJECT_NAME: str = "RAG Retrieval Benchmark"
    PROJECT_ROOT: str = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

    # 智谱AI配置
    ZHIPU_API_KEY: str = os.getenv("ZHIPU_API_KEY", "")
    EMBEDDING_MODEL: str = "embedding-3"
    EMBEDDING_DIM: int = 1024
    LLM_MODEL: str = "glm-4.5-air"

    # Elasticsearch配置
    ES_HOST: str = os.getenv("ES_HOST", "http://localhost:9200")
    ES_USER: str = os.getenv("ES_USER", "elastic")
    ES_PASSWORD: str = os.getenv("ES_PASSWORD", "")
    ES_INDEX: str = "medical_document_chunk"

    # 重排序API配置
    RERANK_API_KEY: str = os.getenv("RERANK_API_KEY", "")
    RERANK_API_URL: str = os.getenv("RERANK_API_URL", "https://www.dmxapi.cn/v1/rerank")
    RERANK_MODEL: str = os.getenv("RERANK_MODEL", "bge-reranker-v2-m3")

    # 检索配置（与生产系统一致）
    VECTOR_TOP_N: int = 20
    KEYWORD_TOP_N: int = 20
    RRF_K: int = 60
    RERANK_TOP_N: int = 10
    MIN_SCORE: float = 0.5

    # 文档分块配置
    CHUNK_SIZE: int = 512
    CHUNK_OVERLAP: int = 50

    # 测试配置
    TEST_CASE_COUNT: int = 1000
    RANDOM_SEED: int = 42

    # 路径配置
    DATA_DIR: str = os.path.join(PROJECT_ROOT, "data")
    RAW_DATA_DIR: str = os.path.join(DATA_DIR, "raw")
    PROCESSED_DATA_DIR: str = os.path.join(DATA_DIR, "processed")
    KB_DOCS_PATH: str = os.path.join(DATA_DIR, "kb_docs.json")
    RESULTS_DIR: str = os.path.join(PROJECT_ROOT, "results")
    METRICS_DIR: str = os.path.join(RESULTS_DIR, "metrics")
    REPORTS_DIR: str = os.path.join(RESULTS_DIR, "reports")

    class Config:
        case_sensitive = True

settings = Settings()

# 确保目录存在
os.makedirs(settings.RAW_DATA_DIR, exist_ok=True)
os.makedirs(settings.PROCESSED_DATA_DIR, exist_ok=True)
os.makedirs(settings.METRICS_DIR, exist_ok=True)
os.makedirs(settings.REPORTS_DIR, exist_ok=True)
