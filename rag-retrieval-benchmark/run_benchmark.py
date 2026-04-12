#!/usr/bin/env python3
import click
import time
from datetime import datetime
from loguru import logger
from tqdm import tqdm

from config.settings import settings
from src.data_loader import MedicalDataLoader
from src.knowledge_base import KnowledgeBase
from src.retrieval import VectorRetriever, HybridRetriever, RerankRetriever
from src.evaluation import RecallCalculator, AccuracyCalculator
from src.report_generator import ReportGenerator

@click.command()
@click.option("--rebuild-kb", is_flag=True, default=False, help="是否重建知识库")
@click.option("--skip-accuracy", is_flag=True, default=False, help="是否跳过准确率测试（节省token）")
def main(rebuild_kb: bool, skip_accuracy: bool):
    """RAG检索方案对比测试主程序"""
    start_time = time.time()
    test_time = datetime.now().strftime("%Y-%m-%d %H:%M:%S")

    logger.info("=" * 60)
    logger.info("RAG检索方案对比测试开始")
    logger.info(f"测试时间: {test_time}")
    logger.info(f"测试用例数: {settings.TEST_CASE_COUNT}")
    logger.info("=" * 60)

    # 1. 加载并处理数据
    logger.info("\n[1/5] 加载数据集")
    loader = MedicalDataLoader()
    kb_docs, test_queries = loader.load_processed_data()
    logger.info(f"知识库文档数: {len(kb_docs)}, 测试用例数: {len(test_queries)}")

    # 2. 构建知识库
    logger.info("\n[2/5] 构建知识库")
    kb = KnowledgeBase()
    if rebuild_kb or not kb.es.indices.exists(index=settings.ES_INDEX):
        kb.build_from_docs(kb_docs, recreate_index=rebuild_kb)
    else:
        logger.info("知识库已存在，跳过构建")

    # 3. 初始化检索器
    logger.info("\n[3/5] 初始化检索器")
    retrievers = [
        VectorRetriever(kb),
        HybridRetriever(kb),
        RerankRetriever(kb)
    ]
    logger.info(f"将测试以下检索器: {[r.name() for r in retrievers]}")

    # 4. 执行测试
    logger.info("\n[4/5] 执行测试")
    for retriever in retrievers:
        retriever_name = retriever.name()
        logger.info(f"\n开始测试 {retriever_name}...")

        recall_calc = RecallCalculator()
        accuracy_calc = AccuracyCalculator()

        for query_info in tqdm(test_queries, desc=f"测试 {retriever_name}"):
            query = query_info["question"]
            relevant_doc_ids = query_info["relevant_doc_ids"]
            standard_answer = query_info["answer"]

            # 执行检索
            retrieved_docs = retriever.retrieve(query)

            # 计算召回率
            recall_calc.calculate(retrieved_docs, relevant_doc_ids, query_info)

            # 计算准确率
            if not skip_accuracy:
                accuracy_calc.calculate(query, standard_answer, retrieved_docs, query_info)

        # 保存结果
        recall_calc.save_results(retriever_name)
        if not skip_accuracy:
            accuracy_calc.save_results(retriever_name)

    # 5. 生成报告
    logger.info("\n[5/5] 生成测试报告")
    report_generator = ReportGenerator()
    report_generator.generate_report(test_time, len(test_queries))

    # 统计总耗时
    total_time = time.time() - start_time
    logger.info(f"\n测试完成，总耗时: {total_time:.2f} 秒")
    logger.info("=" * 60)

if __name__ == "__main__":
    main()
